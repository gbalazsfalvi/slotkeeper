"""Small paired transport comparison on the same local broker, DB and worker pool."""

from intelligence import require, sql, wait_for


def compare(settled, save, report):
    # Copy the real synthetic HOLD_CREATED template. Only the outbox is exercised here.
    # Each row has an independent member and booking. The v1 and v2 runs share the
    # member distribution but occupy distinct hours to avoid mutating earlier scores.
    report["comparison"] = []
    for trial, mode in enumerate(("v1", "v2", "v2", "v1", "v1", "v2"), 1):
        prefix = f"probe{trial}"
        sql(f"""WITH sample AS (
           SELECT * FROM analytics_events WHERE envelope IS NOT NULL AND kind='HOLD_CREATED'
           ORDER BY enqueued LIMIT 1
        ), batch AS (
           SELECT md5('{prefix}/event/'||i)::uuid event_id, md5('{prefix}/booking/'||i)::uuid booking,
                  left(md5('paired/member/'||i),24) actor,
                  date_trunc('hour',now(),'UTC') - {trial} * interval '1 hour' at_time
           FROM generate_series(1,250) AS i
        )
        INSERT INTO analytics_events(id,workspace,member,kind,room,reservation,slot,happened,envelope)
        SELECT event_id,workspace,actor,kind,room,booking,slot,at_time,
               CASE WHEN '{mode}'='v2' THEN envelope || jsonb_build_object(
               'eventId',event_id,'correlationId',booking,'memberReference',actor,
               'occurredAt',to_char(at_time AT TIME ZONE 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"')) END
        FROM sample CROSS JOIN batch""")
        wait_for(settled, "paired transport drain")
        result = sql(f"""WITH timings AS (
          SELECT extract(epoch FROM greatest(received,risk_received)-enqueued)*1000 received_ms,
                 extract(epoch FROM greatest(indexed,assessed)-enqueued)*1000 processed_ms
          FROM analytics_events WHERE id IN (SELECT md5('{prefix}/event/'||i)::uuid FROM generate_series(1,250) i))
          SELECT count(*), round(percentile_cont(.5) WITHIN GROUP (ORDER BY received_ms)::numeric,2),
                 round(percentile_cont(.95) WITHIN GROUP (ORDER BY received_ms)::numeric,2),
                 round(max(processed_ms),2) FROM timings""")
        count, p50, p95, last = result.split("|")
        require(
            count == "250" and 0 <= float(p50) <= float(p95) <= float(last), "Incomplete comparison"
        )
        report["comparison"].append(
            dict(
                transport=mode,
                count=250,
                handoff_p50_ms=float(p50),
                handoff_p95_ms=float(p95),
                last_index_and_assess_ms=float(last),
            )
        )
        save(report)
