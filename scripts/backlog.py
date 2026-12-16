"""Known synthetic minute buckets. Volume is independent of signed hold throughput."""

import re
import time

from intelligence import compose, require, sql


def audit():
    output = compose(
        "run", "--rm", "--no-deps", "-T", "analytics-worker", "audit", capture=True, timeout=3600
    )
    match = re.search(r"Verified documents (\d+)", output)
    require(match is not None, "Projection audit did not finish")
    return int(match.group(1))


def insert(size, label):
    require(
        size in (1000, 10000, 100000, 1000000) and re.fullmatch("[a-z0-9]+", label),
        "Use an enumerated local fixture",
    )
    # Each member emits a distinct closed minute bucket in the preceding UTC hour.
    sql(f"""INSERT INTO analytics_events(id,workspace,member,kind,happened)
        SELECT md5('{label}/event/'||i)::uuid,id,left(md5('{label}/member/'||(i/50)),24),
        'SLOT_UNAVAILABLE',date_trunc('hour',now(),'UTC')-interval '2 hours'+(i%50)*interval '1 minute'
        FROM workspaces CROSS JOIN generate_series(0,{size - 1}) i WHERE name='Harbor Works'""")


def volume(report, save):
    report["bursts"] = []
    baseline = report["baseline"]
    for size in (10000, 100000, 1000000):
        before = time.monotonic()
        insert(size, "burst" + str(size))
        sql("ANALYZE analytics_events")
        published = time.monotonic()
        point = dict(size=size, insertion_s=round(published - before, 3), samples=[])
        report["bursts"].append(point)
        while True:
            pending = sql("""SELECT count(*) FILTER(WHERE received IS NULL),
                count(*) FILTER(WHERE indexed IS NULL),count(*) FILTER(WHERE assessed IS NULL),
                (SELECT count(*) FROM analytics_assessments WHERE forest IS NULL),
                count(*) FILTER(WHERE failed) FROM analytics_events""")
            remaining = list(map(int, pending.split("|")))
            elapsed = time.monotonic() - published
            point["samples"].append([round(elapsed, 2), *remaining])
            save(report)
            require(not remaining[-1], "Quarantined valid event")
            if not any(remaining):
                break
            require(elapsed < 5400, "Backlog has not drained")
            time.sleep(2 if size == 10000 else 8)
        point.update(drain_s=round(elapsed, 3), events_per_second=round(size / elapsed, 2))
        baseline += size
        point["matched_documents"] = audit()
        require(point["matched_documents"] == baseline, "Missing projection")
        require(
            sql("""SELECT count(*) FROM analytics_assessments WHERE
                (evidence->'hour'->>'holds')::int=0 AND
                (evidence->'hour'->>'rejected')::int<>50""")
            == "0",
            "Window total differs",
        )
        require(
            int(sql("SELECT count(*) FROM analytics_assessments"))
            == 21 + (baseline - report["baseline"]) // 50,
            "Wrong number of member-hours",
        )
        save(report)
