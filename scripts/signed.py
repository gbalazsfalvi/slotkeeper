"""Fresh, signed reservation writes at a fixed aggregate API and worker CPU quota."""

import statistics
import time
import uuid
from datetime import datetime, timedelta, timezone

import intelligence as lab
from intelligence import compose, require, sql, wait_for

CONFIGS = ((1, 0), (1, 1), (2, 2), (2, 3))


def configure(apis, workers):
    lab.ENV.update(
        INTELLIGENCE_ON="true" if workers else "false",
        INTELLIGENCE_CAPTURE="on" if workers else "off",
        API_CPU=str(1 / apis),
        WORKER_CPU=str(1.5 / max(1, workers)),
    )
    compose("stop", "--timeout", "8", "gateway", "app2", "analytics-worker", "publisher")
    services = ["app"] + (["app2"] if apis == 2 else [])
    if workers:
        services += ["analytics-worker", "publisher"]
    compose(
        "up",
        "--detach",
        "--force-recreate",
        "--no-deps",
        "--no-build",
        "--wait",
        "--wait-timeout",
        "240",
        *(["--scale", "analytics-worker=" + str(workers)] if workers else []),
        *services,
    )
    wait_for(lab.instance, "verified API")
    if apis == 2:
        compose("up", "--detach", "--no-deps", "--force-recreate", "gateway")
    if workers:
        wait_for(
            lambda: sql("""SELECT count(*) FROM analytics_nodes
            WHERE healthy AND heartbeat>now()-interval '16 seconds'""")
            == str(workers + 1),
            "worker group",
        )


def trial(index, base, warmup_routes=()):
    observations = []
    # Three writes per member stay within the real per-user quota.
    routes = (*(warmup_routes or (base,)), base, base)
    for i, route in enumerate(routes):
        session = lab.Session("write-" + str(index * len(routes) + i))
        session.base = route
        path = "/workspaces/" + session.spaces["Harbor Works"]
        room = session.request(path + "/rooms")["items"][0]["id"]
        day = (datetime.now(timezone.utc) + timedelta(days=2)).date().isoformat()
        slots = session.request(path + f"/availability?roomId={room}&date={day}")["slots"]
        slot = next(s for s in slots if s["availability"] == "AVAILABLE")
        body = {"roomId": room, "startAt": slot["startAt"]}
        for _ in range(3):
            key = str(uuid.uuid4())
            before = time.perf_counter_ns()
            response = session.request(path + "/holds", body, 201, key)
            elapsed = round((time.perf_counter_ns() - before) / 1e6, 3)
            require(not response["replayed"], "Fresh write reported replay")
            session.request(path + "/reservations/" + response["id"] + "/cancel", {})
            observations.append(elapsed)
    return dict(
        warmup=observations[:-6],
        samples=observations[-6:],
        median_ms=statistics.median(observations[-6:]),
    )


def crossover(report, save, port, settled):
    require(
        lab.MODE in ("signed", "control") and sql("SELECT count(*) FROM booking_events") == "0",
        "Disposable signed fixture required",
    )
    sql("""WITH members AS (
         INSERT INTO users(id,username,display_name,password_hash)
         SELECT gen_random_uuid(),'write-'||n,'Synthetic member '||n,password_hash
         FROM users CROSS JOIN generate_series(0,59) n WHERE username='alex' RETURNING id)
         INSERT INTO workspace_memberships(workspace_id,user_id,role)
         SELECT w.id,m.id,'MEMBER' FROM workspaces w CROSS JOIN members m WHERE w.name='Harbor Works'""")
    report.update(trials=[], api_cpu=1, worker_cpu=1.5, tiered_stop_at_level=1)
    control = lab.MODE == "control"
    configs = tuple(pair for pair in CONFIGS if pair[0] == 2) if control else CONFIGS
    warmup_routes = (lab.BASE, f"http://127.0.0.1:{port + 1}") if control else ()
    transitions = 24 if control else 18
    for repeat in range(5):
        for apis, workers in configs if repeat % 2 == 0 else reversed(configs):
            configure(apis, workers)
            before = int(sql("SELECT count(*) FROM analytics_events"))
            sample = trial(
                len(report["trials"]),
                f"http://127.0.0.1:{port + 2 if apis == 2 else port}",
                warmup_routes,
            )
            sample.update(apis=apis, workers=workers, repeat=repeat + 1)
            wait_for(settled, "signed backlog")
            added = int(sql("SELECT count(*) FROM analytics_events")) - before
            require(added == (transitions if workers else 0), "Capture count mismatch")
            report["trials"].append(sample)
            save(report)
    total = 5 * len(configs) * transitions
    require(sql("SELECT count(*) FROM booking_events") == str(total), "Lost transitions")
    report.update(events=total, signed=total // 2, timed=5 * len(configs) * 6)
