package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.nio.file.*;

/** Local-only harness composition; normal issuer and receiver artifacts do not contain this CLI. */
public final class MeasurementCli {
  private MeasurementCli() {}

  /**
   * Executes an explicit owned local evidence command, with no remote publication capability.
   *
   * @param args security, measure or browser followed by an optional checkout path
   */
  public static void main(String[] args) {
    try {
      if (args.length < 1 || args.length > 2)
        throw new IllegalArgumentException("Use security|measure|browser [checkout].");
      Path root = Path.of(args.length == 2 ? args[1] : ".").toRealPath();
      if (!Files.isRegularFile(root.resolve("AGENTS.md"))
          || !Files.isRegularFile(root.resolve("slotkeeper.ps1")))
        throw new IllegalArgumentException("An owned Slotkeeper checkout is required.");
      int result =
          switch (args[0]) {
            case "security" -> SecurityRun.execute(root);
            case "measure" -> BenchmarkRun.execute(root);
            case "browser" -> BrowserRun.execute(root);
            default -> throw new IllegalArgumentException("Unknown local evidence command.");
          };
      System.exit(result);
    } catch (Exception failed) {
      // Do not echo exception/request/environment contents into a public terminal or bundle.
      System.err.println(
          "Local evidence execution failed; retained private run artifacts remain under .local/.");
      System.exit(2);
    }
  }
}
