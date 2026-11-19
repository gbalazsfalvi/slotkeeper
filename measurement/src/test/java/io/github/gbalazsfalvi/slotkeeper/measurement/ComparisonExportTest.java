package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Even an empty run is inspectable, explicitly incomplete and protected by exact byte inventories.
 */
class ComparisonExportTest {
  @TempDir Path output;

  @Test
  void exportsMissingMeasurementsAsIncompleteAndNeverInventsNumericZeros() throws Exception {
    var report =
        ComparisonReport.create(
            "a".repeat(64),
            "b".repeat(64),
            "c".repeat(40),
            List.of(2026111901L, 2026111902L, 2026111903L),
            List.of(),
            false,
            "2026-11-19T10:00:00Z",
            "2026-11-19T10:01:00Z");
    new ComparisonExporter().write(report, output);
    String json = Files.readString(output.resolve("report.json"));
    assertTrue(json.contains("INCOMPLETE"));
    assertTrue(json.contains("null"));
    assertFalse(json.contains("SLOTKEEPER_SESSION="));
    assertTrue(Files.readString(output.resolve("report.html")).contains("Logical decision time"));
    ComparisonExporter.inventory(output);
    for (String line : Files.readAllLines(output.resolve("sha256sums.txt"))) {
      String[] parts = line.split("  ", 2);
      assertEquals(parts[0], SourceSnapshot.hash(Files.readAllBytes(output.resolve(parts[1]))));
    }
  }
}
