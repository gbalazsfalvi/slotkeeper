"""Exercise the actual booking transaction, registry, groups and failure routes on a fresh fixture."""

import json
import re
import uuid
from datetime import datetime, timedelta, timezone

import backlog
import contract_perf
import intelligence as lab
from intelligence import compose, ownership, require, sql, wait_for
from kafka_ui import TOPIC

SUBJECT = TOPIC + "-value"


def registry(path, body=None):
    cmd = ["exec", "-T", "schema-registry", "curl", "-fsS", "http://localhost:8081/" + path]
    if body is not None:
        cmd.extend(["-H", "Content-Type: application/json", "--data-binary", "@-"])
    data = json.dumps(body).encode() if body is not None else None
    return json.loads(compose(*cmd, data=data, capture=True))


def compatibility(report):
    result = registry("subjects/" + SUBJECT + "/versions/latest")
    require(result["schemaType"] == "JSON" and result["id"] > 0, "Missing JSON contract")
    schema = json.loads(result["schema"])
    require(
        registry("config/" + SUBJECT)["compatibilityLevel"] == "FULL_TRANSITIVE",
        "Wrong compatibility",
    )
    path = "compatibility/subjects/" + SUBJECT + "/versions/latest"

    def compatible(value):
        return registry(path, {"schemaType": "JSON", "schema": json.dumps(value)})["is_compatible"]

    require(compatible(schema), "Self compatibility failed")
    schema["properties"]["room"] = {"type": "integer"}
    require(not compatible(schema), "Incompatible room type accepted")
    report.update(schema="PASS", compatibility="FULL_TRANSITIVE", breaking_change_rejected=True)


def messages(topic, count):
    # The disposable broker starts empty. No offsets are committed on behalf of product groups.
    result = compose(
        "exec",
        "-T",
        "kafka",
        "/opt/kafka/bin/kafka-console-consumer.sh",
        "--bootstrap-server",
        "kafka:9092",
        "--topic",
        topic,
        "--from-beginning",
        "--max-messages",
        str(count),
        "--timeout-ms",
        "30000",
        capture=True,
        timeout=60,
    )
    values = [json.loads(line) for line in result.splitlines() if line.strip()]
    require(len(values) == count, "Missing Kafka evidence")
    return values


def run(report, settled, save):
    require(
        lab.MODE == "events-verify"
        and re.fullmatch(
            re.escape(lab.CONFIG["SLOTKEEPER_PROJECT_NAME"]) + r"-distributed-[0-9a-f]{10}",
            lab.PROJECT,
        ),
        "Disposable event fixture required",
    )
    ownership()
    require(sql("SELECT count(*) FROM booking_events") == "0", "Nonempty booking history")
    compatibility(report)
    save(report)
    member = lab.Session("alex")
    path = "/workspaces/" + member.spaces["Harbor Works"]
    room = member.request(path + "/rooms")["items"][0]
    day = (datetime.now(timezone.utc) + timedelta(days=2)).date().isoformat()
    slots = member.request(path + f"/availability?roomId={room['id']}&date={day}")["slots"]
    body = {
        "roomId": room["id"],
        "startAt": next(s["startAt"] for s in slots if s["availability"] == "AVAILABLE"),
    }

    # Sequences advance across rolled-back attempts. Fail twice, then allow the risk receipt.
    sql("""CREATE SEQUENCE contract_fault;
        CREATE FUNCTION exercise_risk() RETURNS trigger LANGUAGE plpgsql AS $$
        BEGIN
          IF nextval('slotkeeper.contract_fault')<=2 OR NEW.kind='CANCELLED' THEN
            RAISE EXCEPTION 'Synthetic handoff unavailable';
          END IF;
          RETURN NEW;
        END $$;
        GRANT USAGE ON SEQUENCE contract_fault TO analytics_worker;
        CREATE TRIGGER exercise_risk BEFORE UPDATE OF risk_received ON analytics_events
        FOR EACH ROW EXECUTE FUNCTION exercise_risk()""")
    try:
        hold = member.request(path + "/holds", body, 201, str(uuid.uuid4()))
        wait_for(settled, "recovery after two transient handoff failures")
        require(sql("SELECT last_value FROM contract_fault") == "3", "Unexpected attempt count")
        report["risk_recovered_attempt"] = 3
        member.request(path + "/reservations/" + hold["id"] + "/cancel", {})
        wait_for(
            lambda: sql("""SELECT count(*) FROM analytics_events WHERE kind='CANCELLED'
            AND envelope IS NOT NULL AND indexed IS NOT NULL AND risk_received IS NULL""")
            == "1",
            "independent search delivery",
        )
        report["search_during_risk_failure"] = "PASS"
        save(report)
        dead = messages(TOPIC + ".risk.dlt", 1)[0]
        require(
            dead["reason"] == "HANDOFF_EXHAUSTED"
            and dead["attempts"] == 4
            and dead["consumerGroup"] == "slotkeeper.risk.v2",
            "Invalid exhausted message",
        )
        require(sql("SELECT last_value FROM contract_fault") == "7", "Unbounded retry")
        report["risk_exhausted_attempts"] = 4
    finally:
        sql(
            "DROP TRIGGER exercise_risk ON analytics_events; DROP FUNCTION exercise_risk(); DROP SEQUENCE contract_fault"
        )
    history = messages(TOPIC, 2)
    require(
        {x["eventType"] for x in history} == {"HOLD_CREATED", "CANCELLED"}
        and all(x["room"] == room["name"] and x["correlationId"] == hold["id"] for x in history),
        "Invalid correlated booking",
    )
    require(
        any(x["eventType"] == "CANCELLED" and x["eventId"] == dead["eventId"] for x in history),
        "Wrong failed event",
    )
    report["json_bytes"] = [
        len(json.dumps(x, separators=(",", ":"), ensure_ascii=False).encode()) for x in history
    ]
    report["uuid_bytes"] = 36
    report["correlation"] = "PASS"
    # Resubmit only the canonical outbox row. The successful search receipt must remain fixed.
    previous = sql(
        "SELECT received::text FROM analytics_events WHERE envelope IS NOT NULL AND kind='CANCELLED'"
    )
    sql(
        "UPDATE analytics_events SET published=NULL,due=now() WHERE envelope IS NOT NULL AND kind='CANCELLED'"
    )
    wait_for(settled, "redrive")
    require(
        previous
        == sql(
            "SELECT received::text FROM analytics_events WHERE envelope IS NOT NULL AND kind='CANCELLED'"
        ),
        "Search replay moved receipt",
    )
    report["redrive"] = "PASS"
    save(report)
    compose(
        "exec",
        "-T",
        "kafka",
        "/opt/kafka/bin/kafka-console-producer.sh",
        "--bootstrap-server",
        "kafka:9092",
        "--topic",
        TOPIC,
        data=b"invalid-fixture-record\n",
    )
    for group, count in [("search", 1), ("risk", 2)]:
        records = messages(TOPIC + "." + group + ".dlt", count)
        invalid = [r for r in records if r["reason"] == "INVALID_RECORD"]
        require(
            len(invalid) == 1
            and set(invalid[0])
            == {"sourceTopic", "sourcePosition", "consumerGroup", "reason", "attempts"}
            and invalid[0]["consumerGroup"] == "slotkeeper." + group + ".v2",
            "Untrusted input leaked to DLT",
        )
    report["sanitized_dead_letters"] = 2
    contract_perf.compare(settled, save, report)
    report["matched_documents"] = backlog.audit()
    require(
        report["matched_documents"] == report["baseline"] + 2 + 1500, "Unexpected document count"
    )
