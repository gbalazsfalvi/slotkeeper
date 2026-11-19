package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;

/** One local command runs fresh verification and retains inspectable success/failure evidence. */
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
    String revision = SourceSnapshot.revision(root);
    String wrapperHash =
        SourceSnapshot.hash(Files.readAllBytes(root.resolve("gradle/wrapper/gradle-wrapper.jar")));
    if (!wrapperHash.equals("423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9"))
      throw new IOException("The pinned Gradle wrapper identity differs.");
    var command =
        List.of(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp",
            root.resolve("gradle/wrapper/gradle-wrapper.jar").toString(),
            "org.gradle.wrapper.GradleWrapperMain",
            "--console=plain",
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
    System.out.println(
        "Running fresh local verification; private logs stay under .local/pqc-runs/.");
    Process verification = builder.start();
    int exit = verification.waitFor();
    Instant finished = Instant.now();
    SecurityReport report;
    try {
      report =
          SecurityCollector.collect(root, privateOutput, started, runId, before.digest(), exit);
      if (!SourceSnapshot.capture(root).digest().equals(before.digest()))
        report =
            new SecurityReport(
                before.digest(),
                List.of(
                    new CaseObservation(
                        SecurityCase.VERIFICATION_RUN,
                        Outcome.INCOMPLETE,
                        Map.of(Observation.COMMANDS, 1L))));
    } catch (Exception incomplete) {
      report =
          new SecurityReport(
              before.digest(),
              List.of(
                  new CaseObservation(
                      SecurityCase.VERIFICATION_RUN,
                      Outcome.ERROR,
                      Map.of(Observation.COMMANDS, 1L))));
    }
    new SecurityExporter().write(report, output);
    var provenance = new TreeMap<String, Object>();
    provenance.put("schema", "slotkeeper.security-run.v1");
    provenance.put("runId", runId);
    provenance.put("gitRevision", revision);
    provenance.put("sourceSha256", before.digest());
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
}
