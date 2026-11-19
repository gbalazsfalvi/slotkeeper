package io.github.gbalazsfalvi.slotkeeper.permit;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.*;

/** Two nonborrowable workspace positions bound process work without a request wait queue. */
public final class WorkspaceCapacity {
  private final Map<UUID, Semaphore> positions;
  private final AtomicInteger active = new AtomicInteger();
  private final AtomicInteger peak = new AtomicInteger();

  /**
   * Reserves one position for each of the two configured fixture workspaces.
   *
   * @param workspaces fixed server-owned workspace identities
   */
  public WorkspaceCapacity(Set<UUID> workspaces) {
    if (workspaces.size() != 2)
      throw new IllegalArgumentException("Two fixture workspaces are required.");
    Map<UUID, Semaphore> values = new HashMap<>();
    for (UUID workspace : workspaces)
      values.put(Objects.requireNonNull(workspace), new Semaphore(1));
    positions = Map.copyOf(values);
  }

  /**
   * Acquires immediately or fails without adding queued work or new scope entries.
   *
   * @param workspace already authorized workspace
   * @return an idempotently releasable position
   * @throws RuleViolation for unknown scope or exhausted process headroom
   */
  public Lease tryEnter(UUID workspace) {
    Semaphore position = positions.get(workspace);
    if (position == null) throw new RuleViolation(ProblemCode.ADMISSION_REJECTED);
    if (!position.tryAcquire()) throw new RuleViolation(ProblemCode.RESOURCE_BUSY);
    peak.accumulateAndGet(active.incrementAndGet(), Math::max);
    AtomicBoolean closed = new AtomicBoolean();
    return () -> {
      if (closed.compareAndSet(false, true)) {
        active.decrementAndGet();
        position.release();
      }
    };
  }

  /**
   * Observes active work.
   *
   * @return current process work in flight
   */
  public int activeJobs() {
    return active.get();
  }

  /**
   * Observes peak work.
   *
   * @return maximum observed process work in flight
   */
  public int peakJobs() {
    return peak.get();
  }

  /** A position has exactly one release effect, even when cleanup is repeated. */
  @FunctionalInterface
  public interface Lease extends AutoCloseable {
    /** Releases this position without a checked exception. */
    @Override
    void close();
  }
}
