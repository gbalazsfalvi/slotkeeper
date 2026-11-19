package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Each viewport uses a fresh signed product fixture, without resetting any persistent local data.
 */
final class BrowserRun {
  private BrowserRun() {}

  static int execute(Path root) throws Exception {
    String id = UUID.randomUUID().toString();
    Path privateRoot = root.resolve(".local/pqc-browser/" + id),
        output = root.resolve("artifacts/pqc-browser/" + id);
    Files.createDirectories(privateRoot);
    Files.createDirectories(output);
    var source = SourceSnapshot.capture(root);
    source.write(output.resolve("source-manifest.json"));
    var results = new ArrayList<Map<String, Object>>();
    for (String viewport : List.of("desktop", "mobile")) {
      int exit = -1;
      String started = Instant.now().toString();
      try (var fixture =
          new MeasurementFixture(
              root, privateRoot.resolve(viewport), ComparisonArm.ML_DSA_65_BUDGET_ON)) {
        var command = new ArrayList<String>();
        if (System.getProperty("os.name").startsWith("Windows"))
          command.addAll(List.of("cmd.exe", "/d", "/c", "npx.cmd"));
        else command.add("npx");
        command.addAll(List.of("--no-install", "playwright", "test", "--project=" + viewport));
        var builder =
            new ProcessBuilder(command)
                .directory(root.resolve("web").toFile())
                .redirectErrorStream(true)
                .redirectOutput(privateRoot.resolve(viewport + "-private.log").toFile());
        builder
            .environment()
            .put("SLOTKEEPER_BASE_URL", "http://127.0.0.1:" + fixture.browserPort());
        builder.environment().put("SLOTKEEPER_BROWSER_EPOCH", fixture.epoch());
        builder
            .environment()
            .put(
                "SLOTKEEPER_BROWSER_OUTPUT",
                privateRoot.resolve(viewport + "-captures").toString());
        builder
            .environment()
            .put("SLOTKEEPER_BROWSER_REPORT", privateRoot.resolve(viewport + "-report").toString());
        Process browser = builder.start();
        try {
          if (!browser.waitFor(5, TimeUnit.MINUTES))
            throw new IllegalStateException("Owned browser verification exceeded its bound.");
          exit = browser.exitValue();
        } finally {
          if (browser.isAlive()) {
            browser.descendants().forEach(ProcessHandle::destroyForcibly);
            browser.destroyForcibly();
          }
        }
      } catch (Exception failed) {
        if (failed instanceof InterruptedException) Thread.currentThread().interrupt();
      }
      results.add(
          Map.of(
              "viewport",
              viewport,
              "exitCode",
              exit,
              "outcome",
              exit == 0 ? Outcome.PASS : Outcome.ERROR,
              "startedAt",
              started,
              "finishedAt",
              Instant.now().toString()));
      if (Thread.currentThread().isInterrupted()) break;
    }
    boolean sourceChanged = !SourceSnapshot.capture(root).digest().equals(source.digest());
    boolean success =
        results.size() == 2
            && results.stream().allMatch(result -> result.get("outcome") == Outcome.PASS)
            && !sourceChanged;
    ComparisonExporter.writeJson(
        Map.of(
            "schema",
            "slotkeeper.pqc-browser.v1",
            "sourceSha256",
            source.digest(),
            "sourceChanged",
            sourceChanged,
            "outcome",
            success ? Outcome.PASS : Outcome.INCOMPLETE,
            "projects",
            results),
        output.resolve("report.json"));
    ComparisonExporter.inventory(output);
    System.out.println(
        "Browser evidence: "
            + root.relativize(output)
            + "; result="
            + (success ? Outcome.PASS : Outcome.INCOMPLETE));
    return success ? 0 : 1;
  }
}
