# Signed-admission review and collection qualification

## Scoped mutation follow-up

The verified receiver now checks membership and upserts the mutation counter with one connection checkout. A real PostgreSQL test observed two checkouts before the change and one after it, with no bucket written for a denied scope. A first fresh run exposed an error in the test fixture's clock update. The revised fixture advances from the stored fence and PostgreSQL wall time, with no production clock change. Fresh verification passed 233 Java tests and eight browser journeys. A complete source-matched collection passed all 54 gates in 15 runs. The local adoption passed the separate runtime and preservation checks. [Measurement and history](evidence/pqc-scoped-mutation-performance/README.md), [local runtime proof](evidence/pqc-performance-local-adoption/README.md).

## Earlier timed-client verified scope

The final timed-client input `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290` passed 232 Java tests, 18 React tests, 15 security categories and eight browser cases. The complete replacement retained **48 PASS / 6 FAIL**, not performance acceptance: [original evidence](evidence/pqc-timed-driver-complete-performance/README.md). All fifteen scheduled combinations are retained, no source drift. The [first same-input 49/1/4](evidence/pqc-timed-driver-performance/README.md), its valid latency failure and actual bootstrap ERROR remain unchanged.

The earlier clock/lifecycle review and the single [timed-client method/code review](PQC_TIMED_DRIVER_REVIEW.md) have distinct scopes. Their Important findings were corrected through observed native/real-HTTP RED/GREEN regressions and fresh whole verification. No second fix-pass review was requested. Code review does not replace dynamic performance acceptance, host integrity or canonical adoption. The [selected database-state/JFR diagnostic](evidence/pqc-timed-driver-wait-diagnostic/README.md) is additional observation, never recovered acceptance.

The same sixteen-worker/512-pending bounds and all original offered schedules, deadlines, retries and numerical gates remain binding. The changed scheduling model is disclosed; shared-host equal load, stable all-pass behavior, production capacity and unique historical causation are not established. Canonical adoption/preservation checks remain unperformed for this correction. The finite test-entrypoint owned-clock cleanup Minor remains deferred.

## Historical pre-review verification

This follow-up addresses the five performance failures without changing the frozen experiment. Verified code `254f016`, input `aa7085adeab6d06a2b164375e414446511a6b91f992f28ceb02ea8bc70cd2db0`, passed 221 fresh Java results, 18 React tests, fifteen security categories and eight browser journeys. One complete fifteen-arm comparison passed **54/54 unchanged gates**, with no source drift or selective recovery. [Pre-review evidence](evidence/pqc-admission-performance/README.md) and the [cause investigation](research/2026-11-19-pqc-performance-correction.md) retain the original 49/5 and first correction 52/2 outcomes.

The review covers independent clock pooling/lifetimes, same-slot and room-update exclusion with shared room-read locks, unchanged completion fences/resources/policy, and honest attribution of service waits versus client dispatch delays. The implementation plan lists six explicit review-focus cases. The earlier completion-fence review and its decisions remain below as historical context.

Two correction-phase decisions are explicit. Task 1 consumed its already observed fresh 17-case native/Javadoc result instead of repeating identical work solely for task-done bookkeeping; any intervening source edit would have invalidated that shortcut, and final verification independently reran all 221 cases. The test-owner pool has two positions for one held blocker/query plus one nested query/observer; additional simultaneous long-held owner connections could exhaust it. An actual nested-owner regression and the complete fresh suite exercise the declared pattern.

The fresh whole-branch review examined `efdbc19..4dab660` after implementation and the first complete measurement collection. It identified no Critical issue, one Important measurement-isolation issue, and one Minor follow-up. The local product's signature, authority, transaction and receipt boundaries were reviewed separately from its measurement harness.

## Fresh correction review and fix pass

A fresh read-only whole-branch reviewer examined `76c7f4e..725de4a` and reported no Critical findings, one Important lifecycle race, and one Minor test-resource concern. The review was separate from the implementation context. Its integration verdict was **with fixes**.

The Important finding concerns lazy Hikari initialization racing with `DatabaseTime.close()`. A first acquisition can pass Hikari's closed check, pause before publishing its pool, and let closure return while that pool is still null. The pending acquisition can then create a backend that subsequent `close()` calls do not release. The earlier closed-clock test warmed the source first and did not cover this ordering.

The regression `closingDuringFirstPoolInitializationReleasesTheCreatedBackend` controls the actual Hikari initialization monitor and overlaps shutdown with the first real PostgreSQL observation. It observed **one surviving backend where zero was required** before the correction. The correction rejects new observations when shutdown is requested, permits admitted observations to share a lifecycle read guard, and waits for them under an exclusive shutdown guard before closing the source. Normal observations do not wait on shutdown or lose either existing semaphore position. `bothObservationPositionsReachSqlConcurrently` observes two actual PostgreSQL lock waiters while the clock row is held, preserving the two-position contract.

Both new cases and the complete **19-case clock class** passed with zero failures/errors/skips, and application Javadoc passed. At that historical stage, fresh whole verification, browser checks and a complete comparison were required; subsequent exact-source outcomes are reported above. The pre-review 54/54 collection remains an immutable historical observation, not a result reassigned to modified code. There is no second review; the fix is established through its failing regression and subsequent passing checks.

### Deferred correction minor

The parent same-grant rehearsal still creates one standalone unit of work without explicitly closing its owned clock; two short-lived child worker entry points also rely on JVM exit. Their temporary housekeeping/idle-connection resources belong to finite test JVMs rather than the normal product. This remains a Minor test-resource cleanup, with a cost of transient test-process resource retention until retirement or exit. It was not included in the Important fix pass.


## Historical residual comparison while other work was running

After the Important lifecycle fix, fresh verification passed 223 Java results, zero failures/errors/skips, 41 new XML reports, 18 React tests and all fifteen security categories. All seventy Gradle tasks executed. Eight actual desktop/mobile browser cases passed with retries disabled. Those observations share input `e97688eec5885f1e3f1491e93ddbd7968b2b1cef0c5415b6601061f49f2853a2`.

The overnight comparison was interrupted during a PostgreSQL prerequisite and remains ERROR: thirteen completed executions, two errors, 46 PASS / 8 INCOMPLETE. The next preregistered complete repetition finished all fifteen executions at the same input, but has **45 PASS / 9 FAIL**. Both original exports and the selected waiting profile are preserved in the [residual evidence](evidence/pqc-admission-performance-residual/README.md). No result is converted to PASS or reassigned from the pre-review 54/54 collection. The owner confirmed other intensive work was running; diagnostic queueing/high machine CPU are qualified observations, not unique historical causation.

The Important startup/shutdown finding is functionally corrected by its native RED/GREEN regression, complete nineteen-case clock class and full 223-case verification. Performance acceptance was still open at that historical stage, and the later current-source result above remains failed. The [bounded host-readiness condition](measurement/2026-11-20-host-readiness-repetition.md) is `NOT_READY`; canonical adoption remains pending. There is no second review and no unrelated process/container or OS configuration change.

## Correction judgments and their costs

1. **Task completion evidence.** The initial clock task consumed its already observed fresh seventeen-case native/Javadoc result instead of repeating unchanged work for bookkeeping. Any intervening source edit would have invalidated that shortcut. Subsequent complete verification independently reran the entire final test catalog.
2. **Bounded test-owner capacity.** Two test-owner connections support one held blocker/query plus one nested query or observer. The actual nested-owner regression and full suite exercise that pattern. More than two simultaneous long-held owner capabilities could block setup and would require a deliberate fixture redesign.
3. **Independent local adoption.** Canonical main adoption requires its own guarded build, signed two-receiver HTTP/SQL proof and history/config/key preservation. The established five-file line-ending qualification is recorded separately; native timing is never assigned to a different byte identity or treated as Docker capacity. Reversible local completion is authorized without another integration menu or remote pull. The reused diagnostic worktree remains intact. The costs are a local main advance, retained diagnostic disk usage, and invalid adoption claims if source equivalence or preservation were wrong.
4. **Attribution boundaries.** The reported result is the bounded local experiment and demonstrated connection/lifecycle/locking mechanisms. Missing historical dispatch traces do not support unique causes for every old request, and three local repetitions do not establish production latency. Individual historical delays and a production SLA remain outside the evidence.
5. **Privacy and capture ownership.** The implementer checks the final public files against actual generated private password values and inspects the actual captures, without reopening private material for the reviewer. This exact-value and allowlisted-export inspection is not a detector for every unknown secret format, an independent security audit or an attestation of host integrity.

6. **Bounded owner-managed readiness.** The owner requested continuation and undertook pausing other intensive work, then explicitly declined implementer intervention in another project. The readiness audit was extended by one bounded twenty-minute drain observation and a fresh bounded ten-minute owner-managed observation, with identical CPU/cadence criteria and still at most one subsequent complete acceptance collection. The costs are up to thirty extra observation minutes and small retained files, without a guarantee that shared-host capacity becomes available or remains available. Failed readiness is not a performance PASS or authority to change another workload.




7. **Observed-load start.** Replace only the implementer-added quiet-start preparation gate with the declared numeric shared-host start after repeated owner instructions and an explicit prohibition on external intervention. Preserve every NOT_READY and performance outcome. Cost: no quiet-start/equal-load/algorithm-only/production-capacity claim; unchanged acceptance can still fail. Actual additional complete collection 49 PASS / 5 FAIL, no external operation.


8. **Bounded timed client model.** Controlled actual HTTP proved that sixteen workers sleeping for Retry-After could delay a ready eligible request beyond its original deadline. Move only arrival/retry waits to scheduled continuations within sixteen platform workers and 512 admitted offers. All thresholds, offered workloads, seeded retry choices, deadlines, acknowledgements and server fences remain unchanged. Cost: the client execution model and live-logical concurrency change, so old/new observations are not an unchanged-driver causal pair; preserve every source-specific FAIL and qualify timing. The new scoped model review leaves actual performance/host/adoption to fresh execution; it does not replace them.

9. **One complete replacement after prerequisite ERROR.** Preserve the first A9 collection's 49 PASS / 1 valid latency FAIL / 4 INCOMPLETE and fourteen PASS / one database-bootstrap ERROR. Exactly two fresh owned database bootstraps must pass before exactly one complete fifteen-execution replacement at unchanged source, gates and resources. No selected arm recovery or further unchanged repetition after a complete FAIL. Cost: one extra full collection and retained files; the same-source counterexample prevents stability, equal-load or isolated-causation claims even if a later collection passes.

10. **Correct curated metadata links without inventing provenance.** Four local comparison READMEs linked to a separate provenance file that was never exported. Point those links to the original report containing the real execution metadata and rehash only the outer curation inventories, with a [before/after record](evidence/README_LINK_CORRECTIONS.md). Every original exporter file, measured value, source identity and earlier ZIP stays byte-identical. Cost: these four curation-level README/inventory hashes change; their prior metadata remains in Git, and the correction must remain explicit rather than being presented as original exporter output.

## Deferred Minor

The one deferred correction Minor concerns explicit owned-clock cleanup in the finite parent rehearsal and two child worker entry points. Its cost is temporary test-JVM housekeeping/idle-connection retention until retirement or JVM exit; the normal product's clock ownership is explicit.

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


## Observed-load start correction

The owner repeatedly instructed continuation and explicitly prohibited intervention in an unrelated container. The implementer-added quiet-start preparation gate was replaced, before the next collection, by a declared numeric shared-host observation. All earlier NOT_READY points remain unchanged. This judgment's cost is the absence of a quiet-start, equal-load, algorithm-only or production-capacity claim; contention can still fail the original gates. The actual complete outcome was 49 PASS / 5 FAIL, all fifteen executions, retained in [its own snapshot](evidence/pqc-observed-load-comparison/README.md). Neither that outcome nor a later source optimization can rewrite an earlier result.
