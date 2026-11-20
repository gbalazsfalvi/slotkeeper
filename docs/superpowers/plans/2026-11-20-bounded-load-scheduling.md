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

- [ ] Run fresh whole verification and all eight actual browser cases at the final source. Preserve any failed verification.
- [ ] Declare before execution and run exactly one complete frozen15-arm comparison. Require all54 original gates and observed worker/pending limits before claiming acceptance; retain any failure literally.
- [ ] Curate immutable typed exports and correct live documentation without assigning old observations to new code. State changed client execution model and shared-host attribution limits.
- [ ] On actual acceptance only, perform guarded local main adoption, normal build, signed two-receiver replay/cancel, actual source qualification and existing history/config/key preservation. No remote publication.
