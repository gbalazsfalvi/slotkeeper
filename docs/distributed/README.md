# Distributed Booking Intelligence

This local extension separates the reservation write, publication, receipt and review paths. The original signed booking flow remains the authority. All examples use synthetic data.

## Read the experiments

| Study | Interactive report | Printable report | Machine-readable inputs |
| --- | --- | --- | --- |
| Scaling an Event-Driven Booking Intelligence Platform | [HTML](scaling.html) | [PDF](scaling.pdf) | [signed](signed.json), [warm-up control](control.json), [bursts](volume.json), [paced run](soak.json), [faults](resilience.json), [browser and scope](verification.json) |
| Budget-Constrained Anomaly Ranking | [HTML](ranking.html) | [PDF](ranking.pdf) | [all seeds, configurations and intervals](ranking.json) |

Open the downloaded HTML files in a browser. Charts respond to the scenario selector without network access. The PDF freezes the default scenario. The JSON files preserve the numerical observations independently of the presentation.

## Local entry points

Use the repository toolchains and Docker Desktop. In PowerShell, substitute `./slotkeeper.ps1` for `./slotkeeper.sh`. Start one command at a time for comparable timings. Keep ports available during startup and leave the Docker context on the local desktop.

| Command | Scope |
| --- | --- |
| `./slotkeeper.sh distributed-demo` | Starts two receivers, a gateway, publisher, two workers, broker, storage, inference, dashboards, Schema Registry and a read-only Kafka UI |
| `./slotkeeper.sh events-verify` | Tests the [JSON contract and group failure routes](../booking-events/README.md) and measures two handoff paths in a separate project |
| `./slotkeeper.sh distributed-down` | Stops the owned distributed demo, retaining its data volumes |
| `./slotkeeper.sh distributed-verify` | Verifies all four review budgets, access boundaries, exact projection fields and Chromium journeys on a fresh fixture |
| `./slotkeeper.sh resilience-test` | Exercises outages, replay, late data, worker death, quarantine, partial bulk failure, rebuild and monitoring in an isolated project |
| `./slotkeeper.sh distributed-benchmark` | Runs the signed crossover, its warm-up control, three growing bursts and a real sixty-minute paced stream sequentially. Allow several hours on a laptop. |
| `./slotkeeper.sh ranking-research` | Runs deterministic ranking tests and repeats the million-case experiment inside the pinned, network-disabled model image |

Results go to `.local/distributed/`. Each measurement uses a new project identity. Temporary containers and networks are stopped after the run. The launcher leaves named volumes intact. A failure remains visible in its original receipt and does not become a successful trial on retry. Console logs and runtime credentials stay outside the report.

Open [the gateway](http://127.0.0.1:4208), sign in with the local demo administrator `morgan`, and select **Activity → Model comparison** in Harbor Works. The login password is the public demo password in the root guide. Choose a day and a review budget. If the last completed hour belongs to yesterday, select yesterday. A rank with a hash mark is within budget. Select the member reference to see the raw scores, percentile contributions and preceding hour. No ranking action writes a review.

The [operator dashboard](http://127.0.0.1:3017/d/slotkeeper-delivery), [Prometheus](http://127.0.0.1:9097) and [Kibana](http://127.0.0.1:5629/app/dashboards#/view/slotkeeper-operations) are local tools. The gateway and receivers bind to loopback. The broker and Elasticsearch have no published ports. The service network assumes a trusted local machine. The demo has no production authentication layer in front of the observability tools.

## Watch one booking in Kafka

1. Open [Slotkeeper](http://127.0.0.1:4208) as the Harbor Works administrator `morgan`. In **Activity**, select **Watch Kafka live**. The second tab opens [the JSON booking topic in Live mode](http://localhost:8087/ui/clusters/slotkeeper/all-topics/slotkeeper.booking-events.v2/messages?limit=100&mode=TAILING). An empty table is normal until a message arrives.
2. Keep the stream open. In Slotkeeper, choose **Book a room**, select an available time and click **Hold this time**. Return to the live tab to see the new record. Release the hold to see another record. Each transition gets a different event ID.
3. In **Activity > Event explorer**, click **Refresh insights** if necessary. Expand the record and match **Value** → `eventId` to the **Event ID** under the corresponding room and time. Indexing is asynchronous. A new message can take a moment to appear in search. If you opened the stream after booking, switch **Live** to **Newest** to read recent messages.
4. Read `eventType`, `workspace`, `room`, `startAt`, `endAt` and `status` in the value. The key combines the workspace ID and `memberReference`. The two transitions share a `correlationId`. A replay can deliver the same event ID at another offset.
5. The [consumer groups](http://localhost:8087/ui/clusters/slotkeeper/consumer-groups) show independent offsets for `slotkeeper.search.v2` and `slotkeeper.risk.v2`. Open **Schema Registry** and inspect `slotkeeper.booking-events.v2-value`. For [failure examples](../booking-events/README.md), use the disposable verification command. A healthy demo can have empty retry and dead-letter topics.

The [original live capture](../images/kafka-live.png) and [matching search results](../images/kafka-events.png) document the v1 pointer stream. Earlier records, demo seeds and aggregated rejection counters remain on v1. The separate `slotkeeper.slot-released.v1` topic serves slot alerts.

The observer uses [Kafbat UI v1.5.1](https://github.com/kafbat/kafka-ui/releases/tag/v1.5.1), pinned by image digest with [read-only mode](https://ui.docs.kafbat.io/configuration/misc-configuration-properties) and dynamic configuration disabled. Only the distributed demo includes the overlay. It binds to IPv4 loopback on port 8087 and connects to `kafka:9092` inside Compose. The link uses `localhost` to keep the gateway's host-only cookies separate. There is no separate login, and the viewer can read all synthetic topics across workspaces. Use only on a trusted local machine. The UI restriction does not replace broker ACLs. `distributed-down` stops the viewer with the demo.

## Boundaries and recovery

- The opt-in database trigger captures successful transitions inside the reservation transaction. Minute-level rejection counters are best effort. An early process exit can discard an unflushed counter.
- The API JVM runs the rejection flusher. It skips the embedded relay, inference, projection and maintenance loops. The dedicated publisher can read only the event fields needed for publication and outbox age. Its event update privilege is limited to the lease deadline and publication timestamp. The worker has no booking-table grant or signing key. The API still owns the capture and review columns it needs. This is a local role boundary, not a row-level access policy.
- The earlier benchmark profiles use a v1 UUID pointer with a workspace-scoped pseudonymous key. The distributed demo uses [v2 JSON](../booking-events/README.md) for new booking transitions. Three partitions bound parallel receipt. A consumer writes durable receipt state before an offset commit. Unknown well-formed pointers cannot invent a booking. Malformed v1 records store partition and offset in quarantine. Each v2 group routes invalid records to its own dead-letter topic. Re-delivery can repeat computation.
- Workers claim scoring rows using row locks and serialize same-member computation with a transaction advisory lock. They inspect pending member-hour event times in order, preserving a threshold crossing. Later events can revise the next 24 hours of mutable observations. An opened case retains its evidence. Inference writes check the observation timestamp and vector and cannot open a case.
- A separate advisory lock serializes search writers and rebuilds across JVMs. A rebuild writes to a versioned index, checks item acknowledgements and count, refreshes and atomically switches the alias. Arrivals stay pending while the lock is held. A quiescent field-by-field audit provides stronger evidence than the count gate alone. A stale previous index is retained for inspection. Reconcile all newer events before using it as a rollback target. Retire old generations manually under a separate retention policy. The 30-day active-index purge does not erase historical generations.
- A worker or publisher may be restarted independently. A lease is eligible again after 30 seconds. Monitor both receipt lag and pending search or model work. A successful write can be visible in History before it appears in search. If the projection is lost, the worker can rebuild the active alias from retained receipts. Preserve the PostgreSQL data and its audit trail.
- The standalone worker image reuses the verified executable JAR with a different non-web composition root. The image contains the application classes. The running process has a separate pool, identity, network configuration and lifecycle.

## Ranking contract

`GET /api/workspaces/{workspaceId}/analytics/rankings?date=2026-12-16&budget=20` requires an active workspace administrator. The date is local to the workspace. The API accepts today and the previous 29 calendar dates. Supported budgets are 5, 10, 20 and 50. The service rejects an oversized population above 50,000 members instead of silently truncating it.

One database statement selects the latest stored assessment per member at or before the reported cutoff. A missing or mismatched forest version excludes the member from all four lists. The result gives observation times, model versions, raw scores, the normal-reference percentiles, ranks, overlap counts, unique picks and the shared member set. A refresh can include late data. Snapshot time describes the response, not an immutable historical archive. Percentiles are comparisons with synthetic normals. They are not abuse probabilities.

In the research data, the calendar creates the labels before the observations. Session intent is simulated independently of the score. Positive labels are unavailable in the product. The protocol is a local evaluation, not a validated deployment policy. The [frozen calibration](../../application/src/main/resources/daily-ecdf.json) is shared by the read-only UI and the reproducibility check. Secondary analyses include a percentile-only forest and a before/after comparison for the changed normal mixture.

## Interpreting the runs

The [interrupted attempts](attempts.json) preserve diagnostic samples and terminal status. They are excluded from completed trials. Do not mix the following attempts into the final distributions.

| Run | Stopping point | Change |
| --- | --- | --- |
| 0351115c87 | The audit command could not resolve the image tag after the 100,000-event drain. | Use a project-specific tag and keep the original default for older launchers. |
| da60260945 | Compose rejected a scale override for a disabled worker. | Stop the background processes and omit the override entirely in the off condition. |
| 6ecd7401be | The receiver health JVM exceeded the five-second container probe budget under a half-CPU quota. | Use the same HTTP status check with curl and the original connection and request deadlines. |
| d231b0118c | The issuer failed startup health checks under contention. | Bound tiered compilation on both JVM roles throughout the crossover. Retain the issuer's authenticated Java health check. |

The signed and control runs use the same [trial gateway configuration](../../docker/trial-gateway.conf) with independent upstream state in each nginx worker. The primary run used three gateway warm-up holds in the two-receiver arms. The follow-up sent three warm-up holds directly to each receiver. The three timed holds per member still went through the gateway in both arms. Member sessions were initialized through receiver A. The one-second diagnostic and the fourth position were selected after inspecting the primary data. They are descriptive and have no pass/fail effect.

A separate demo redeploy returned HTTP 502 after the upstream addresses changed. The launcher now recreates its gateway after rebuilding the receivers. Its shared upstream state and startup check exercise both owned receiver identities. The benchmark keeps the earlier routing policy in both arms. The demo and the signed experiment use the same lightweight receiver health probe and bounded tiered compilation. The volume and resilience fixtures use their normal JVM settings.

The hour-long run used the first split-process build. Before its timer started, the two workers were restarted because Elasticsearch was still starting when their first maintenance pass ran. The final overlay waits for the cluster health check. During setup the publisher received read access to the enqueue timestamp to compute queue age. The original soak receipt covers final counts and database drain. The current driver additionally audits the search projection on new runs. The burst run used the later coalescing build and the same narrow grant. Signed crossover runs also use the publisher reconnect status fix.

Docker Desktop reported 16 logical CPUs and 23.4 GiB of memory during the experiments (Engine 29.8.1, Compose 5.5.1). These measurements shared a development machine. They are descriptive and include interference from concurrent workloads. The signed study alternates order and keeps CPU quotas constant within each role. It does not isolate a causal Kafka cost. All scripts retain original command failures. No issuer or existing measurement threshold was lowered.

## Rebuilding the reports

Run `python -B scripts/evidence.py` against the checkout first. It checks the paired populations, aggregate metrics, signed sequences, burst counts, recovery markers and elapsed hour, then verifies [SHA256SUMS](SHA256SUMS). This offline check requires no Docker services. Use Python 3.11 or later.

After installing the web toolchain and Chromium, use these commands from the repository root. Rendering reads only the checked-in evidence. Generating new experimental receipts never silently overwrites these artifacts.

```sh
python -B scripts/studies.py
python -B scripts/scaling_study.py
node scripts/render-studies.cjs ranking scaling
```

PDF metadata can change between renders. Only after reviewing intentional changes, run `python -B scripts/evidence.py --write-manifest` and review the manifest diff. The Python scripts use only the standard library. The browser renderer checks print boundaries, chart interaction and a narrow viewport. The reports carry the run limitations and primary references. AI assisted the implementation, tests, experiment design and writing.
