package io.github.gbalazsfalvi.slotkeeper.measurement;

import io.github.gbalazsfalvi.slotkeeper.permit.AdmissionTelemetry;
import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.function.Supplier;

/**
 * Calling-thread measurements exclude asynchronous transport/server threads; unsupported values
 * stay null.
 */
final class StageRecorder implements AdmissionTelemetry {
  private final Map<Stage, Counter> counters = new EnumMap<>(Stage.class);
  private final java.lang.management.ThreadMXBean cpu = ManagementFactory.getThreadMXBean();
  private final com.sun.management.ThreadMXBean allocation =
      cpu instanceof com.sun.management.ThreadMXBean extended ? extended : null;
  private final AtomicLong permits = new AtomicLong(),
      permitBytes = new AtomicLong(),
      maximumPermitBytes = new AtomicLong();

  StageRecorder() {
    for (Stage stage : Stage.values()) counters.put(stage, new Counter());
  }

  @Override
  public <T> T measure(Stage stage, Supplier<T> work) {
    long began = System.nanoTime();
    Long beforeCpu = cpu(), beforeAllocation = allocation();
    boolean failed = true;
    try {
      T result = work.get();
      failed = false;
      return result;
    } finally {
      Counter counter = counters.get(stage);
      counter.calls.increment();
      if (failed) counter.failures.increment();
      counter.elapsed.add(System.nanoTime() - began);
      add(counter.cpu, counter.cpuMissing, beforeCpu, cpu());
      add(counter.allocation, counter.allocationMissing, beforeAllocation, allocation());
    }
  }

  @Override
  public void encodedPermitBytes(int bytes) {
    if (bytes < 1 || bytes > 8192)
      throw new IllegalArgumentException("An encoded permit must remain bounded.");
    permits.incrementAndGet();
    permitBytes.addAndGet(bytes);
    maximumPermitBytes.accumulateAndGet(bytes, Math::max);
  }

  Map<String, StageValue> snapshot() {
    var result = new TreeMap<String, StageValue>();
    for (var entry : counters.entrySet()) {
      var c = entry.getValue();
      result.put(
          entry.getKey().name(),
          new StageValue(
              c.calls.sum(),
              c.failures.sum(),
              c.elapsed.sum(),
              c.cpuMissing.get() ? null : c.cpu.sum(),
              c.allocationMissing.get() ? null : c.allocation.sum()));
    }
    return Collections.unmodifiableMap(result);
  }

  PermitSizes sizes() {
    return new PermitSizes(permits.get(), permitBytes.get(), maximumPermitBytes.get());
  }

  private Long cpu() {
    return cpu.isCurrentThreadCpuTimeSupported() && cpu.isThreadCpuTimeEnabled()
        ? nonnegative(cpu.getCurrentThreadCpuTime())
        : null;
  }

  private Long allocation() {
    return allocation != null
            && allocation.isThreadAllocatedMemorySupported()
            && allocation.isThreadAllocatedMemoryEnabled()
        ? nonnegative(allocation.getThreadAllocatedBytes(Thread.currentThread().threadId()))
        : null;
  }

  private static Long nonnegative(long value) {
    return value < 0 ? null : value;
  }

  private static void add(LongAdder target, AtomicBoolean missing, Long before, Long after) {
    if (before == null || after == null || after < before) missing.set(true);
    else target.add(after - before);
  }

  record StageValue(
      long calls,
      long failures,
      long elapsedNanos,
      Long callingThreadCpuNanos,
      Long callingThreadAllocatedBytes) {}

  record PermitSizes(long envelopes, long encodedBytes, long maximumEncodedBytes) {}

  private static final class Counter {
    final LongAdder calls = new LongAdder(),
        failures = new LongAdder(),
        elapsed = new LongAdder(),
        cpu = new LongAdder(),
        allocation = new LongAdder();
    final AtomicBoolean cpuMissing = new AtomicBoolean(), allocationMissing = new AtomicBoolean();
  }
}
