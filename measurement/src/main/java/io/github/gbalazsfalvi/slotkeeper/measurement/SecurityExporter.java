package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;

/**
 * Deterministic portable exports use a typed numeric allowlist and hash the exact written bytes.
 */
public final class SecurityExporter {
  /** Creates the fixed-schema exporter. */
  public SecurityExporter() {}

  /**
   * Writes three inspectable formats and their actual SHA-256 inventory.
   *
   * @param report sanitized evidence
   * @param directory fresh report directory
   * @throws IOException if an output cannot be written
   */
  public void write(SecurityReport report, Path directory) throws IOException {
    Files.createDirectories(directory);
    var cases =
        report.cases().stream()
            .map(
                c ->
                    new TreeMap<>(
                        Map.of(
                            "id",
                            c.scenario().name(),
                            "title",
                            c.scenario().title(),
                            "outcome",
                            c.outcome().name(),
                            "observations",
                            new TreeMap<>(c.observations()))))
            .toList();
    var json = JsonMapper.builder().build();
    Files.writeString(
        directory.resolve("report.json"),
        json.writerWithDefaultPrettyPrinter()
                .writeValueAsString(
                    new TreeMap<>(
                        Map.of(
                            "schema",
                            "slotkeeper.security-evidence.v1",
                            "sourceSha256",
                            report.sourceSha256(),
                            "outcome",
                            report.outcome().name(),
                            "cases",
                            cases)))
            + "\n",
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW);
    StringBuilder md =
        new StringBuilder(
            "# Slotkeeper signed-admission evidence\n\nResult: **"
                + report.outcome()
                + "**\n\nSource SHA-256: `"
                + report.sourceSha256()
                + "`\n\n| Case | Result | Numeric observations |\n| --- | --- | --- |\n");
    StringBuilder rows = new StringBuilder();
    for (var c : report.cases()) {
      String observations = new TreeMap<>(c.observations()).toString();
      md.append("| ")
          .append(c.scenario().title())
          .append(" | ")
          .append(c.outcome())
          .append(" | ")
          .append(observations)
          .append(" |\n");
      rows.append("<tr><td>")
          .append(c.scenario().title())
          .append("</td><td class=\"")
          .append(c.outcome().name().toLowerCase(Locale.ROOT))
          .append("\">")
          .append(c.outcome())
          .append("</td><td><code>")
          .append(observations)
          .append("</code></td></tr>");
    }
    md.append(
        "\nOnly observed numeric fields are exported. Failed, unavailable and missing cases remain visible. Timing is physical unless a scenario explicitly declares logical decision time. This reference is not a certification.\n");
    Files.writeString(
        directory.resolve("report.md"), md, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
    String html =
        "<!doctype html><html lang=\"en\"><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>Slotkeeper · Signed admission evidence</title><style>body{margin:0;background:#f4f3ef;color:#182f36;font:16px/1.65 system-ui,sans-serif}main{max-width:1200px;margin:auto;padding:64px 24px}h1{font-size:clamp(2rem,5vw,3.5rem);line-height:1.1;letter-spacing:-.045em}small{letter-spacing:.12em;text-transform:uppercase;color:#596e72}table{width:100%;border-collapse:collapse;background:#fff}td,th{padding:18px;text-align:left;border-bottom:1px solid #d7dfde;vertical-align:top}code{font-size:.8rem;overflow-wrap:anywhere}.pass{color:#236342}.fail,.error{color:#9d303b}.incomplete{color:#7c612b}.table{overflow:auto}footer{margin-top:36px;color:#596e72}</style><main><small>Slotkeeper / Engineering evidence</small><h1>Signed authority.<br>One committed effect.</h1><p>Observed result: <strong>"
            + report.outcome()
            + "</strong></p><p><code>Source SHA-256: "
            + report.sourceSha256()
            + "</code></p><div class=\"table\"><table><thead><tr><th>Scenario</th><th>Result</th><th>Observed fields</th></tr></thead><tbody>"
            + rows
            + "</tbody></table></div><footer>Typed synthetic observations only. Missing evidence remains incomplete. Timing is physical unless explicitly declared logical. This is a bounded reference implementation, not a certification.</footer></main></html>\n";
    Files.writeString(
        directory.resolve("report.html"),
        html,
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW);
    var inventory = new ArrayList<String>();
    for (String name : List.of("report.json", "report.md", "report.html")) {
      try {
        inventory.add(
            HexFormat.of()
                    .formatHex(
                        MessageDigest.getInstance("SHA-256")
                            .digest(Files.readAllBytes(directory.resolve(name))))
                + "  "
                + name);
      } catch (NoSuchAlgorithmException impossible) {
        throw new IllegalStateException("Required JDK digest unavailable.", impossible);
      }
    }
    Files.write(
        directory.resolve("sha256sums.txt"),
        inventory,
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW);
  }
}
