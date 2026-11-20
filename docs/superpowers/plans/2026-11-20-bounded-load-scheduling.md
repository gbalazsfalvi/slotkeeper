# Bounded Physical Load Scheduling Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Existing inline execution authorization persists; continue in the reused worktree.

**Goal:** Remove demonstrated idle-wait starvation in the measurement client without relaxing frozen acceptance or increasing HTTP-worker/queue limits.

**Architecture:** BrowserActor exposes one serial resumable hold state; its existing synchronous helper and a fixed sixteen-thread timed physical driver share the same attempt/retry policy. At most512 admitted offers and one continuation per offer bound pending work. Source-specific driver metadata reports live logical intents separately from active workers.

**Tech Stack:** Existing Java21/JUnit5/JDK HTTP and scheduling APIs; no new dependencies.

**Spec:** [Bounded physical load scheduling](../specs/2026-11-20-bounded-load-scheduling.md).

## Global Constraints

Local only; English code/comments/docs. Frozen workload4502 unchanged, all54 thresholds unchanged, all15 observations retained.16 platform HTTP workers,512 accepted pending offers,5000 ms offered deadlines,2000 ms attempts,150 attempts maximum, same seeded40–100 ms/Retry-After policy. Preserve complete response/epoch fences, actor/key identity and every earlier outcome. No product, permission, migration, clock, pool or external-resource change.

## Review Focus

1. A callback runs late: original offered deadline and lateness remain authoritative; no reset.
2. Retry-After exceeds remaining time: stop at the same response, not a scheduled extension.
3. Shutdown races a retry handoff: no lost/canceled callback can become PASS or leak workers.
4. Many timed offers/retries: accepted intents<=512 and active worker steps<=16; report logical concurrency honestly.
5. A canceled physical exchange: existing baseline unacknowledged poisoning and server/epoch fences remain binding.

### Task1: Characterize and repair bounded timed execution

**Files:** Create measurement/.../TimedHoldDriver.java and measurement/src/test/.../TimedHoldDriverTest.java; modify measurement/.../BrowserActor.java and measurement/.../LoadDriver.java.

**Interfaces:** TimedHoldDriver.Offer(BrowserActor,WorkloadIntent,long offeredNanos,long randomSeed); execute(List<Offer>) -> Run(samples,maximumConcurrentIntents,maximumActiveWorkers,maximumPendingContinuations). BrowserActor.startHold(intent,offeredNanos,deadlineMillis,Random) -> Hold with attempt(), readyAtNanos(), finished(), sample(); one continuation owns each state at a time. The legacy hold method drives the same state synchronously.

- [x] Add actual loopback-HTTP tests for retry isolation with an independently successful quiet control, a past-due offer, overlong Retry-After,512/513 admission and interrupted-run cleanup. No mocked database or product-capacity claim.
- [x] Extract the old sixteen-worker blocking loop into TimedHoldDriver without fixing it; watch the quiet-isolation regression fail for actual deadline loss.
- [x] Extract resumable attempt/retry state and use the sixteen-thread scheduled executor for only ready steps. Bound admitted offers to512; keep at most one continuation per offer and preserve all sample/timing semantics.
- [x] Wire LoadDriver's unchanged offered list/seed mapping to TimedHoldDriver, add explicit driver-model/cap/peak metadata, preserve epoch/body fences and real invariant queries.
- [x] Pass all focused measurement unit tests, formatting and Javadoc; commit. Record actual source and test outputs.

### Task2: Verify and close the correction

**Files:** Fresh source-specific evidence under docs/evidence; README, method/review/research/DELIVERY/evidence index and actual captures; existing canonical adoption helpers.

- [x] Run fresh whole verification and all eight actual browser cases at the final source. Preserve any failed verification.
- [x] Declare before execution and run exactly one complete frozen15-arm comparison. Require all54 original gates and observed worker/pending limits before claiming acceptance; retain any failure literally.
- [x] Curate immutable typed exports and correct live documentation without assigning old observations to new code. State changed client execution model and shared-host attribution limits.
- [x] On actual acceptance only, perform guarded local main adoption, normal build, signed two-receiver replay/cancel, actual source qualification and existing history/config/key preservation. No remote publication.


## Actual Task 2 observations — 20 November 2026

Final input A9 (`a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290`, 265 files) passed fresh 232 Java/43 XML, 18 React, 15 security and eight browser cases, retries disabled. The first timed-model collection retained 49 PASS / 1 valid latency FAIL / 4 INCOMPLETE after one PostgreSQL-bootstrap ERROR. Exactly two fresh owned database checks passed before the separately declared single complete replacement. The unchanged-input replacement completed all fifteen executions and retained **48 PASS/6 FAIL**, with no source drift. Physical worker/pending peaks 16/400 stayed within 16/512 and queried invariants were zero. No further unchanged acceptance repetition was run.

The separate selected diagnostic used the unchanged installed V2 driver and 100 actual child-classpath JARs, 100 ms database-state sampling and owned-process JFR. All diagnostic eligible requests completed, but benign p95 was 2442.3975 ms and stressed quiet p95 was 1237.7906 ms. No blocked-state rows were sampled; many transactions awaited client input. This is diagnostic-only, with observer/profiler and shared-host limitations, and cannot replace a gate or uniquely explain old failures. [Actual comparison](../../evidence/pqc-timed-driver-complete-performance/README.md), [diagnostic](../../evidence/pqc-timed-driver-wait-diagnostic/README.md).

The original runtime/main was not advanced. Canonical adoption remains pending actual performance acceptance and then its separate source/build/history/config/key proofs. Original exporter bytes remain immutable; four curated README links/inventories received a disclosed [metadata-only correction](../../evidence/README_LINK_CORRECTIONS.md). All ten judgments/costs and the one deferred finite test-entrypoint cleanup Minor are in the live review record. No GitHub/release/website, foreign-container or machine-policy action occurred.


## Subsequent scoped mutation result

A measured reduction from two receiver pool checkouts to one was confirmed by real PostgreSQL. The clock regression fixture was repaired after a failed verification attempt. At the final input, 233 Java tests, 18 React tests, 15 security categories and all eight browser journeys passed. The unchanged workload met all 54 gates in 15 executions. The local main adoption confirmed normal startup, signed hold and exact receipt replay across two receivers, cancellation and preservation of historical database rows and signing material. [Performance evidence](../../evidence/pqc-scoped-mutation-performance/README.md) and [adoption evidence](../../evidence/pqc-performance-local-adoption/README.md).
