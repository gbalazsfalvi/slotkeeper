package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Evidence ingestion must preserve failed, stale and missing observations without reading payloads.
 */
class EvidenceIngestionTest {
  @TempDir Path root;

  @Test
  void missingStaleAndSkippedCasesNeverBecomePassingEvidence() throws Exception {
    Instant started = Instant.now().minusSeconds(1);
    var file =
        result(
            "<testcase classname='example.SampleTest' name='required()' time='0.01'><skipped/></testcase><system-out>never export this</system-out>");
    var selector =
        new JUnitObservations.Selector(
            "application", "integrationTest", "SampleTest", "required", 1);
    assertEquals(
        Outcome.INCOMPLETE,
        new JUnitObservations(root, started)
            .observe(SecurityCase.STRICT_PROFILE, selector)
            .outcome());
    Files.setLastModifiedTime(file, FileTime.from(started.minusSeconds(2)));
    assertEquals(
        0,
        new JUnitObservations(root, started)
            .observe(SecurityCase.STRICT_PROFILE, selector)
            .observations()
            .get(Observation.TESTS));
  }

  @Test
  void failureRemainsVisibleEvenWhenAnotherRequiredTestIsAbsent() throws Exception {
    result(
        "<testcase classname='example.SampleTest' name='required()' time='0.01'><failure message='private input'>private input</failure></testcase>");
    var report =
        new JUnitObservations(root, Instant.EPOCH)
            .observe(
                SecurityCase.STRICT_PROFILE,
                new JUnitObservations.Selector(
                    "application", "integrationTest", "SampleTest", "required", 1),
                new JUnitObservations.Selector(
                    "application", "integrationTest", "MissingTest", "required", 1));
    assertEquals(Outcome.FAIL, report.outcome());
    assertEquals(1L, report.observations().get(Observation.TESTS));
    assertFalse(report.toString().contains("private input"));
  }

  @Test
  void xmlExternalEntitiesAreRejected() throws Exception {
    var file = result("");
    Files.writeString(
        file,
        "<!DOCTYPE testsuite [<!ENTITY xxe SYSTEM 'file:///missing-private-file'>]><testsuite>&xxe;</testsuite>");
    assertThrows(Exception.class, () -> new JUnitObservations(root, Instant.EPOCH));
  }

  @Test
  void completedContentionStillFailsWhenItsSameRunCountersViolateAtomicity() throws Exception {
    Path process = root.resolve("contention.json");
    Files.writeString(
        process,
        """
      {"schema":"slotkeeper.process-observation.v1","runId":"this-run","sourceSha256":"SOURCE","observations":{"admitted":100,"workers":2,"earlyRejections":0,"sqlPeakWaiters":2,"overlappingWorkers":2,"chargedIntents":100,"reservations":2,"receipts":1,"redemptions":1,"events":1,"invariantViolations":0,"replayed":0,"slotConflicts":98,"databaseTimeouts":0}}
      """
            .replace("SOURCE", "a".repeat(64)));
    var observed =
        new CaseObservation(
            SecurityCase.ADMITTED_CONTENTION,
            Outcome.PASS,
            java.util.Map.of(Observation.TESTS, 1L));
    assertEquals(
        Outcome.FAIL,
        SecurityCollector.process(observed, process, "this-run", "a".repeat(64)).outcome());
    assertEquals(
        Outcome.INCOMPLETE,
        SecurityCollector.process(observed, process, "another-run", "a".repeat(64)).outcome());
  }

  private Path result(String cases) throws Exception {
    Path file = root.resolve("application/build/test-results/integrationTest/TEST-SampleTest.xml");
    Files.createDirectories(file.getParent());
    Files.writeString(file, "<testsuite>" + cases + "</testsuite>");
    return file;
  }
}
