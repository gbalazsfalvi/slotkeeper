package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;

/** One local command retains fresh success, failure and unavailable-prerequisite evidence. */
final class SecurityRun {
  private SecurityRun() {}

  static int execute(Path root) throws Exception {
    String runId = UUID.randomUUID().toString();
    String stamp =
        DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmssSSS'Z'")
            .withZone(ZoneOffset.UTC)
            .format(Instant.now());
    Path output = root.resolve("artifacts/pqc-security/" + stamp + "-" + runId.substring(0, 8));
    Path privateOutput = root.resolve(".local/pqc-runs/" + runId);
    Files.createDirectories(output);
    Files.createDirectories(privateOutput);
    var before = SourceSnapshot.capture(root);
    before.write(output.resolve("source-manifest.json"));
    String revision = SourceSnapshot.revision(root),
        wrapperHash =
            SourceSnapshot.hash(
                Files.readAllBytes(root.resolve("gradle/wrapper/gradle-wrapper.jar")));
    var command =
        List.of(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp",
            root.resolve("gradle/wrapper/gradle-wrapper.jar").toString(),
            "org.gradle.wrapper.GradleWrapperMain",
            "--console=plain",
            "--no-daemon",
            "--no-parallel",
            "--max-workers=1",
            "--no-build-cache",
            "--rerun-tasks",
            "--dependency-verification=strict",
            "verify");
    var builder =
        new ProcessBuilder(command)
            .directory(root.toFile())
            .redirectErrorStream(true)
            .redirectOutput(privateOutput.resolve("verification-private.log").toFile());
    builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
    builder.environment().put("SLOTKEEPER_PQC_SECURITY_OUTPUT", privateOutput.toString());
    builder.environment().put("SLOTKEEPER_PQC_RUN_ID", runId);
    builder.environment().put("SLOTKEEPER_PQC_SOURCE_SHA256", before.digest());
    Instant started = Instant.now();
    int exit = -1;
    System.out.println(
        "Running fresh local verification; private logs stay under .local/pqc-runs/.");
    try {
      if (!wrapperHash.equals("423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9"))
        throw new IOException("The pinned Gradle wrapper identity differs.");
      LocalDocker.requireLocal(root);
      Process verification = builder.start();
      Thread shutdown = new Thread(() -> stopOwned(verification), "owned-verification-shutdown");
      Runtime.getRuntime().addShutdownHook(shutdown);
      try {
        exit = verification.waitFor();
      } finally {
        stopOwned(verification);
        try {
          Runtime.getRuntime().removeShutdownHook(shutdown);
        } catch (IllegalStateException stopping) {
          /* Shutdown already owns the hook. */
        }
      }
    } catch (Exception prerequisite) {
      if (prerequisite instanceof InterruptedException) Thread.currentThread().interrupt();
    }
    Instant finished = Instant.now();
    SecurityReport report;
    boolean sourceChanged = false;
    try {
      report =
          SecurityCollector.collect(root, privateOutput, started, runId, before.digest(), exit);
      sourceChanged = !SourceSnapshot.capture(root).digest().equals(before.digest());
      if (sourceChanged) report = withExecutionOutcome(report, Outcome.INCOMPLETE);
    } catch (Exception incomplete) {
      report =
          new SecurityReport(
              before.digest(),
              List.of(
                  new CaseObservation(
                      SecurityCase.VERIFICATION_RUN,
                      Outcome.ERROR,
                      Map.of(Observation.COMMANDS, exit == -1 ? 0L : 1L))));
    }
    new SecurityExporter().write(report, output);
    var provenance = new TreeMap<String, Object>();
    provenance.put("schema", "slotkeeper.security-run.v1");
    provenance.put("runId", runId);
    provenance.put("gitRevision", revision);
    provenance.put("sourceSha256", before.digest());
    provenance.put("sourceChanged", sourceChanged);
    provenance.put("startedAt", started.toString());
    provenance.put("finishedAt", finished.toString());
    provenance.put("verificationExitCode", exit);
    provenance.put("javaRuntime", System.getProperty("java.runtime.version"));
    provenance.put(
        "scope",
        "Fresh local JUnit/PostgreSQL/mTLS/process assertions; low-level admitted contention is distinct from front-door HTTP load.");
    Files.writeString(
        output.resolve("provenance.json"),
        JsonMapper.builder().build().writerWithDefaultPrettyPrinter().writeValueAsString(provenance)
            + "\n",
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW);
    var inventory = new ArrayList<String>();
    for (String name :
        List.of(
            "report.json",
            "report.md",
            "report.html",
            "source-manifest.json",
            "provenance.json",
            "sha256sums.txt"))
      inventory.add(SourceSnapshot.hash(Files.readAllBytes(output.resolve(name))) + "  " + name);
    Files.write(
        output.resolve("bundle-sha256sums.txt"),
        inventory,
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW);
    System.out.println(
        "Security evidence: " + root.relativize(output) + "; result=" + report.outcome());
    return report.outcome() == Outcome.PASS ? 0 : 1;
  }

  static SecurityReport withExecutionOutcome(SecurityReport original, Outcome state) {
    var cases = new ArrayList<CaseObservation>();
    for (var observation : original.cases())
      cases.add(
          observation.scenario() == SecurityCase.VERIFICATION_RUN
              ? new CaseObservation(
                  SecurityCase.VERIFICATION_RUN, state, observation.observations())
              : observation);
    return new SecurityReport(original.sourceSha256(), cases);
  }

  private static void stopOwned(Process process) {
    if (!process.isAlive()) return;
    process
        .descendants()
        .forEach(
            child -> {
              if (child.isAlive()) child.destroyForcibly();
            });
    process.destroyForcibly();
  }
}
