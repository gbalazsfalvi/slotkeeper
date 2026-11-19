package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fixed offered arrivals and bounded retries; queue lateness counts against the original deadline.
 */
final class LoadDriver {
  private LoadDriver() {}

  static PhysicalResult run(MeasurementFixture fixture, String workload, long seed)
      throws Exception {
    fixture.prepare(100);
    var offered = new ArrayList<Offered>();
    var random = new Random(seed);
    if (workload.equals("benign")) {
      var intents = new ArrayList<WorkloadIntent>();
      for (int actor = 0; actor < 100; actor++)
        for (int ordinal = 0; ordinal < 2; ordinal++)
          intents.add(
              fixture.intent(actor, ordinal, "benign-" + seed + "-" + actor + "-" + ordinal));
      Collections.shuffle(intents, random);
      for (int i = 0; i < intents.size(); i++)
        offered.add(new Offered("legitimate", intents.get(i), i * 75L));
    } else {
      var intents = new ArrayList<WorkloadIntent>();
      for (int actor = 50; actor < 100; actor++)
        for (int ordinal = 0; ordinal < 2; ordinal++)
          intents.add(
              fixture.intent(actor, ordinal, "quiet-" + seed + "-" + actor + "-" + ordinal));
      Collections.shuffle(intents, random);
      for (int i = 0; i < intents.size(); i++)
        offered.add(new Offered("legitimate", intents.get(i), i * 150L));
      if (workload.equals("quiet-stressed"))
        for (int i = 0; i < 300; i++)
          offered.add(
              new Offered(
                  "attack",
                  fixture.intent(i % 50, (i / 50) % 2, "pressure-" + seed + "-" + i),
                  i * 20L));
      else if (!workload.equals("quiet-control"))
        throw new IllegalArgumentException("Unknown frozen physical workload.");
    }
    offered.sort(Comparator.comparingLong(Offered::arrivalMillis));
    var before = fixture.observations();
    fixture.resume();
    long begins = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(100);
    var peak = new AtomicInteger();
    var active = new AtomicInteger();
    var futures = new ArrayList<Future<LabeledSample>>();
    var executor =
        new ThreadPoolExecutor(
            16,
            16,
            0,
            TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(512),
            new ThreadPoolExecutor.AbortPolicy());
    var cohorts = new TreeMap<String, List<RequestSample>>();
    try {
      for (int index = 0; index < offered.size(); index++) {
        var job = offered.get(index);
        long arrival = begins + TimeUnit.MILLISECONDS.toNanos(job.arrivalMillis);
        long requestSeed = seed ^ index;
        futures.add(
            executor.submit(
                () -> {
                  long delay = arrival - System.nanoTime();
                  if (delay > 0) TimeUnit.NANOSECONDS.sleep(delay);
                  int now = active.incrementAndGet();
                  peak.accumulateAndGet(now, Math::max);
                  try {
                    return new LabeledSample(
                        job.cohort,
                        fixture
                            .actors()
                            .get(job.intent.subject())
                            .hold(job.intent, arrival, 5000, new Random(requestSeed)));
                  } finally {
                    active.decrementAndGet();
                  }
                }));
      }
      for (var future : futures) {
        var sample = future.get(45, TimeUnit.SECONDS);
        cohorts.computeIfAbsent(sample.cohort, ignored -> new ArrayList<>()).add(sample.sample);
      }
    } finally {
      executor.shutdownNow();
      if (!executor.awaitTermination(8, TimeUnit.SECONDS))
        throw new IllegalStateException("Owned workload did not drain.");
    }
    var after = fixture.observations();
    var summaries = new TreeMap<String, WorkloadSummary>();
    for (var cohort : cohorts.entrySet())
      summaries.put(cohort.getKey(), WorkloadSummary.of(cohort.getValue()));
    long invariantViolations = fixture.database().invariantViolations(fixture.arm());
    return new PhysicalResult(
        workload,
        "PHYSICAL_MONOTONIC",
        peak.get(),
        summaries,
        cohorts,
        after.minus(before),
        invariantViolations);
  }

  private record Offered(String cohort, WorkloadIntent intent, long arrivalMillis) {}

  private record LabeledSample(String cohort, RequestSample sample) {}

  record PhysicalResult(
      String workload,
      String timeMode,
      int maximumConcurrentIntents,
      Map<String, WorkloadSummary> summaries,
      Map<String, List<RequestSample>> samples,
      MeasurementFixture.ObservationSnapshot observations,
      long invariantViolations) {}
}
