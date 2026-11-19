package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Frozen experiment execution never publishes and preserves partial/error arms independently. */
final class BenchmarkRun {
  private BenchmarkRun() {}

  static int execute(Path root) throws Exception {
    var plan = ComparisonPlan.read(root);
    String id = UUID.randomUUID().toString();
    String stamp =
        DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(ZoneOffset.UTC)
            .format(Instant.now());
    Path output = root.resolve("artifacts/pqc-measurements/" + stamp + "-" + id.substring(0, 8)),
        privateRoot = root.resolve(".local/pqc-measurements/" + id);
    Files.createDirectories(output.resolve("runs"));
    Files.createDirectories(privateRoot);
    var source = SourceSnapshot.capture(root);
    source.write(output.resolve("source-manifest.json"));
    Files.copy(
        root.resolve("docs/measurement/pqc-v0.2-plan.json"), output.resolve("workload-plan.json"));
    String revision = SourceSnapshot.revision(root), started = Instant.now().toString();
    var runs = new ArrayList<ArmRun>();
    for (long seed : plan.seeds()) {
      var arms = new ArrayList<>(Arrays.asList(ComparisonArm.values()));
      Collections.shuffle(arms, new Random(seed));
      for (var arm : arms) {
        var physical = new TreeMap<String, LoadDriver.PhysicalResult>();
        LogicalStudies.LogicalResult logical = null;
        Outcome execution = Outcome.ERROR;
        ArmRun.Failure failure = ArmRun.Failure.PREREQUISITE;
        String phase = "BOOTSTRAP";
        System.out.println(
            "Measuring " + arm + " / seed " + seed + "; fixed arrivals and gates are unchanged.");
        try (var fixture =
            new MeasurementFixture(root, privateRoot.resolve(seed + "-" + arm), arm)) {
          failure = ArmRun.Failure.EXECUTION;
          phase = "WARMUP";
          fixture.warm();
          for (String workload : List.of("benign", "quiet-control", "quiet-stressed")) {
            phase = "PHYSICAL_" + workload.toUpperCase(Locale.ROOT).replace('-', '_');
            var observed = LoadDriver.run(fixture, workload, seed);
            physical.put(workload, observed);
            System.out.println(
                "Observed "
                    + workload
                    + ": "
                    + observed.summaries().get("legitimate").successes()
                    + "/"
                    + observed.summaries().get("legitimate").eligible()
                    + " eligible intents by deadline.");
          }
          phase = "LOGICAL";
          logical = LogicalStudies.run(fixture, seed);
          execution = Outcome.PASS;
          failure = ArmRun.Failure.NONE;
        } catch (Exception failed) {
          if (failed instanceof UnresolvedServerWork) {
            execution = Outcome.INCOMPLETE;
            failure = ArmRun.Failure.SERVER_DRAIN;
          }
          var diagnostic = new TreeMap<String, Object>();
          diagnostic.put("phase", phase);
          diagnostic.put("exceptionType", failed.getClass().getSimpleName());
          var causeTypes = new ArrayList<String>();
          for (Throwable cause = failed; cause != null; cause = cause.getCause())
            causeTypes.add(cause.getClass().getName());
          diagnostic.put("causeTypes", causeTypes);
          diagnostic.put(
              "measurementFrames",
              Arrays.stream(failed.getStackTrace())
                  .filter(
                      frame ->
                          frame
                              .getClassName()
                              .startsWith("io.github.gbalazsfalvi.slotkeeper.measurement."))
                  .map(
                      frame ->
                          frame.getClassName()
                              + "."
                              + frame.getMethodName()
                              + ":"
                              + frame.getLineNumber())
                  .toList());
          for (Throwable cause = failed; cause != null; cause = cause.getCause())
            if (cause instanceof java.sql.SQLException sql
                && sql.getSQLState() != null
                && sql.getSQLState().matches("[A-Z0-9]{5}"))
              diagnostic.put("sqlState", sql.getSQLState());
          Path diagnosticFile = privateRoot.resolve(seed + "-" + arm + "-diagnostic.json");
          ComparisonExporter.writeJson(diagnostic, diagnosticFile);
          if (failed instanceof InterruptedException) {
            Thread.currentThread().interrupt();
            failure = ArmRun.Failure.INTERRUPTED;
          }
          System.out.println(
              "Arm observation retained as "
                  + execution
                  + "; inspect its owned private fixture, not a fabricated zero.");
        }
        var run = new ArmRun(seed, arm, execution, failure, physical, logical);
        runs.add(run);
        ComparisonExporter.writeJson(run, output.resolve("runs/" + seed + "-" + arm + ".json"));
        if (Thread.currentThread().isInterrupted()) break;
      }
      if (Thread.currentThread().isInterrupted()) break;
    }
    boolean changed = !SourceSnapshot.capture(root).digest().equals(source.digest());
    var report =
        ComparisonReport.create(
            source.digest(),
            plan.digest(),
            revision,
            plan.seeds(),
            runs,
            changed,
            started,
            Instant.now().toString());
    new ComparisonExporter().write(report, output);
    ComparisonExporter.inventory(output);
    System.out.println(
        "Comparison evidence: " + root.relativize(output) + "; result=" + report.outcome());
    return report.outcome() == Outcome.PASS ? 0 : 1;
  }
}
