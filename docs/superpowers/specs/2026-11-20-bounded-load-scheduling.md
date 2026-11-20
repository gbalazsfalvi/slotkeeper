# Bounded physical load scheduling

## Goal and authority

Fix the demonstrated client-side retry-sleep head-of-line blocking without relaxing any original acceptance threshold or changing offered workloads, keys, seeds, profiles, resource ceilings, retry decisions or offered deadlines. This is an instrumentation correction within the owner's authorized failure investigation. All work stays local. The owner prohibited intervention in unrelated containers; that prohibition persists.

## Evidence and choice

The source371 full comparison completed with51 PASS /3 FAIL. All five original failed gate/arm/seed matches passed, but three other gates failed, so acceptance is still open. The [controlled real-HTTP diagnostic](../../evidence/pqc-load-driver-diagnostic/README.md) demonstrated an eligible request missing its five-second deadline because sixteen workers were sleeping between pressure retries. The existing physical driver parks a worker before its offered arrival and throughout BrowserActor.hold's retry sleeps.

Keep sixteen platform HTTP-worker threads and a maximum of512 accepted pending intents. Each intent owns at most one scheduled continuation, so the delayed-work queue is bounded by that admission limit; at most sixteen continuations execute HTTP work at once. Schedule offered arrivals and retry-ready times with the same fixed-size ScheduledThreadPoolExecutor; do not use extra virtual/network workers or tenant priority. Waiting callbacks do not occupy a worker. A 513th accepted offer is rejected before any request starts. The frozen workloads offer at most400 intents.

This changes the client's blocking execution model. More than sixteen logical intents can be alive while waiting, as already allocated queued intents were before, but no more than sixteen worker steps/HTTP attempts run at once. Report logical peak and worker/pending-continuation peaks separately; never relabel logical concurrency as sixteen. Old and new client models have distinct input hashes, and old observations remain unchanged. A passing new model cannot rewrite a blocking-model FAIL or isolate historical per-request causes.

## Required behavior

- Preserve frozen workload bytes/SHA4502, all54 gate calculations/thresholds, all15 executions, and every previous failure/error/incomplete export.
- Preserve5000 ms offered deadlines,2000 ms attempts,150-attempt ceiling, seeded40–100 ms backoff, Retry-After handling, intent/key reuse, full-body response acknowledgements and server completion/epoch fences. Lateness and retry waiting still count from the original offered timestamp. A past-due callback cannot restart a deadline.
- Extract one resumable hold-attempt state in BrowserActor. Its existing sequential hold helper uses that exact state with blocking waits for the logical/functional callers; the physical driver schedules individual state transitions instead. Keep exchange/cancellation/unacknowledged behavior unchanged.
- TimedHoldDriver.execute(List<Offer>) returns samples in offered order and observed maximum live logical intents, active workers and pending continuations. Offer contains actor, intent, original monotonic offered timestamp and random seed. Keep each state's handoff serial; do not duplicate an attempt or continuation.
- Reject oversized admission, preserve failures exceptionally, release owned workers on success/error/interruption, and never generate PASS for abandoned work. Interrupted HTTP attempts must retain the existing unacknowledged-exchange marker.
- Keep product API/issuer, pools, permissions, clock, locks, quotas, migrations, cryptography and launch configuration unchanged. Only the isolated measurement artifact changes.

## Validation and interpretation

Start with a real-HTTP regression against a behavior-preserving extraction of the old execution loop: a standalone quiet control passes but the queued quiet request fails while pressure clients wait for Retry-After. Then pass the same test using resumable scheduling. Also pin late arrivals, Retry-After beyond the remaining deadline,512/513 admission boundaries and interruption cleanup. Observe worker maximum<=16 and pending maximum<=512, including more than sixteen live logical intents.

After focused tests and method review, perform fresh whole verification, all eight browser cases and exactly one complete frozen15-arm comparison at the final new input. Record its outcome without unchanged repeat-until-green selection. Native timing remains source-specific and does not establish production capacity or an isolated cryptographic cost. Canonical adoption remains conditional on current-source54/54 plus the existing separate normal-build, signed two-receiver, source-qualification and history/config/key-preservation proofs.
