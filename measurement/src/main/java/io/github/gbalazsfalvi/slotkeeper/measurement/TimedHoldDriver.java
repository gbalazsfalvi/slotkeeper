package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * Sixteen HTTP workers execute ready attempts. Offered-arrival and retry waits own queued
 * continuations instead of parking a worker needed by another ready intent.
 */
final class TimedHoldDriver {
  private static final int WORKERS = 16;
  private static final int PENDING_LIMIT = 512;

  private TimedHoldDriver() {}

  /** Original offered time and deterministic per-intent random stream; no restarted deadline. */
  record Offer(BrowserActor actor, WorkloadIntent intent, long offeredNanos, long randomSeed) {
    Offer {
      Objects.requireNonNull(actor);
      Objects.requireNonNull(intent);
    }
  }

  /** Logical waiting population is deliberately distinct from the bounded active worker count. */
  record Run(
      List<RequestSample> samples,
      int maximumConcurrentIntents,
      int maximumActiveWorkers,
      int maximumPendingContinuations) {}

  static Run execute(List<Offer> offers) throws Exception {
    List<Offer> accepted = List.copyOf(offers);
    if (accepted.size() > PENDING_LIMIT)
      throw new IllegalArgumentException("At most 512 offers are admitted.");
    var runner = new Runner();
    try {
      var jobs = new ArrayList<Job>();
      for (var offer : accepted) {
        var job = new Job(offer);
        jobs.add(job);
        runner.schedule(job);
      }
      var samples = new ArrayList<RequestSample>();
      for (var job : jobs) samples.add(job.result.get(45, TimeUnit.SECONDS));
      return new Run(
          List.copyOf(samples),
          logicalPeak(accepted, samples),
          runner.workerPeak.get(),
          runner.pendingPeak.get());
    } finally {
      runner.stop();
    }
  }

  /** Includes first-dispatch waiting, using the same original offered time as latency. */
  private static int logicalPeak(List<Offer> offers, List<RequestSample> samples) {
    var events = new ArrayList<LifeEvent>();
    for (int index = 0; index < offers.size(); index++) {
      long offered = offers.get(index).offeredNanos();
      long elapsed = samples.get(index).elapsedNanos();
      if (elapsed > 0) {
        events.add(new LifeEvent(offered, 1));
        events.add(new LifeEvent(offered + elapsed, -1));
      }
    }
    // Lifetimes are half-open: a completion at t precedes an arrival at that same t.
    events.sort(Comparator.comparingLong(LifeEvent::at).thenComparingInt(LifeEvent::change));
    int live = 0, peak = 0;
    for (var event : events) {
      live += event.change();
      peak = Math.max(peak, live);
    }
    return peak;
  }

  private record LifeEvent(long at, int change) {}

  /** A single continuation owns the mutable retry state; queue publication is its handoff. */
  private static final class Job {
    private final BrowserActor.Hold hold;
    private final CompletableFuture<RequestSample> result = new CompletableFuture<>();

    private Job(Offer offer) {
      hold =
          offer
              .actor()
              .startHold(
                  offer.intent(), offer.offeredNanos(), 5000, new Random(offer.randomSeed()));
    }
  }

  /** The queue bound follows from admission and one outstanding continuation per accepted job. */
  private static final class Runner {
    private final ScheduledThreadPoolExecutor executor =
        new ScheduledThreadPoolExecutor(
            WORKERS, Thread.ofPlatform().daemon().name("physical-http-worker-", 0).factory());
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicInteger workers = new AtomicInteger(), workerPeak = new AtomicInteger();
    private final AtomicInteger pending = new AtomicInteger(), pendingPeak = new AtomicInteger();

    private Runner() {
      executor.setMaximumPoolSize(WORKERS);
      executor.setRemoveOnCancelPolicy(true);
      executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
    }

    private void schedule(Job job) {
      if (closed.get() || job.result.isDone()) return;
      int queued = pending.incrementAndGet();
      pendingPeak.accumulateAndGet(queued, Math::max);
      if (queued > PENDING_LIMIT) {
        pending.decrementAndGet();
        job.result.completeExceptionally(
            new IllegalStateException("The pending continuation bound was exceeded."));
        return;
      }
      try {
        executor.schedule(
            () -> step(job),
            Math.max(0, job.hold.readyAtNanos() - System.nanoTime()),
            TimeUnit.NANOSECONDS);
      } catch (RuntimeException rejected) {
        pending.decrementAndGet();
        job.result.completeExceptionally(rejected);
      }
    }

    private void step(Job job) {
      pending.decrementAndGet();
      if (closed.get() || job.result.isDone()) return;
      workerPeak.accumulateAndGet(workers.incrementAndGet(), Math::max);
      boolean again = false;
      try {
        job.hold.attempt();
        if (job.hold.finished()) {
          job.result.complete(job.hold.sample());
        } else again = true;
      } catch (Throwable failure) {
        job.result.completeExceptionally(failure);
      } finally {
        workers.decrementAndGet();
      }
      // Release the current HTTP step before publishing its sole next continuation.
      if (again) schedule(job);
    }

    /** Interrupt work first, then bound drainage even if the caller is interrupted again. */
    private void stop() throws InterruptedException {
      closed.set(true);
      executor.shutdownNow();
      long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
      boolean interrupted = Thread.interrupted();
      boolean terminated = executor.isTerminated();
      while (!terminated && System.nanoTime() < deadline) {
        try {
          terminated =
              executor.awaitTermination(
                  Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        } catch (InterruptedException observed) {
          interrupted = true;
        }
      }
      if (interrupted) Thread.currentThread().interrupt();
      if (!terminated) throw new IllegalStateException("Owned HTTP workers did not drain.");
      if (interrupted)
        throw new InterruptedException("Owned HTTP workers drained after interruption.");
    }
  }
}
