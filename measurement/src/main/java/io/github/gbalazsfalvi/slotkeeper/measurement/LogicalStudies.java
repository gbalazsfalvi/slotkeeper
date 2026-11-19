package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.time.*;
import java.util.*;

/** Decision-clock experiments are separate from physical availability, latency and throughput. */
final class LogicalStudies {
  private LogicalStudies() {}

  static LogicalResult run(MeasurementFixture fixture, long seed) throws Exception {
    var expiry = expiry(fixture, seed);
    var cancellation = cancellation(fixture, seed);
    var competing = competing(fixture, seed);
    var population = population(fixture, seed);
    return new LogicalResult("LOGICAL_DECISION_TIME", expiry, cancellation, competing, population);
  }

  private static ExpiryResult expiry(MeasurementFixture fixture, long seed) throws Exception {
    fixture.prepare(1);
    Instant anchor = fixture.database().time();
    var samples = new ArrayList<RequestSample>();
    for (int round = 0; round < 10; round++) {
      fixture.advanceDecisionTo(anchor.plusSeconds(round * 60L));
      for (int ordinal = 0; ordinal < 2; ordinal++)
        samples.add(
            fixture
                .actors()
                .getFirst()
                .hold(
                    fixture.intent(0, ordinal, "expiry-" + seed + "-" + round + "-" + ordinal),
                    System.nanoTime(),
                    5000,
                    new Random(seed + round * 2L + ordinal)));
    }
    fixture.advanceDecisionTo(anchor.plusSeconds(600));
    fixture.quiesce();
    return new ExpiryResult(
        600,
        WorkloadSummary.of(samples),
        fixture.database().occupiedMinutes(anchor, anchor.plusSeconds(600)),
        fixture.arm().signed() ? fixture.database().charges(0) : null,
        fixture.database().invariantViolations(fixture.arm()));
  }

  private static CancellationResult cancellation(MeasurementFixture fixture, long seed)
      throws Exception {
    fixture.prepare(1);
    var samples = new ArrayList<RequestSample>();
    int released = 0, errors = 0;
    for (int round = 0; round < 6; round++) {
      var intent = fixture.intent(0, 0, "cancellation-" + seed + "-" + round);
      var sample =
          fixture
              .actors()
              .getFirst()
              .hold(intent, System.nanoTime(), 5000, new Random(seed + round));
      samples.add(sample);
      if (sample.successful()) {
        if (fixture.actors().getFirst().cancel(intent) == 200) released++;
        else errors++;
      }
    }
    fixture.quiesce();
    return new CancellationResult(
        WorkloadSummary.of(samples),
        released,
        errors,
        fixture.arm().signed() ? fixture.database().charges(0) : null,
        fixture.database().invariantViolations(fixture.arm()));
  }

  private static CompetingResult competing(MeasurementFixture fixture, long seed) throws Exception {
    fixture.prepare(2);
    var target = fixture.intent(0, 0, "competing-target");
    var blocker =
        new WorkloadIntent(
            1, target.workspace(), target.room(), target.start(), "competing-blocker-" + seed);
    var block = fixture.actors().get(1).hold(blocker, System.nanoTime(), 5000, new Random(seed));
    if (!block.successful())
      throw new IllegalStateException("The declared competing-slot prerequisite failed.");
    var occupied = new ArrayList<RequestSample>();
    for (int attempt = 0; attempt < 3; attempt++) {
      var intent =
          new WorkloadIntent(
              0,
              target.workspace(),
              target.room(),
              target.start(),
              "competing-occupied-" + seed + "-" + attempt);
      occupied.add(
          fixture
              .actors()
              .getFirst()
              .hold(intent, System.nanoTime(), 5000, new Random(seed + attempt)));
    }
    var free =
        fixture
            .actors()
            .getFirst()
            .hold(
                fixture.intent(0, 1, "competing-free-" + seed),
                System.nanoTime(),
                5000,
                new Random(seed + 4));
    fixture.quiesce();
    return new CompetingResult(
        occupied,
        WorkloadSummary.of(List.of(free)),
        fixture.arm().signed() ? fixture.database().charges(0) : null,
        fixture.database().invariantViolations(fixture.arm()));
  }

  private static PopulationResult population(MeasurementFixture fixture, long seed)
      throws Exception {
    fixture.prepare(100);
    var samples = new ArrayList<RequestSample>();
    long peak = 0;
    for (int actor = 0; actor < 100; actor++)
      for (int ordinal = 0; ordinal < 2; ordinal++) {
        samples.add(
            fixture
                .actors()
                .get(actor)
                .hold(
                    fixture.intent(
                        actor, ordinal, "population-" + seed + "-" + actor + "-" + ordinal),
                    System.nanoTime(),
                    5000,
                    new Random(seed + actor * 2L + ordinal)));
        peak = Math.max(peak, fixture.database().activeHolds());
      }
    fixture.quiesce();
    peak = Math.max(peak, fixture.database().activeHolds());
    return new PopulationResult(
        100,
        WorkloadSummary.of(samples),
        peak,
        fixture.database().activeHolds(),
        fixture.database().invariantViolations(fixture.arm()));
  }

  record LogicalResult(
      String timeMode,
      ExpiryResult expiry,
      CancellationResult cancellation,
      CompetingResult competingSlots,
      PopulationResult manyValidActors) {}

  record ExpiryResult(
      int decisionHorizonSeconds,
      WorkloadSummary attempts,
      double observedUnconfirmedSlotMinutes,
      Long chargedIntents,
      long invariantViolations) {}

  record CancellationResult(
      WorkloadSummary attempts,
      int cancelled,
      int cancellationErrors,
      Long chargedIntents,
      long invariantViolations) {}

  record CompetingResult(
      List<RequestSample> knownOccupiedSlotAttempts,
      WorkloadSummary eligibleFreeSlot,
      Long legitimateChargedIntents,
      long invariantViolations) {}

  record PopulationResult(
      int actors,
      WorkloadSummary attempts,
      long peakObservedActiveHolds,
      long activeAtEnd,
      long invariantViolations) {}
}
