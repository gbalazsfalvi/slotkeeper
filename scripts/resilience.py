"""Failure exercises restricted to a fresh, launcher-owned Compose project."""

import concurrent.futures
import json
import re
import subprocess
import time

import backlog
import intelligence as lab
from intelligence import command, compose, ownership, require, sql, wait_for


def fixture():
    require(
        lab.MODE in ("resilience-test", "distributed-verify")
        and re.fullmatch(
            re.escape(lab.CONFIG["SLOTKEEPER_PROJECT_NAME"]) + r"-distributed-[0-9a-f]{10}",
            lab.PROJECT,
        ),
        "A disposable distributed fixture is required",
    )
    ownership()


def elastic(path, method="GET", body=None):
    args = ["exec", "-T", "elasticsearch", "curl", "-fsS", "-X", method, "localhost:9200/" + path]
    if body is not None:
        args.extend(["-H", "Content-Type: application/json", "--data-binary", "@-"])
    return json.loads(
        compose(*args, capture=True, data=None if body is None else json.dumps(body).encode())
    )


def index():
    names = list(elastic("_alias/booking-events"))
    require(
        len(names) == 1 and re.fullmatch("booking-events-v1-[0-9a-f-]{36}", names[0]),
        "Alias identity",
    )
    return names[0]


def verify_rankings(report):
    admin, member, dual = lab.Session("morgan"), lab.Session("alex"), lab.Session("jordan")
    suffix = "/analytics/rankings"
    path = "/workspaces/" + admin.spaces["Harbor Works"] + suffix
    studio = "/workspaces/" + dual.spaces["Studio North"] + suffix
    member.request(path, expected=403)
    dual.request(path, expected=403)
    admin.request(studio, expected=404)
    admin.request(path + "?budget=7", expected=400)
    admin.request(path + "?date=2099-01-01", expected=400)
    require(not dual.request(studio)["comparison"]["rows"], "Cross-workspace rank")
    before = sql("SELECT count(*) FROM analytics_reviews")
    date = sql("""SELECT max(observed AT TIME ZONE time_zone)::date FROM analytics_assessments
                  JOIN workspaces ON workspace=workspaces.id WHERE name='Harbor Works'""")
    for k in (5, 10, 20, 50):
        url = f"{path}?date={date}&budget={k}"
        result = admin.request(url)["comparison"]
        rows = result["rows"]
        require(result == admin.request(url)["comparison"], "Ranking changed without new input")
        require(result["pending"] == 0 and result["eligible"] >= 32, "Incomplete eligible pool")
        require(len(rows) == len({row["member"] for row in rows}), "Duplicate review")
        for i in range(4):
            ranks = sorted(r["ranks"][i] for r in rows if r["ranks"][i] <= k)
            require(ranks == list(range(1, min(k, result["eligible"]) + 1)), "Missing rank")
            for j in range(4):
                common = sum(r["ranks"][i] <= k and r["ranks"][j] <= k for r in rows)
                require(common == result["overlaps"][i][j], "Incorrect overlap")
        for row in rows:
            expected = sum(a * b for a, b in zip(row["percentiles"], result["weights"]))
            require(abs(row["scores"][3] - expected) < 1e-12, "Unexplained hybrid")
    require(before == sql("SELECT count(*) FROM analytics_reviews"), "Read created a decision")
    report.update(budgets=[5, 10, 20, 50], scoping="PASS", comparison="PASS")


def late(settled):
    # The 12h-late event changes the day cohort but neither shorter window.
    for hours in (2, 14):
        sql(f"""INSERT INTO analytics_events(workspace,member,kind,happened)
          SELECT id,'abcdabcdabcdabcdabcdabcd','SLOT_UNAVAILABLE',
          date_trunc('hour',now(),'UTC')-interval '{hours} hours' FROM workspaces WHERE name='Harbor Works'""")
        wait_for(settled, "late event")
    values = sql("""SELECT evidence->'shortWindow'->>'rejected', evidence->'hour'->>'rejected',
       evidence->'day'->>'rejected' FROM analytics_assessments WHERE member='abcdabcdabcdabcdabcdabcd'
       ORDER BY observed DESC LIMIT 1""")
    require(values == "1|1|2", "Late cohort not corrected")


def worker_loss(report, settled):
    fixture()
    worker = compose("ps", "-q", "analytics-worker", capture=True).splitlines()[0]
    require(re.fullmatch("[0-9a-f]{64}", worker), "Expected immutable worker ID")
    backlog.insert(10000, "rebalance")
    wait_for(
        lambda: sql("""SELECT count(*) FILTER(WHERE received IS NOT NULL)>0
      AND count(*) FILTER(WHERE assessed IS NULL)>0 FROM analytics_events
      WHERE kind='SLOT_UNAVAILABLE' AND member<>'abcdabcdabcdabcdabcdabcd'""")
        == "t",
        "in-flight records",
    )
    start = time.monotonic()
    command("docker", "kill", worker)
    try:
        # Wait for the survivors to process a *new* batch after rebalance.
        backlog.insert(1000, "survivors")
        wait_for(settled, "surviving group", 480)
        report["survivor_drain_s"] = round(time.monotonic() - start, 3)
    finally:
        command("docker", "start", worker)


def forest_delay(report, settled):
    fixture()
    compose("pause", "forest")
    try:
        backlog.insert(1000, "timeout")
        wait_for(
            lambda: sql("""SELECT count(*)>0 FROM analytics_assessments WHERE forest IS NULL""")
            == "t",
            "pending inference",
        )
        time.sleep(6)
        require(not settled(), "Inference did not time out")
    finally:
        compose("unpause", "forest")
    wait_for(settled, "forest recovery")
    report["forest_timeout"] = "PASS"


def poison(report):
    compose(
        "exec",
        "-T",
        "kafka",
        "/opt/kafka/bin/kafka-console-producer.sh",
        "--bootstrap-server",
        "kafka:9092",
        "--topic",
        "slotkeeper.booking-analytics.v1",
        data=b"invalid-fixture-pointer\n",
    )
    wait_for(lambda: sql("SELECT count(*) FROM analytics_quarantine") == "1", "poison isolation")
    report["quarantined_pointers"] = 1


def partial(report, settled):
    # A disposable ingest pipeline rejects exactly one known document.
    target = index()
    bad = sql("SELECT md5('partial/event/0')::uuid")
    elastic(
        "_ingest/pipeline/reject-one",
        "PUT",
        {
            "processors": [
                {"set": {"if": "ctx._id == '" + bad + "'", "field": "amount", "value": "invalid"}}
            ]
        },
    )
    elastic(target + "/_settings", "PUT", {"index.default_pipeline": "reject-one"})
    try:
        backlog.insert(1000, "partial")
        wait_for(
            lambda: sql("SELECT count(*) FROM analytics_events WHERE failed") == "1",
            "single bad document",
        )
        wait_for(
            lambda: sql("SELECT count(*) FROM analytics_events WHERE indexed IS NULL") == "1",
            "healthy siblings",
        )
        require(
            sql("SELECT id FROM analytics_events WHERE failed") == bad, "Wrong failure isolated"
        )
    finally:
        elastic(target + "/_settings", "PUT", {"index.default_pipeline": "_none"})
        elastic("_ingest/pipeline/reject-one", "DELETE")
    sql("UPDATE analytics_events SET failed=false,attempts=0 WHERE id=md5('partial/event/0')::uuid")
    wait_for(settled, "projection repair")
    report["partial_bulk"] = dict(isolated=1, siblings=999, recovered=1)


def rebuild(report, settled):
    old = index()

    def trigger():
        for _ in range(6):
            try:
                compose(
                    "run",
                    "--rm",
                    "--no-deps",
                    "-T",
                    "analytics-worker",
                    "rebuild",
                    capture=True,
                    timeout=300,
                )
                return
            except subprocess.CalledProcessError:
                time.sleep(1)
        raise RuntimeError("Rebuild unavailable")

    with concurrent.futures.ThreadPoolExecutor(1) as pool:
        future = pool.submit(trigger)
        wait_for(
            lambda: len(elastic("_cat/indices/booking-events-v1-*?format=json&h=index")) > 1,
            "rebuild lock",
            60,
        )
        backlog.insert(1000, "concurrent")
        require(not future.done(), "Concurrent write missed the rebuild interval")
        require(int(elastic("booking-events/_count")["count"]) > 0, "Unreadable alias")
        future.result()
    wait_for(settled, "post-cutover delivery")
    require(index() != old and elastic(old + "/_count")["count"] > 0, "Previous index unavailable")
    report["alias_swap"] = "PASS"


def metrics(report):
    def scrape(url):
        with lab.opener().open(url, timeout=10) as response:
            return json.load(response)

    def ready():
        targets = scrape("http://127.0.0.1:9117/api/v1/targets")["data"]["activeTargets"]
        dashboard = scrape("http://127.0.0.1:3037/api/dashboards/uid/slotkeeper-delivery")[
            "dashboard"
        ]
        return (
            len(targets) == 5
            and all(t["health"] == "up" for t in targets)
            and len(dashboard["panels"]) == 8
        )

    wait_for(ready, "five monitored processes and dashboard", 200)
    command("node", "scripts/dashboard.cjs", "3037")
    report.update(prometheus_targets=5, grafana_panels=8)


def recovery(report, settled, save):
    fixture()
    # Existing checks cover scoped search, concurrent reviewers, replay of all
    # receipts and signed writes during Kafka, search and forest outages.
    lab.exercise(report, distributed=True)
    save(report)
    frozen = sql("""SELECT md5(string_agg(id::text||state||version||evidence::text,'|' ORDER BY id))
                    FROM analytics_assessments WHERE state<>'OBSERVED'""")
    late(settled)
    report["late_24h"] = "PASS"
    worker_loss(report, settled)
    save(report)
    poison(report)
    forest_delay(report, settled)
    partial(report, settled)
    save(report)
    rebuild(report, settled)
    require(
        frozen
        == sql("""SELECT md5(string_agg(id::text||state||version||evidence::text,'|' ORDER BY id))
                    FROM analytics_assessments WHERE state<>'OBSERVED'"""),
        "Frozen evidence changed",
    )
    require(sql("SELECT count(*) FROM analytics_reviews") == "2", "Lost audit")
    report["matched_documents"] = backlog.audit()
    require(
        report["matched_documents"] == int(sql("SELECT count(*) FROM analytics_events")),
        "Lost document",
    )
    report["immutable_evidence"] = "PASS"
    save(report)
    metrics(report)
