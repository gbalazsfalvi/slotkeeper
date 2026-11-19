package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;

/**
 * Separately hashed orchestration for one preregistered, empty prerequisite failure. It uses the
 * unchanged measured implementations and never replaces a performance result or original file.
 */
public final class PrerequisiteRecovery {
  private static final String SOURCE =
      "895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d";
  private static final long SEED = 2026111903L;
  private static final ComparisonArm ARM = ComparisonArm.ED25519_BUDGET_OFF;
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private PrerequisiteRecovery() {}

  /**
   * Runs once into a fresh destination after validating the recorded eligibility and source.
   *
   * @param args root, original artifact directory and fresh recovery artifact directory
   * @throws Exception when eligibility, local ownership or a required artifact cannot be verified
   */
  public static void main(String[] args) throws Exception {
    if (args.length != 3) throw new IllegalArgumentException("Expected three owned local paths.");
    Path root = Path.of(args[0]).toRealPath();
    Path originalPath = root.resolve(args[1]).toRealPath();
    Path destination = root.resolve(args[2]).toAbsolutePath().normalize();
    if (!originalPath.startsWith(root.resolve("artifacts"))
        || !destination.startsWith(root.resolve("artifacts"))
        || Files.exists(destination))
      throw new IllegalArgumentException("Require an existing artifact and fresh owned destination.");
    LocalDocker.requireLocal(root);
    var source = SourceSnapshot.capture(root);
    var plan = ComparisonPlan.read(root);
    var original = JSON.readValue(Files.readAllBytes(originalPath.resolve("report.json")), ComparisonReport.class);
    if (!SOURCE.equals(source.digest()) || !SOURCE.equals(original.sourceSha256())
        || original.sourceChanged() || !plan.digest().equals(original.workloadSha256()))
      throw new IllegalArgumentException("Measured execution inputs or frozen workload differ.");
    var missing = original.runs().stream().filter(run -> run.seed() == SEED && run.arm() == ARM).toList();
    if (missing.size() != 1 || missing.getFirst().execution() != Outcome.ERROR
        || missing.getFirst().failure() != ArmRun.Failure.PREREQUISITE
        || !missing.getFirst().physical().isEmpty() || missing.getFirst().logical() != null)
      throw new IllegalArgumentException("Only the preregistered empty bootstrap failure is eligible.");
    if (original.runs().size() != 15 || original.runs().stream()
        .filter(run -> !(run.seed() == SEED && run.arm() == ARM)).anyMatch(run -> !run.complete()))
      throw new IllegalArgumentException("All fourteen other original arms must be complete.");

    Files.createDirectories(destination.resolve("runs"));
    source.write(destination.resolve("source-manifest.json"));
    Files.copy(originalPath.resolve("workload-plan.json"), destination.resolve("workload-plan.json"));
    String began = Instant.now().toString();
    var identity = new TreeMap<String, Object>();
    identity.put("schema", "slotkeeper.prerequisite-recovery.v1");
    identity.put("sourceSha256", source.digest());
    identity.put("workloadSha256", plan.digest());
    identity.put("originalReportSha256", SourceSnapshot.hash(Files.readAllBytes(originalPath.resolve("report.json"))));
    identity.put("originalArtifact", root.relativize(originalPath).toString().replace('\\', '/'));
    identity.put("originalGitRevision", original.gitRevision());
    identity.put("orchestrationGitRevision", SourceSnapshot.revision(root));
    identity.put("orchestrationSourceSha256", SourceSnapshot.hash(Files.readAllBytes(root.resolve("docs/reproduction/PrerequisiteRecovery.java"))));
    try (var bytes = PrerequisiteRecovery.class.getResourceAsStream("PrerequisiteRecovery.class")) {
      if (bytes == null) throw new IOException("The loaded orchestration class is unavailable.");
      identity.put("orchestrationClassSha256", SourceSnapshot.hash(bytes.readAllBytes()));
    }
    var artifacts = new TreeMap<String, String>();
    try (var files = Files.newDirectoryStream(root.resolve("measurement/build/install/measurement/lib"), "*.jar")) {
      for (Path file : files) artifacts.put(file.getFileName().toString(), SourceSnapshot.hash(Files.readAllBytes(file)));
    }
    identity.put("measuredArtifactSha256", artifacts);
    identity.put("seed", SEED);
    identity.put("arm", ARM.name());
    identity.put("startedAt", began);
    identity.put("selection", "One empty ERROR/PREREQUISITE before any workload. No performance outcome can be retried.");
    identity.put("assemblyScope", "Fourteen unchanged completed original arms plus one time-separated supplemental attempt. The original error remains in the initial collection; this is not one uninterrupted run.");
    ComparisonExporter.writeJson(identity, destination.resolve("recovery-plan.json"));

    var physical = new TreeMap<String, LoadDriver.PhysicalResult>();
    LogicalStudies.LogicalResult logical = null;
    Outcome execution = Outcome.ERROR;
    ArmRun.Failure failure = ArmRun.Failure.PREREQUISITE;
    String phase = "BOOTSTRAP";
    try (var fixture = new MeasurementFixture(root, root.resolve(".local/prerequisite-recovery/" + UUID.randomUUID()), ARM)) {
      failure = ArmRun.Failure.EXECUTION;
      phase = "WARMUP";
      fixture.warm();
      for (String workload : List.of("benign", "quiet-control", "quiet-stressed")) {
        phase = workload;
        var observed = LoadDriver.run(fixture, workload, SEED);
        physical.put(workload, observed);
        System.out.println("Recovery " + workload + ": " + observed.summaries().get("legitimate").successes() + "/" + observed.summaries().get("legitimate").eligible());
      }
      phase = "LOGICAL";
      logical = LogicalStudies.run(fixture, SEED);
      execution = Outcome.PASS;
      failure = ArmRun.Failure.NONE;
    } catch (Exception incomplete) {
      if (incomplete instanceof UnresolvedServerWork) {
        execution = Outcome.INCOMPLETE;
        failure = ArmRun.Failure.SERVER_DRAIN;
      }
      if (incomplete instanceof InterruptedException) Thread.currentThread().interrupt();
      identity.put("exceptionType", incomplete.getClass().getName());
    }
    var recovered = new ArmRun(SEED, ARM, execution, failure, physical, logical);
    ComparisonExporter.writeJson(recovered, destination.resolve("recovered-arm.json"));
    identity.put("finishedAt", Instant.now().toString());
    identity.put("finalPhase", phase);
    identity.put("execution", execution.name());
    identity.put("failure", failure.name());
    identity.put("sourceChanged", !SOURCE.equals(SourceSnapshot.capture(root).digest()));
    ComparisonExporter.writeJson(identity, destination.resolve("recovery-provenance.json"));

    var combined = new ArrayList<ArmRun>();
    for (var run : original.runs()) {
      var selected = run.seed() == SEED && run.arm() == ARM && execution == Outcome.PASS ? recovered : run;
      combined.add(selected);
      String name = run.seed() + "-" + run.arm() + ".json";
      if (selected == recovered) ComparisonExporter.writeJson(selected, destination.resolve("runs/" + name));
      else Files.copy(originalPath.resolve("runs/" + name), destination.resolve("runs/" + name));
    }
    var report = ComparisonReport.create(SOURCE, plan.digest(), original.gitRevision(), original.seeds(), combined,
        Boolean.TRUE.equals(identity.get("sourceChanged")), original.startedAt(), identity.get("finishedAt").toString());
    new ComparisonExporter().write(report, destination);
    ComparisonExporter.inventory(destination);
    System.out.println("Supplemental execution=" + execution + "; assembled gates=" + report.outcome() + "; original error preserved.");
    if (execution != Outcome.PASS) System.exit(1);
  }
}
