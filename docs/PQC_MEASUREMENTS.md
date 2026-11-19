# PQC admission measurements

This document describes the committed experiment and how to read its observations. The [frozen plan](measurement/pqc-v0.2-plan.json) was committed as `57dffd7` before comparison evaluation. Its exact SHA-256 is `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`. A changed plan requires a separately versioned experiment; the CLI refuses different bytes.

## Treatments and resources

The historical v1 executable is a two-receiver baseline. The four signed arms have the same two-receiver/one-issuer topology and vary only Ed25519 versus ML-DSA-65 and approval budget off versus on. All original identity, CSRF, request, raw rate, booking, allowance and SQL controls stay enabled. Alternative algorithms/budgets cannot be activated in either normal product artifact.

Each native child has a 256 MiB maximum heap and `ActiveProcessorCount=2`. That setting is a JVM sizing hint, not a physical CPU quota. The PostgreSQL fixture has an actual two-CPU/512 MiB Docker quota and IPv4 loopback publication. Native JVMs share the contended Windows host. The runner uses 16 intent workers and a fixed 512-position harness queue; queue lateness counts against the offered deadline. Product admission itself has no waiting queue.

Three seeds, `2026111901`, `2026111902` and `2026111903`, determine arm order, benign intent order and retry jitter. Every seed remains visible. Medians and min/max over three repetitions describe these runs; they do not establish population confidence or production capacity.

## Physical workloads

One hundred synthetic authenticated actors each offer two different, uncontended future holds. The 200 benign intents arrive 75 ms apart. A second study offers 100 legitimate Studio North intents at 150 ms spacing, first alone and then with 300 Harbor requests at 20 ms spacing. These use separate fresh datasets. Identity/CSRF setup and eight uniform hold/cancel warmup cycles are outside timing.

Every intent keeps a five-second deadline from its scheduled arrival, including scheduler/queue lateness. An individual HTTP attempt is bounded by two seconds and the remaining deadline. Only transport failures, 429 and 503 are retried with the same intent/key and seeded 40–100 ms backoff. A Retry-After beyond the remaining deadline ends the intent. Failed or late eligible results count as false positives. Genuine slot conflicts are excluded; benign and quiet legitimate slots are declared uncontended.

p50/p95/p99 use nearest-rank percentiles over all eligible terminal results, including unsuccessful ones. Successful-only p95 is separately exported. Latency starts at offered arrival, not at the last successful retry.

## Calling-thread and transport observations

A fixed telemetry SPI surrounds ledger accounting, signing, the complete issuer call, verification and transactional booking. The normal implementation is a no-op. The measurement collector records calling-thread CPU nanoseconds, allocated bytes, elapsed time, calls and failures. Async JSSE/server work on other threads is excluded. Whole-process CPU deltas are exported separately through ProcessHandle. Unsupported observations are null, never a fabricated zero. The historical executable has no stage instrumentation.

An opaque bounded loopback TCP bridge counts the actual TLS stream bytes observed in each direction between receivers and issuer. TLS remains end to end, including normal chain/hostname checks and exact leaf pins. The meter does not decrypt or export payloads. It includes TLS framing and handshakes that occur in the measured interval, and excludes TCP/IP headers and retransmissions. Warmup/health traffic is outside that interval.

Compact JWS counts/encoded lengths, browser request entity bytes offered to HttpClient, received browser response entity bytes and encrypted internal stream bytes are different fields. Failed offered browser bodies are not asserted to have reached the wire. Maximum JWS length is cumulative since process start; workload counts/byte sums are deltas.

## Logical decision-time studies

The owner advances only a drained disposable dataset. Logical seconds and slot-minutes are not elapsed physical time or throughput. Each study has independent business/admission/session state; trusted fixture reset is not a product capability.

- **Expiry and reacquisition:** one actor, ten 60-second rounds, two fresh-key attempts per round, the original 120-second hold TTL and two-live-hold allowance. Integrate actual stored unconfirmed intervals, clipped to a 600-decision-second horizon.
- **Cancellation:** six sequential fresh hold/cancel cycles. Approval charges are not refunded.
- **Competing slots:** another actor holds a target; the legitimate actor makes three distinct occupied-slot attempts and then one free-slot attempt. Known occupied targets have their own observations. A denial on the final genuinely free intent remains a false positive, exposing the policy's usability cost.
- **Many valid actors:** 100 authorized actors each offer two holds on different slots. Report successful attempts, sampled peak active holds and active holds at the end. Per-actor limits do not identify a distributed population.

The live database clock's monotonicity trigger stays enforced. Discarding a fully drained fixture dataset recreates its singleton clock row; it does not issue a backward update against a live clock, weaken a committed migration or affect persistent local history.

## Gates fixed before evaluation

| Gate | Requirement |
| --- | --- |
| Observed unauthorized/duplicate effects | Zero independently queried relational/allowance/redemption invariant violations |
| Benign false positives | Strictly below 1% |
| Quiet workspace headroom | At least 95% of its own unstressed successful-intent count |
| Single-actor expiry occupancy | At least 50% lower than the historical baseline |
| Algorithm overhead | ML-DSA benign p95 at most 150 ms above same-topology Ed25519, for each budget setting |

Every seed is evaluated. Failed gates remain FAIL; missing prerequisites or interrupted observations remain ERROR/INCOMPLETE. Business gate failures differ from a broken measurement fixture. The security rehearsal separately exercises forged authority, expiry, replay, outage and trust replacement; a zero invariant count in a benign workload is not a universal attack-resistance claim.

## Reproduction and evidence boundaries

```powershell
./slotkeeper.ps1 pqc-rehearse
./slotkeeper.ps1 pqc-measure
./slotkeeper.ps1 pqc-browser
```

Use the corresponding Bash action on native Linux. Current Windows execution is observed; a native Linux run is not implied by syntax/shared-code checks.

Public exports contain typed synthetic outcomes, counters and hashes. Private keys, session state, complete permits, request bodies, credentials, raw process output and runtime folders are excluded. The original v0.1.0 tag and evidence are unchanged. Interrupted folders lacking a completed report are incomplete.

The exact historical baseline binary is deliberately outside Git at `.local/v1-baseline/application-v1-baseline.jar`, SHA-256 `78b286c6c4526fc0c5f2a576a39feb20fe5dd500052b3c2173dc3f9d959e9542`. Its pre-change production source was `f939a731820f276d107e58e3767bf7fcef8ea12a`; the baseline fixture correction changed tests only. Reproducing the identical five-arm dataset requires those exact binary bytes. A missing/different artifact is reported as ERROR, not silently replaced. The source and isolated four signed treatments remain inspectable independently; the repository does not distribute this 40 MiB historical binary.

The protocol uses ML-DSA-65 with the empty RFC 9964 context. The service channel is classical TLS 1.3. Signatures establish the authority of a permit; the measured abuse reduction, if observed, comes from the policy. Compromised receivers/signers/writers and many-account abuse remain explicit limits.
