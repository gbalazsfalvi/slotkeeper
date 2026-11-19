# Signed-admission review and collection qualification

## Performance correction - pre-review verification

This follow-up addresses the five performance failures without changing the frozen experiment. Verified code `254f016`, input `aa7085adeab6d06a2b164375e414446511a6b91f992f28ceb02ea8bc70cd2db0`, passed 221 fresh Java results, 18 React tests, fifteen security categories and eight browser journeys. One complete fifteen-arm comparison passed **54/54 unchanged gates**, with no source drift or selective recovery. [Current evidence](evidence/pqc-admission-performance/README.md) and the [cause investigation](research/2026-11-19-pqc-performance-correction.md) retain the original 49/5 and first correction 52/2 outcomes.

The review covers independent clock pooling/lifetimes, same-slot and room-update exclusion with shared room-read locks, unchanged completion fences/resources/policy, and honest attribution of service waits versus client dispatch delays. The implementation plan lists six explicit review-focus cases. The earlier completion-fence review and its decisions remain below as historical context.

Two correction-phase decisions are explicit. Task 1 consumed its already observed fresh 17-case native/Javadoc result instead of repeating identical work solely for task-done bookkeeping; any intervening source edit would have invalidated that shortcut, and final verification independently reran all 221 cases. The test-owner pool has two positions for one held blocker/query plus one nested query/observer; additional simultaneous long-held owner connections could exhaust it. An actual nested-owner regression and the complete fresh suite exercise the declared pattern.

The fresh whole-branch review examined `efdbc19..4dab660` after implementation and the first complete measurement collection. It identified no Critical issue, one Important measurement-isolation issue, and one Minor follow-up. The local product's signature, authority, transaction and receipt boundaries were reviewed separately from its measurement harness.

## Fresh correction review and fix pass

A fresh read-only whole-branch reviewer examined `76c7f4e..725de4a` and reported no Critical findings, one Important lifecycle race, and one Minor test-resource concern. The review was separate from the implementation context. Its integration verdict was **with fixes**.

The Important finding concerns lazy Hikari initialization racing with `DatabaseTime.close()`. A first acquisition can pass Hikari's closed check, pause before publishing its pool, and let closure return while that pool is still null. The pending acquisition can then create a backend that subsequent `close()` calls do not release. The earlier closed-clock test warmed the source first and did not cover this ordering.

The regression `closingDuringFirstPoolInitializationReleasesTheCreatedBackend` controls the actual Hikari initialization monitor and overlaps shutdown with the first real PostgreSQL observation. It observed **one surviving backend where zero was required** before the correction. The correction rejects new observations when shutdown is requested, permits admitted observations to share a lifecycle read guard, and waits for them under an exclusive shutdown guard before closing the source. Normal observations do not wait on shutdown or lose either existing semaphore position. `bothObservationPositionsReachSqlConcurrently` observes two actual PostgreSQL lock waiters while the clock row is held, preserving the two-position contract.

Both new cases and the complete **19-case clock class** passed with zero failures/errors/skips, and application Javadoc passed. Full fresh verification, browser checks and an unchanged complete comparison are required for the post-review source before canonical adoption. The pre-review 54/54 collection remains an immutable historical observation, not a result reassigned to modified code. There is no second review; the fix is established through its failing regression and subsequent passing checks.

### Deferred correction minor

The parent same-grant rehearsal still creates one standalone unit of work without explicitly closing its owned clock; two short-lived child worker entry points also rely on JVM exit. Their temporary housekeeping/idle-connection resources belong to finite test JVMs rather than the normal product. This remains a Minor test-resource cleanup, with a cost of transient test-process resource retention until retirement or exit. It was not included in the Important fix pass.


## Important finding and original evidence

A canceled HTTP future acknowledges the client outcome, not the completion of the receiver or issuer. The original harness joined client workers and then took metrics, queried invariants, reset shared identifiers and advanced decision time. It did not establish that late server work had stopped. Its final state and workload attribution claims therefore exceeded its evidence.

The original [50 PASS / four FAIL collection](evidence/pqc-admission/README.md), its raw samples, original hashes and earlier setup-error pilot remain unchanged. Their client-observed outcomes are retained; complete server-state attribution and independence of reused datasets are not established for that collection. Those numbers must not be substituted for a collection with a verified server-work fence.

## Correction verified by regressions

The measurement artifact adds a private completion control plane. It freezes and awaits both synchronous receiver mutation handlers, then the independent issuer, before final snapshots, invariant queries, dataset resets or decision-clock advances. Each boundary uses a fresh fixture epoch. Outbound issuer calls retain the epoch of their originating receiver request. A late old-epoch delivery cannot mutate a resumed dataset. The control files are unique, bounded and private; no control endpoint or comparison switch is added to either product executable.

The historical executable has synchronous booking handlers and no detached issuer. Fully consumed responses acknowledge those business operations. Any unacknowledged exchange poisons that fixture, including one followed by a successful retry: the run becomes INCOMPLETE and the owned processes are stopped rather than reusing its dataset. Maintenance workers are disabled in all comparison arms.

The frozen request counts, arrival spacing, seeds, resources, deadlines, budgets, algorithms and gates remain unchanged. The updated collector is identified by its new source hash and explicit boundary metadata. The original observations are not repaired retroactively.

The fix was verified with failing regressions followed by passing tests: a real HTTP timeout while a receiver waits on a PostgreSQL row, prevention of premature clock advancement, rejection of a late old epoch, successful current-epoch use, and an independent mTLS issuer that completes its charged signing work after its caller cancels. A canceled historical exchange is explicitly rejected as an acknowledgement. The full fresh verification then passed **207 Java results, zero failures/errors/skips, 18 React tests and all 15 security categories**, in 10 minutes 35 seconds with all 70 Gradle tasks executed.

Verified code revision: `5674da5`. Execution-input SHA-256: `895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d`. Independent browser verification passed all eight journeys under that identity. The corrected collection now has all 15 arm/seed observations and **49 PASS / 5 FAIL** gates. Its [snapshot](evidence/pqc-admission-fenced/README.md) retains the primary attempt's empty prerequisite ERROR and one preregistered, time-separated supplemental recovery. Fourteen original completed arms are byte-identical; no performance outcome was retried. No second reviewer or post-observation threshold tuning was used.

The fix establishes the declared observation boundaries; it does not make the performance gates pass. Default ML-DSA/budget-on quiet success was 100%, 93% and 50%, and its largest paired benign p95 overhead was 941.41 ms against the 150 ms gate. [The measurement document](PQC_MEASUREMENTS.md) reports all five failures and the assembly limitation.

## Deferred minor

The pre-fence Ed25519/budget-off seed `2026111902` observed 19 logical slot-minutes, ten successful holds, six quota denials and four slot conflicts. Its other repetitions observed 18 slot-minutes, ten successes and ten quota denials. The live database clock can advance physically, and no per-hold interval trace establishes the cause of the difference. That causal investigation and additional trace remain deferred. The raw observation is preserved with its unresolved cause.

## Review scope rulings

- Production capacity and algorithm-only causation remain outside this local shared-host comparison. Its cost is that these observations cannot establish an isolated algorithm comparison or production SLA.
- The trust-cutover test exercises cryptographic verifier processes. Full HTTP writer-drain orchestration remains an operational requirement; its cost is the absence of automated proof that every in-flight HTTP writer was revoked.
- FIPS validation, post-quantum service transport and universal bot detection remain outside the delivered scope. Its cost is residual classical-channel compromise and many-account inventory abuse.
- Exact historical executable reproduction remains an external SHA-pinned prerequisite, present in the author's local environment. Its cost is that a new clone needs those bytes for the identical five-arm comparison.

The later prerequisite-only recovery is the tenth execution decision. Its rule preceded the supplemental observation, excluded nonempty/performance failures, and preserved the original ERROR. Its cost is additional time/order/shared-host variability. [The complete ordered decision record](DELIVERY.md#execution-decisions-and-their-costs) includes the five earlier implementation decisions, these four scope rulings and that recovery decision.
