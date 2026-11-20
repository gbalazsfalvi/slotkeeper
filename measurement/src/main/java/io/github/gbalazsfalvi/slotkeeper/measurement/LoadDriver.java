package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.util.*;
import java.util.concurrent.*;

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
    var requests = new ArrayList<TimedHoldDriver.Offer>();
    for (int index = 0; index < offered.size(); index++) {
      var job = offered.get(index);
      requests.add(
          new TimedHoldDriver.Offer(
              fixture.actors().get(job.intent.subject()),
              job.intent,
              begins + TimeUnit.MILLISECONDS.toNanos(job.arrivalMillis),
              seed ^ index));
    }
    var execution = TimedHoldDriver.execute(requests);
    var cohorts = new TreeMap<String, List<RequestSample>>();
    for (int index = 0; index < offered.size(); index++)
      cohorts
          .computeIfAbsent(offered.get(index).cohort, ignored -> new ArrayList<>())
          .add(execution.samples().get(index));
    var after = fixture.observations();
    var summaries = new TreeMap<String, WorkloadSummary>();
    for (var cohort : cohorts.entrySet())
      summaries.put(cohort.getKey(), WorkloadSummary.of(cohort.getValue()));
    long invariantViolations = fixture.database().invariantViolations(fixture.arm());
    return new PhysicalResult(
        workload,
        "PHYSICAL_MONOTONIC",
        execution.maximumConcurrentIntents(),
        new DriverScheduling(
            "BOUNDED_READY_ATTEMPTS_V2",
            16,
            512,
            execution.maximumActiveWorkers(),
            execution.maximumPendingContinuations()),
        summaries,
        cohorts,
        after.minus(before),
        invariantViolations);
  }

  private record Offered(String cohort, WorkloadIntent intent, long arrivalMillis) {}

  /** Actual client execution model; live logical intents may wait without occupying a worker. */
  record DriverScheduling(
      String model,
      int workerLimit,
      int pendingLimit,
      int maximumActiveWorkers,
      int maximumPendingContinuations) {}

  record PhysicalResult(
      String workload,
      String timeMode,
      int maximumConcurrentIntents,
      DriverScheduling driverScheduling,
      Map<String, WorkloadSummary> summaries,
      Map<String, List<RequestSample>> samples,
      MeasurementFixture.ObservationSnapshot observations,
      long invariantViolations) {}
}
