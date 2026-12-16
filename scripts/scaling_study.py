"""Turn the original, successful run receipts into a comparative systems study."""

import math
import statistics
from evidence import verify_bursts, verify_signed, verify_soak
from studies import TITLES, document, load, table, plot, image


def percentile(values, p):
    return sorted(values)[math.ceil(len(values) * p) - 1]


def trace(samples):
    """Report each stage separately. Sparse samples do not imply continuous monitoring."""
    width, height = 620, 150
    maximum = 1000000
    out = (
        '<svg viewBox="0 0 680 212" role="img" aria-label="Outstanding events by stage over time">'
    )
    for y, label in [(0, "100%"), (75, "50%"), (150, "0%")]:
        out += f'<text x="0" y="{y + 23}" font-size="12">{label}</text><path d="M45 {y + 18} h620" stroke="#cbd9de"/>'
    for i, (name, color) in enumerate(
        [("Broker receipt", "#1b4776"), ("Search", "#b6631d"), ("Assessment", "#006e68")], 1
    ):
        coordinates = " ".join(
            f"{45 + row[0] * width / samples[-1][0]:.1f},{18 + height * (1 - row[i] / maximum):.1f}"
            for row in samples
        )
        out += f'<polyline points="{coordinates}" fill="none" stroke="{color}" stroke-width="2.5"/>'
        out += f'<text x="{(i - 1) * 155 + 45}" y="202" fill="{color}" font-size="13">{name}</text>'
    out += f'<text x="664" y="188" text-anchor="end" font-size="12">{samples[-1][0]:.1f} s</text></svg>'
    return out


def position_summary(trials):
    """Keep the original order, including cold requests, in a post-hoc diagnostic."""
    runs = [t["samples"] for t in trials if t["apis"] == 2]
    fourth = [values[3] for values in runs]
    rest = [v for values in runs for i, v in enumerate(values) if i != 3]
    return (
        sum(v > 1000 for v in fourth),
        statistics.median(fourth),
        sum(v > 1000 for v in rest),
        statistics.median(rest),
    )


def warmup_page(original, control):
    first = position_summary(original)
    second = position_summary(control)
    rows = []
    for arm, trials in (("Original", original), ("Both warm", control)):
        for workers in (2, 3):
            selected = [t for t in trials if t["workers"] == workers]
            values = [ms for t in selected for ms in t["samples"]]
            rows.append(
                [
                    arm,
                    workers,
                    *(
                        f"{statistics.median(col):.0f}"
                        for col in zip(*(t["samples"] for t in selected))
                    ),
                    f"{percentile(values, 0.95):.0f}",
                ]
            )
    order = table(["Warm-up", "Workers", "1", "2", "3", "4", "5", "6", "p95"], rows)
    per_receiver = table(
        ["Receiver", "1st hold", "2nd", "3rd"],
        [
            [
                label,
                *(
                    f"{statistics.median(t['warmup'][i] for t in control):.0f}"
                    for i in range(offset, offset + 3)
                ),
            ]
            for label, offset in (("A", 0), ("B", 3))
        ],
    )
    return f"""<h2>Why inspect the fourth request?</h2>
      <p>Pooling request times hid an ordering effect. In the two-receiver trials, request four exceeded one second {first[0]} times out of ten. The other fifty holds crossed that threshold {first[2]} times. Request four is also the first hold by the second timed member.</p>
      <h3>A separate warm-up experiment</h3>
      <p>Could the gateway have left one signed path cold? In a fresh fixture, three signed holds went directly to each receiver before timing began. The same six measured holds then went through the original gateway configuration. We repeated each two-receiver configuration five times, alternating order and keeping quotas fixed.</p>
      {order}
      <small>Each numbered column is the median at that position across five trials, in ms. The final column is the nearest-rank p95 across thirty timed requests in that row. The original measurements remain in the primary analysis.</small>
      <h3>Direct warm-up costs</h3>
      {per_receiver}
      <small>Median in ms by receiver and position over ten follow-up trials. These sixty warm-up requests are excluded from every timed distribution.</small>
      <p>After direct warm-up, {second[0]} of ten fourth requests exceeded a second. Their median went from {first[1]:.0f} to {second[1]:.0f} ms. Across all other positions, the median went from {first[3]:.0f} to {second[3]:.0f} ms and {second[2]} of fifty follow-up requests exceeded one second.</p>
      <aside><strong>Limits of this diagnosis.</strong> The threshold and request position were chosen after looking at the primary run. The follow-up changed the number and destination of warm-up holds. Host contention varied. We did not record the receiver for each original hold, so the precise cause remains open.</aside>"""


def scaling():
    signed = load("signed")
    control = load("control")
    volume = load("volume")
    soak = load("soak")
    faults = load("resilience")
    check = load("verification")
    verify_signed(signed)
    verify_signed(control, control=True)
    verify_bursts(volume)
    verify_soak(soak)
    trials = signed["trials"]
    rows, chart = [], []
    names = ["1 API · off", "1 API · 1 worker", "2 APIs · 2 workers", "2 APIs · 3 workers"]
    for i, label in enumerate(names):
        selected = [t for t in trials if t["workers"] == i]
        assert len(selected) == 5 and all(len(t["samples"]) == 6 for t in selected)
        values = [x for t in selected for x in t["samples"]]
        medians = [t["median_ms"] for t in selected]
        rows.append(
            [
                label,
                len(values),
                f"{statistics.median(values):.1f}",
                f"{percentile(values, 0.95):.1f}",
                f"{percentile(values, 0.99):.1f}",
                f"{min(medians):.1f} – {max(medians):.1f}",
            ]
        )
        chart.append((label, [(f"Trial {t['repeat']}", t["median_ms"]) for t in selected]))
    timings = table(["Configuration", "n", "Median", "p95", "p99", "Trial medians"], rows)
    volumes = table(
        ["Injected", "Insert + stats", "Drain", "Events / s", "Documents checked¹"],
        [
            [
                f"{p['size']:,}",
                f"{p['insertion_s']:.1f} s",
                f"{p['drain_s']:.1f} s",
                f"{p['events_per_second']:,.1f}",
                f"{p['matched_documents']:,}",
            ]
            for p in volume["bursts"]
        ],
        2,
    )
    last = volume["bursts"][-1]
    empty_at = [next(row[0] for row in last["samples"] if row[i] == 0) for i in (1, 2, 3)]
    received = next(row for row in last["samples"] if row[1] == 0)
    elapsed_rate = last["size"] / (last["insertion_s"] + last["drain_s"])
    assert last["matched_documents"] == 1110160 and len(soak["minutes"]) == 60
    assert all(
        faults[k] == "PASS"
        for k in (
            "alias_swap",
            "late_24h",
            "immutable_evidence",
            "forest_timeout",
            "review_race",
            "kafka_outage",
            "elasticsearch_outage",
            "forest_outage",
            "signed_receipts",
            "replay",
            "scoping",
        )
    )
    slow = max(m["p95_ms"] for m in soak["minutes"])
    peak = {
        key: max(m[key] for m in soak["minutes"]) for key in ("missing", "unindexed", "unscored")
    }
    document(
        "scaling",
        [
            (
                "01 / Design",
                f"""<h1>{TITLES["scaling"]}</h1>
      <p class="lead">Can a reservation complete while the search index, scoring service or broker is unavailable, and will the derived records agree after recovery?</p>
      <div class="figure"><div><b>180 + 120</b>primary + control holds</div><div><b>1,110,160</b>documents compared</div>
      <div><b>60 min</b>paced stream</div></div>
      <p>Yes, in all three tested outages. A fresh signed hold and cancellation succeeded while each dependency was down. After recovery, the field audit matched all {faults["matched_documents"]:,} documents in the fault run. The larger volume run checked delivery separately.</p>
      <h3>Two paths through one event</h3>
      <div class="flow"><span>Gateway</span>→<span>API × 2</span>↔<span>Permit issuer</span>↔<span>Permit ledger</span></div>
      <div class="flow"><span>PostgreSQL outbox</span>→<span>Publisher</span>→<span>Kafka × 3 partitions</span>→<span>1–3 workers</span></div>
      <div class="flow"><span>Receipt ledger</span>→<span>Search alias</span><span>Rule cases</span><span>Forest scores</span></div>
      <p>The outbox trigger and booking change share one PostgreSQL transaction. Each JVM has a separate connection pool. The publisher claims due rows under a lease, releases database locks, then sends UUID pointers keyed by workspace and member. Consumers acknowledge offsets after recording receipt. Replays encounter the same event ID. This is at-least-once delivery with idempotent application effects.</p>
      <aside><strong>One desktop, several experiments.</strong> The broker and database are single nodes. Multiple worker JVMs exercise process boundaries and rebalancing. These runs cannot establish multi-host availability, production capacity or a latency service level.</aside>
      <p>All identifiers and histories were synthetic. The demo keeps the signing key with the issuer. Aggregate rejection counters are bounded and can be dropped, so the completeness claim covers persisted events only.</p>""",
            ),
            (
                "02 / Signed requests",
                f"""<h2>Measure the write before timing the queue</h2>
      <p>Five rounds alternated the order of the four configurations. Each trial recreated the receiver processes, warmed up with three signed holds, then timed six fresh holds. Each hold was cancelled before the next request. The client used distinct idempotency keys and normal issuer limits.</p>
      {timings}
      <small>Client wall time in milliseconds. Nearest-rank p95 and p99. With thirty samples, p99 is the slowest request. Warm-up writes and cancellations are excluded.</small>
      <h3>Median signed hold per trial</h3>{plot(chart, 2, " ms")}
      <p>The receivers share one CPU of quota. The receiver and issuer JVMs use tier-one compilation throughout to bound cold-start variability. Enabled workers share 1.5 CPUs. One receiver is addressed directly, while two receivers use a round-robin gateway. The publisher, broker and backing services are separate. The off condition stops the worker and publisher processes and turns off capture. Other infrastructure remains provisioned.</p>
      <p>There were {signed["events"]} committed transitions. Every enabled trial captured exactly eighteen and every disabled trial captured zero. This condition checks integration overhead during sequential requests. It does not estimate saturation throughput.</p>
      <aside>Docker Desktop had 16 logical CPUs and 23.4 GiB of memory. Other experiments ran concurrently. Changes in host contention, the gateway and JVM warm-up can affect the measurements. The table is descriptive. It cannot attribute a speedup or a slowdown solely to adding consumers.</aside>""",
            ),
            (
                "03 / Warm-up control",
                warmup_page(trials, control["trials"]),
            ),
            (
                "04 / Event volume",
                f"""<h2>Follow the backlog to the last document</h2>
      <p>Each burst inserts closed minute buckets directly into the outbox. Fifty distinct minutes belong to one member-hour. Three workers consume the stream. This regular rejection-only shape stresses delivery and projection, while keeping the number of inference jobs explicit.</p>
      {volumes}
      <small>¹ Cumulative documents with all projected fields compared to PostgreSQL, including 160 initial events. Every stage must drain before an audit. Events/s divides the injected count by the drain time after insertion and ANALYZE. Some processing can overlap this setup, and polling adds delay.</small>
      <h3>Outstanding share during the million-event burst</h3>
      {trace(last["samples"])}
      <small>The lines show the three pending counts divided by one million. Stages run concurrently. Lines interpolate between observations.</small>
      <p>The first zero pending counts appeared at {empty_at[0]:,.0f} s for receipt, {empty_at[1]:,.0f} s for indexing and {empty_at[2]:,.0f} s for assessment. Including setup, the largest burst averaged {elapsed_rate:,.1f} events/s before the audit. The worker compared every projected field in UUID order. The driver checked member-hour counts and rejection totals.</p>
      <h3>One hour at a fixed arrival schedule</h3>
      <p>An earlier two-worker build injected fifty new member events every ten seconds. It ran for {soak["elapsed"]:.1f} seconds including final drain. The final count was {soak["total"]:,}, including the original 160. Across sixty snapshots, pending counts peaked at {peak["missing"]} unreceived, {peak["unindexed"]} unindexed and {peak["unscored"]} unassessed. The largest cumulative p95 from enqueue to recorded indexing was {slow:.1f} ms.</p>
      <aside>These samples were taken directly after every sixth insert. The soak checked final database counts and drain. The exact document comparison above belongs to the separate burst run. The later build coalesced member-hour work and reduced transaction conflicts during indexing.</aside>""",
            ),
            (
                "05 / Fault injection",
                f"""<h2>What survived a failure?</h2>
      <p>All faults were applied to a disposable local project. The issuer, session controls and normal approval limits remained enabled. The fault run ended with {faults["matched_documents"]:,} fully compared search documents.</p>
      <h3>Delivery and membership</h3>
      <p>The test stopped Kafka, Elasticsearch and the forest separately. Each time it issued and cancelled a fresh hold before restoring the dependency. Replaying a signed request produced the existing receipt. Killing one worker during a burst left its survivor to drain the queue plus a fresh thousand events in {faults["survivor_drain_s"]:.2f} seconds, including injection and polling.</p>
      <h3>Isolation of bad inputs</h3>
      <p>A malformed pointer produced one offset quarantine entry. A temporary ingest pipeline made one item violate the search mapping. The other 999 documents reached the index. The test removed the fault, explicitly released the failed item for retry and rechecked the projection. Paused model inference left pending rows that recovered after the pause ended.</p>
      <h3>Audit and event time</h3>
      <p>Two independent reviewer sessions attempted the same version. One succeeded, the other received HTTP 409. A second accepted decision closed the case. Replaying the event set left exactly two review records. An event arriving twelve hours late corrected the day total while the ten-minute and one-hour totals stayed fixed.</p>
      <h3>Rebuilding under writes</h3>
      <p>A transaction-scoped advisory lock serialized projection writers. The rebuilding process checked bulk acknowledgements and count before an alias update. A new burst arrived during that operation. Readers could still query the alias, and pending records drained after cutover. The previous index remained available. Reverting without first reconciling new arrivals could serve stale data.</p>
      <h3>What went wrong during setup</h3>
      <p>Four earlier runs stopped with command errors. We corrected the worker image tag and the disabled-worker scale argument. Startup under constrained CPU also exposed costly health probes. The signed experiment now probes the same receiver endpoint with curl and bounds tiered compilation on both the issuer and receivers. We kept the original deadlines and preserved the failed receipts.</p>
      <aside><strong>What remains open.</strong> The experiment checks bounded failure scenarios. A broker cluster partition, a storage failure, prolonged retry pressure, automated old-index retirement and disaster recovery across hosts require separate testing.</aside>""",
            ),
            (
                "06 / Operations",
                f"""<h2>Look beyond the consumer offset</h2>
      {image("delivery.png", "Figure 1. Grafana during the local recovery exercise. Each process exposes only aggregate measurements.")}
      <p>Five scrape targets supplied the eight panels. Compare the age of the oldest queued event with the index backlog and pending inference count. At the first sample with all one million receipts, {received[2]:,} events still lacked index acknowledgements and {received[3]:,} awaited assessment. The pipeline took another {last["drain_s"]-received[0]:,.0f} seconds to drain. Process latency gauges cover up to 1,024 recent observations.</p>
      <p>Verification compared {check["matched_documents"]} documents and checked four review budgets. Chromium exercised budget changes at desktop and mobile widths. Run <code>distributed-verify</code>, <code>resilience-test</code> and <code>distributed-benchmark</code> using either launcher. See <a href="README.md">the evidence manifest</a> for source files, failed attempts and scope.</p>
      <h3>Engineering references</h3><small><a href="https://kafka.apache.org/42/design/design/">Kafka design and delivery semantics</a> · <a href="https://www.postgresql.org/docs/18/explicit-locking.html">PostgreSQL advisory locks</a> · <a href="https://www.postgresql.org/docs/18/sql-select.html">Queue selection with SKIP LOCKED</a> · <a href="https://www.elastic.co/docs/manage-data/data-store/aliases">Elasticsearch aliases</a> · <a href="https://www.elastic.co/docs/api/doc/elasticsearch/operation/operation-bulk">Bulk item responses</a>.</small>""",
            ),
        ],
    )


if __name__ == "__main__":
    scaling()
