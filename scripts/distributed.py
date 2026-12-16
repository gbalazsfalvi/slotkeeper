"""Local-only process, recovery and load experiments on owned disposable fixtures."""

import backlog
import kafka_ui
import hmac
import os
import subprocess
import json
import sys
import time
import uuid
from pathlib import Path
import intelligence as lab
from intelligence import compose, ownership, require, sql, wait_for

MODE = sys.argv[1]
if MODE not in {
    "distributed-demo",
    "distributed-down",
    "distributed-verify",
    "events-verify",
    "distributed-benchmark",
    "resilience-test",
    "ranking-research",
    "signed",
    "control",
    "volume",
    "soak",
}:
    raise SystemExit("Use the Slotkeeper launcher.")
DEMO = MODE in ("distributed-demo", "distributed-down")
WORK = Path(".local/distributed")
WORK.mkdir(exist_ok=True)
RUN = uuid.uuid4().hex[:10]
lab.PROJECT = lab.CONFIG["SLOTKEEPER_PROJECT_NAME"] + "-distributed" + ("" if DEMO else "-" + RUN)
lab.COMPOSE[3] = lab.PROJECT
lab.COMPOSE += [
    "-f",
    "compose.distributed.yaml",
    "-f",
    "compose.metrics.yaml",
    "--profile",
    "rehearsal",
]
MEASURE_WRITES = MODE in ("signed", "control")
EVENTS = DEMO or MODE == "events-verify"
if EVENTS:
    lab.COMPOSE += ["-f", "compose.events.yaml"]
if MEASURE_WRITES or EVENTS:
    lab.COMPOSE += ["-f", "compose.signed.yaml"]
if DEMO:
    lab.COMPOSE += ["-f", "compose.kafka-ui.yaml"]
if MEASURE_WRITES:
    lab.COMPOSE += ["-f", "compose.trials.yaml"]
PORT = (
    4206
    if DEMO
    else 4216
    if MODE == "soak"
    else 4236
    if MODE == "volume"
    else 4246
    if MEASURE_WRITES
    else 4256
    if MODE == "events-verify"
    else 4226
)
lab.BASE = f"http://127.0.0.1:{PORT}"
lab.KIBANA = PORT + 1423
lab.ENV.update(
    SLOTKEEPER_HTTP_PORT=str(PORT),
    SLOTKEEPER_APP2_PORT=str(PORT + 1),
    GATEWAY_PORT=str(PORT + 2),
    SLOTKEEPER_DATABASE_PORT=str(PORT + 52223),
    INTELLIGENCE_KIBANA=str(lab.KIBANA),
    PROMETHEUS_PORT=str(PORT + 4891),
    GRAFANA_PORT=str(PORT - 1189),
    DISTRIBUTED_TAG=lab.PROJECT,
    GRAFANA_SECRET=hmac.digest(
        lab.CONFIG["SLOTKEEPER_OWNER_PASSWORD"].encode(), lab.PROJECT.encode(), "sha256"
    ).hex(),
)
for role in ("worker", "publisher"):
    lab.ENV[role.upper() + "_PASSWORD"] = hmac.digest(
        lab.CONFIG["SLOTKEEPER_OWNER_PASSWORD"].encode(),
        (lab.PROJECT + "/" + role).encode(),
        "sha256",
    ).hex()


def nodes(workers):
    return sql(
        "SELECT count(*) FROM analytics_nodes WHERE healthy AND heartbeat>now()-interval '16 seconds'"
    ) == str(workers + 1)


def start(workers=2):
    compose("build", "app", "issuer", "analytics-worker", "forest")
    compose(
        "up",
        "--detach",
        "--no-build",
        "--wait",
        "--wait-timeout",
        "240",
        "--scale",
        "analytics-worker=" + str(workers),
        "app",
        "app2",
        "publisher",
        "analytics-worker",
        "elasticsearch",
        "forest",
        "gateway",
    )
    wait_for(lab.instance, "owned application")
    wait_for(lambda: nodes(workers), "analytics processes")
    sql(Path("intelligence/seed.sql").read_text())
    if DEMO or MODE in ("distributed-verify", "resilience-test"):
        sql(Path("intelligence/comparison.sql").read_text())
        compose("up", "--detach", "--no-deps", "prometheus", "grafana")
        if DEMO:
            compose("up", "--detach", "--no-deps", "kibana", "kafka-ui")
            wait_for(
                lambda: kafka_ui.ready(lab.opener()), "read-only Kafka UI and analytics topic", 150
            )
            wait_for(lab.dashboard, "dashboard import", 240)
    wait_for(lab.ready, "projection and scoring")
    wait_for(settled, "all projections")


def settled():
    return (
        sql("""SELECT NOT EXISTS(SELECT FROM analytics_events WHERE received IS NULL
       OR assessed IS NULL OR indexed IS NULL OR failed OR (envelope IS NOT NULL AND (risk_received IS NULL OR published IS NULL)))
       AND NOT EXISTS(SELECT FROM analytics_assessments WHERE forest IS NULL)""")
        == "t"
    )


def soak(report):
    """Fixed-rate component stream through outbox, broker, projection and model inference."""
    started = time.monotonic()
    report.update(minutes=[], interval_seconds=10, events_per_tick=50)
    for tick in range(360):
        time.sleep(max(0, started + tick * 10 - time.monotonic()))
        sql(f"""INSERT INTO analytics_events(workspace,member,kind,happened)
            SELECT id,left(md5('soak-{tick}-'||i),24),'SLOT_UNAVAILABLE',clock_timestamp()
            FROM workspaces CROSS JOIN generate_series(1,50) i WHERE name='Harbor Works'""")
        if tick % 6 == 5:
            sample = sql("""SELECT json_build_object('total',count(*),'missing',count(*)-count(received),
                'unindexed',count(*)-count(indexed),'unscored',count(*)-count(assessed),
                'p95_ms',round((1000*percentile_cont(.95) WITHIN GROUP
                (ORDER BY extract(epoch FROM indexed-enqueued)))::numeric,2)) FROM analytics_events""")
            report["minutes"].append(json.loads(sample))
            save(report)
    time.sleep(max(0, started + 3600 - time.monotonic()))
    wait_for(settled, "soak drain")
    report.update(
        elapsed=time.monotonic() - started, total=int(sql("SELECT count(*) FROM analytics_events"))
    )
    require(report["total"] == report["baseline"] + 18000, "Incomplete soak")
    require(backlog.audit() == report["total"], "Incomplete projection")


def save(report):
    (WORK / (MODE + "-" + RUN + ".json")).write_text(
        json.dumps(report, indent=2) + "\n", encoding="utf-8"
    )


def verify(report):
    import resilience

    resilience.fixture()
    resilience.verify_rankings(report)
    report["matched_documents"] = backlog.audit()
    require(report["matched_documents"] == report["baseline"], "Projection mismatch")
    env = dict(os.environ, SLOTKEEPER_BASE_URL=lab.BASE)
    lab.command(
        "npm.cmd" if os.name == "nt" else "npm",
        "--prefix",
        "web",
        "run",
        "test:intelligence",
        env=env,
    )
    report.update(browser="PASS")


def research():
    image = "slotkeeper-ranking-local:" + lab.OWNER
    lab.command("docker", "build", "-f", "intelligence/Dockerfile", "-t", image, ".")
    command = [
        "docker",
        "run",
        "--rm",
        "--network",
        "none",
        "--memory=1500m",
        "--entrypoint",
        "python",
        image,
    ]
    lab.command(*command, "-m", "unittest", "test_ranking")
    result = lab.command(
        *command,
        "-c",
        "import ranking, pathlib, tempfile; ranking.OUT=pathlib.Path(tempfile.mkdtemp()); "
        "ranking.run(); print((ranking.OUT/'daily-ecdf.json').read_text().strip()); "
        "print((ranking.OUT/'experiment.json').read_text().strip())",
        capture=True,
        timeout=3600,
    )
    calibration, report = map(json.loads, result.splitlines()[-2:])
    path = WORK / ("ranking-" + RUN + ".json")
    path.write_text(json.dumps(report, separators=(",", ":")) + "\n")
    expected = json.loads(Path("application/src/main/resources/daily-ecdf.json").read_text())
    require(
        calibration["weights"] == expected["weights"]
        and calibration["version"] == expected["version"]
        and calibration["forest"] == expected["forest"],
        "Calibration differs",
    )
    for x, y in zip(calibration["reference"], expected["reference"], strict=True):
        require(
            len(x) == len(y) and all(abs(a - b) < 1e-10 for a, b in zip(x, y)), "Calibration drift"
        )
    require(report["cases"] == 1040000 and len(report["seeds"]) == 320, "Incomplete research")
    print("Ranking evidence", path)


def main():
    ownership()
    if MODE == "ranking-research":
        research()
        return
    if MODE == "distributed-benchmark":
        for task in ("signed", "control", "volume", "soak"):
            subprocess.run([sys.executable, "-B", __file__, task], check=True)
        return
    if MODE == "distributed-down":
        compose("down")
        return
    if DEMO:
        start()
        # A rebuilt receiver can get a different address even if the gateway
        # configuration was unchanged. Resolve both upstreams again at startup.
        compose("up", "--detach", "--no-deps", "--force-recreate", "gateway")
        expected = {
            lab.CONFIG["SLOTKEEPER_APP_INSTANCE_ID"],
            lab.CONFIG["SLOTKEEPER_APP2_INSTANCE_ID"],
        }
        seen = set()

        def gateway():
            with lab.opener().open(
                f"http://127.0.0.1:{PORT + 2}/api/instance", timeout=10
            ) as response:
                marker = json.load(response)
                require(
                    marker.get("instanceId") in expected
                    and marker.get("mode") == "LOCAL"
                    and marker.get("project") == "Slotkeeper",
                    "Unexpected gateway",
                )
                seen.add(marker["instanceId"])
                return seen == expected

        wait_for(gateway, "both gateway receivers", 60)
        print("Slotkeeper gateway", f"http://127.0.0.1:{PORT + 2}")
        print("Watch Kafka live", kafka_ui.LIVE)
        print("Grafana http://127.0.0.1:3017/d/slotkeeper-delivery")
        print("Prometheus http://127.0.0.1:9097")
        print("Kibana http://127.0.0.1:5629/app/dashboards#/view/slotkeeper-operations")
        return
    report = dict(status="INCOMPLETE", mode=MODE, run=RUN)
    save(report)
    try:
        start(3 if MODE == "volume" else 2)
        report.update(baseline=int(sql("SELECT count(*) FROM analytics_events")))
        from signed import crossover
        import resilience

        if MODE == "events-verify":
            import event_checks

        {
            "resilience-test": lambda r: resilience.recovery(r, settled, save),
            "distributed-verify": verify,
            "events-verify": lambda r: event_checks.run(r, settled, save),
            "control": lambda r: crossover(r, save, PORT, settled),
            "signed": lambda r: crossover(r, save, PORT, settled),
            "soak": soak,
            "volume": lambda r: backlog.volume(r, save),
        }[MODE](report)
        report.update(status="PASS")
    except Exception as error:
        report.update(
            status="FAIL" if isinstance(error, RuntimeError) else "ERROR",
            reason=str(error) if isinstance(error, RuntimeError) else type(error).__name__,
        )
        raise
    finally:
        save(report)
        ownership()
        compose("down")


if __name__ == "__main__":
    main()
