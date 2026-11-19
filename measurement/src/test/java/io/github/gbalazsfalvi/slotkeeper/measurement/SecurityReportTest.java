package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Missing observations cannot become PASS and exported fields cannot carry runtime secrets. */
class SecurityReportTest {
  @TempDir Path output;

  @Test
  void completePassingCatalogIsRequiredAndFailureStatesArePreserved() {
    var one =
        new CaseObservation(
            SecurityCase.STRICT_PROFILE, Outcome.PASS, Map.of(Observation.TESTS, 1L));
    assertEquals(Outcome.INCOMPLETE, new SecurityReport("a".repeat(64), List.of(one)).outcome());
    assertThrows(
        IllegalArgumentException.class,
        () -> new CaseObservation(SecurityCase.STRICT_PROFILE, Outcome.PASS, Map.of()));
    assertThrows(
        IllegalArgumentException.class,
        () -> new SecurityReport("private-session-value", List.of(one)));
    for (Outcome outcome : List.of(Outcome.FAIL, Outcome.ERROR, Outcome.INCOMPLETE)) {
      var cases =
          Arrays.stream(SecurityCase.values())
              .map(
                  id ->
                      new CaseObservation(
                          id,
                          id == SecurityCase.STRICT_PROFILE ? outcome : Outcome.PASS,
                          Map.of(Observation.TESTS, 1L)))
              .toList();
      assertEquals(outcome, new SecurityReport("a".repeat(64), cases).outcome());
    }
    assertThrows(
        IllegalArgumentException.class,
        () -> new SecurityReport("a".repeat(64), List.of(one, one)));
  }

  @Test
  void exportsOnlyTypedSyntheticObservationsAndHashesTheActualFiles() throws Exception {
    var cases =
        Arrays.stream(SecurityCase.values())
            .map(id -> new CaseObservation(id, Outcome.PASS, Map.of(Observation.TESTS, 1L)))
            .toList();
    new SecurityExporter().write(new SecurityReport("a".repeat(64), cases), output);
    for (String name : List.of("report.json", "report.md", "report.html", "sha256sums.txt"))
      assertTrue(Files.size(output.resolve(name)) > 0);
    String json = Files.readString(output.resolve("report.json"));
    assertTrue(json.contains("PASS"));
    for (String forbidden :
        List.of("cookie", "csrf", "authorization", "password", "signedPermit", "privateKey"))
      assertFalse(json.toLowerCase(Locale.ROOT).contains(forbidden.toLowerCase(Locale.ROOT)));
    var hashes = Files.readAllLines(output.resolve("sha256sums.txt"));
    assertEquals(3, hashes.size());
    for (String line : hashes) {
      String[] parts = line.split("  ", 2);
      assertEquals(
          parts[0],
          java.util.HexFormat.of()
              .formatHex(
                  java.security.MessageDigest.getInstance("SHA-256")
                      .digest(Files.readAllBytes(output.resolve(parts[1])))));
    }
  }

  @Test
  void normalArtifactsContainNoMeasurementOrTrainingRuntime() throws Exception {
    for (String property : List.of("slotkeeper.product.jar", "slotkeeper.issuer.jar")) {
      try (var jar = new ZipFile(System.getProperty(property))) {
        assertFalse(
            jar.stream()
                .anyMatch(
                    entry ->
                        entry.getName().contains("/measurement/")
                            || entry.getName().contains("/training/")
                            || entry
                                .getName()
                                .matches(".*/(measurement|training-target)-[^/]+\\.jar")));
      }
    }
  }
}
