package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Fixture-only application-work barrier. A closed epoch rejects late deliveries, including an
 * issuer request whose receiver already timed out. The normal product has no such gate.
 */
final class ServerWorkFence {
  static final String HEADER = "X-Slotkeeper-Fixture-Epoch";
  private static final ThreadLocal<String> REQUEST_EPOCH = new ThreadLocal<>();
  private String epoch;
  private int active;
  private boolean frozen;

  ServerWorkFence(String epoch) {
    this.epoch = checked(epoch);
  }

  synchronized Optional<Lease> enter(String offered) {
    if (frozen || !epoch.equals(offered)) return Optional.empty();
    active++;
    String previous = REQUEST_EPOCH.get();
    REQUEST_EPOCH.set(epoch);
    return Optional.of(new Lease(previous));
  }

  synchronized boolean freeze(Duration bound) throws InterruptedException {
    frozen = true;
    long deadline = System.nanoTime() + bound.toNanos();
    while (active != 0) {
      long remaining = deadline - System.nanoTime();
      if (remaining <= 0) return false;
      java.util.concurrent.TimeUnit.NANOSECONDS.timedWait(this, remaining);
    }
    return true;
  }

  synchronized void resume(String next) {
    if (!frozen || active != 0) throw new IllegalStateException("Service work has not drained.");
    String validated = checked(next);
    if (validated.equals(epoch)) throw new IllegalArgumentException("A fresh epoch is required.");
    epoch = validated;
    frozen = false;
  }

  synchronized int active() {
    return active;
  }

  synchronized boolean frozen() {
    return frozen;
  }

  synchronized String epoch() {
    return epoch;
  }

  static String requestEpoch() {
    String value = REQUEST_EPOCH.get();
    if (value == null) throw new IllegalStateException("No measured request owns this issuance.");
    return value;
  }

  private static String checked(String value) {
    if (value == null || !UUID.fromString(value).toString().equals(value))
      throw new IllegalArgumentException("A canonical fixture epoch is required.");
    return value;
  }

  /** A synchronous service request retains its lease through controller and response processing. */
  final class Lease implements AutoCloseable {
    private final String previous;
    private boolean closed;

    private Lease(String previous) {
      this.previous = previous;
    }

    @Override
    public void close() {
      synchronized (ServerWorkFence.this) {
        if (closed) return;
        closed = true;
        if (previous == null) REQUEST_EPOCH.remove();
        else REQUEST_EPOCH.set(previous);
        active--;
        ServerWorkFence.this.notifyAll();
      }
    }
  }
}
