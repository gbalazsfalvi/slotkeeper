package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Portable views retain every seed and failed gate; inventories bind exact exported bytes. */
final class ComparisonExporter {
  private static final JsonMapper JSON =
      JsonMapper.builder().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();

  void write(ComparisonReport report, Path directory) throws IOException {
    Files.createDirectories(directory);
    writeJson(report, directory.resolve("report.json"));
    var physical = new ArrayList<List<String>>();
    var logical = new ArrayList<List<String>>();
    var cpu = new ArrayList<List<String>>();
    var gates = new ArrayList<List<String>>();
    for (var run : report.runs()) {
      var benign = run.physical().get("benign");
      var summary = benign == null ? null : benign.summaries().get("legitimate");
      var control = run.physical().get("quiet-control");
      var stressed = run.physical().get("quiet-stressed");
      String successes =
          summary == null ? "unobserved" : summary.successes() + " / " + summary.eligible();
      String quiet =
          control == null || stressed == null
              ? "unobserved"
              : stressed.summaries().get("legitimate").successes()
                  + " / "
                  + control.summaries().get("legitimate").successes();
      String bytes =
          benign == null || benign.observations().encryptedBytes() == null
              ? "not applicable"
              : Long.toString(
                  benign.observations().encryptedBytes().upstreamBytes()
                      + benign.observations().encryptedBytes().downstreamBytes());
      physical.add(
          List.of(
              Long.toString(run.seed()),
              run.arm().name(),
              run.execution().name(),
              successes,
              summary == null ? "unobserved" : percent(summary.falsePositiveRate()),
              summary == null ? "unobserved" : number(summary.p95Millis()),
              summary == null ? "unobserved" : number(summary.p99Millis()),
              quiet,
              bytes));
      if (benign != null && benign.observations().stages() != null) {
        var issuer = benign.observations().stages().get("issuer").get("SIGN");
        var one = benign.observations().stages().get("receiver1").get("VERIFY");
        var two = benign.observations().stages().get("receiver2").get("VERIFY");
        var sizes = benign.observations().permitSizes().get("issuer");
        cpu.add(
            List.of(
                Long.toString(run.seed()),
                run.arm().name(),
                mean(issuer.callingThreadCpuNanos(), issuer.calls(), 1000),
                mean(issuer.callingThreadAllocatedBytes(), issuer.calls(), 1),
                mean(
                    sum(one.callingThreadCpuNanos(), two.callingThreadCpuNanos()),
                    one.calls() + two.calls(),
                    1000),
                mean(
                    sum(one.callingThreadAllocatedBytes(), two.callingThreadAllocatedBytes()),
                    one.calls() + two.calls(),
                    1),
                mean(sizes.encodedBytes(), sizes.envelopes(), 1)));
      }
      if (run.logical() != null) {
        var value = run.logical();
        logical.add(
            List.of(
                Long.toString(run.seed()),
                run.arm().name(),
                number(value.expiry().observedUnconfirmedSlotMinutes()),
                Integer.toString(value.cancellation().cancelled()),
                percent(value.competingSlots().eligibleFreeSlot().falsePositiveRate()),
                Long.toString(value.manyValidActors().peakObservedActiveHolds())));
      }
    }
    for (var gate : report.gates())
      gates.add(
          List.of(
              Long.toString(gate.seed()),
              gate.arm().name(),
              gate.gate().name(),
              gate.outcome().name(),
              number(gate.observed()),
              number(gate.threshold())));
    String physicalHeader =
        "| Seed | Arm | Execution | Success / eligible | FPR | p95 ms | p99 ms | Quiet / control | TLS stream bytes |";
    String logicalHeader =
        "| Seed | Arm | Unconfirmed slot-minutes | Cancelled | Free-intent FPR after conflicts | Valid-actor peak holds |";
    String gateHeader = "| Seed | Arm | Gate | Outcome | Observed | Threshold |";
    String markdown =
        "# Slotkeeper signed-admission comparison\n\nOutcome: **"
            + report.outcome()
            + "**\n\nSource SHA-256: `"
            + report.sourceSha256()
            + "`  \nFrozen workload SHA-256: `"
            + report.workloadSha256()
            + "`\n\n"
            + report.environment().scope()
            + "\n\n## Physical arrivals\n\nLatency includes bounded retries and lateness against offered arrival. Failed eligible intents keep their original five-second deadline. The legitimate slots are declared uncontended; genuine competing-slot attempts have a separate denominator.\n\n"
            + mdTable(physicalHeader, physical)
            + "\n## Logical decision time\n\nThe drained fixture clock advances across 600 decision seconds. These slot-minutes are not elapsed physical time or throughput. Three occupied-slot approvals may consume the legitimate actor's budget before one genuinely free request; that usability cost remains visible. Many valid actors can still accumulate inventory.\n\n"
            + mdTable(logicalHeader, logical)
            + "\n## Frozen gates\n\n"
            + mdTable(gateHeader, gates)
            + "\nGate units: effects <= 0; benign FPR < 0.01; quiet success/control >= 0.95; occupancy reduction >= 0.50; ML-DSA minus same-topology Ed25519 p95 <= 150 ms. Every seed must meet its gate. Missing values remain unobserved.\n\nCPU and allocation are aggregate calling-thread observations around ledger, signing, issuer call, verification and booking. Async threads are excluded. Whole-process CPU is separate in JSON; unsupported values are null. JWS length, browser entities and actual encrypted TLS stream bytes are separate fields. The bridge excludes TCP/IP headers and retransmissions. Maximum JWS length is cumulative since process start; per-workload count/byte totals are deltas.\n\nAll v1 controls stay active. Alternative algorithms/policies exist only in the isolated measurement artifact. Original evidence and tags are unchanged. This is not a security certification or end-to-end post-quantum TLS.\n";
    Files.writeString(
        directory.resolve("report.md"),
        markdown,
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW);
    String html;
    try (var input = getClass().getResourceAsStream("/measurement-report.html")) {
      if (input == null) throw new IOException("The portable report template is missing.");
      html = new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
    html =
        html.replace("{{outcomeClass}}", report.outcome().name().toLowerCase(Locale.ROOT))
            .replace("{{outcome}}", report.outcome().name())
            .replace(
                "{{complete}}",
                Long.toString(report.runs().stream().filter(ArmRun::complete).count()))
            .replace("{{source}}", report.sourceSha256())
            .replace("{{workload}}", report.workloadSha256())
            .replace("{{scope}}", escape(report.environment().scope()))
            .replace("{{physicalRows}}", htmlRows(physical))
            .replace("{{logicalRows}}", htmlRows(logical))
            .replace("{{cpuRows}}", htmlRows(cpu))
            .replace("{{gateRows}}", htmlRows(gates));
    Files.writeString(
        directory.resolve("report.html"),
        html,
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW);
  }

  static void writeJson(Object value, Path path) throws IOException {
    Files.writeString(
        path,
        JSON.writerWithDefaultPrettyPrinter().writeValueAsString(value) + "\n",
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW);
  }

  static void inventory(Path directory) throws IOException {
    var lines = new ArrayList<String>();
    try (var paths = Files.walk(directory)) {
      for (Path file : paths.filter(Files::isRegularFile).sorted().toList()) {
        if (file.getFileName().toString().equals("sha256sums.txt")) continue;
        if (Files.isSymbolicLink(file)) throw new IOException("Report inventory refuses links.");
        lines.add(
            SourceSnapshot.hash(Files.readAllBytes(file))
                + "  "
                + directory.relativize(file).toString().replace('\\', '/'));
      }
    }
    Files.write(
        directory.resolve("sha256sums.txt"),
        lines,
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW);
  }

  private static String mdTable(String header, List<List<String>> rows) {
    var result =
        new StringBuilder(
            header + "\n|" + " --- |".repeat(header.split("\\|", -1).length - 2) + "\n");
    for (var row : rows) result.append("| ").append(String.join(" | ", row)).append(" |\n");
    return result.toString();
  }

  private static String htmlRows(List<List<String>> rows) {
    var html = new StringBuilder();
    for (var row : rows) {
      html.append("<tr>");
      for (String value : row) {
        String tone =
            Set.of("PASS", "FAIL", "ERROR", "INCOMPLETE").contains(value)
                ? " class=\"" + value.toLowerCase(Locale.ROOT) + "\""
                : "";
        html.append("<td").append(tone).append(">").append(escape(value)).append("</td>");
      }
      html.append("</tr>");
    }
    return html.toString();
  }

  private static String escape(String value) {
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;");
  }

  private static String number(Double value) {
    return value == null ? "unobserved" : String.format(Locale.ROOT, "%.3f", value);
  }

  private static String percent(Double value) {
    return value == null ? "unobserved" : String.format(Locale.ROOT, "%.2f%%", value * 100);
  }

  private static String mean(Long total, long count, int divisor) {
    return total == null || count == 0
        ? "unobserved"
        : String.format(Locale.ROOT, "%.2f", (double) total / count / divisor);
  }

  private static Long sum(Long one, Long two) {
    return one == null || two == null ? null : one + two;
  }
}
