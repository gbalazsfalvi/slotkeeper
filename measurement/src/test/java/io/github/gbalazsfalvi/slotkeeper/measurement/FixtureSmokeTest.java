package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import org.junit.jupiter.api.*;

/**
 * The isolated factorial wiring must produce actual authenticated HTTP holds for both primitives.
 */
@Tag("docker")
class FixtureSmokeTest {
  @Test
  void bothAlgorithmsUseSeparateProcessesRealMutualTlsAndAtomicBooking() throws Exception {
    Path root = Path.of(System.getProperty("slotkeeper.checkout"));
    for (var arm :
        java.util.List.of(ComparisonArm.ED25519_BUDGET_ON, ComparisonArm.ML_DSA_65_BUDGET_ON)) {
      try (var fixture =
          new MeasurementFixture(
              root, root.resolve(".local/measurement-smoke/" + java.util.UUID.randomUUID()), arm)) {
        fixture.prepare();
        var actors = fixture.actors();
        var request = fixture.intent(0, 0, "smoke-signed-hold");
        var result = actors.get(0).hold(request, System.nanoTime(), 5000, new java.util.Random(1));
        assertEquals(201, result.status());
        assertTrue(result.beforeDeadline());
        assertEquals(0, fixture.database().invariantViolations(arm));
        var observations = fixture.observations();
        assertTrue(observations.encryptedBytes().upstreamBytes() > 0);
        assertTrue(observations.encryptedBytes().downstreamBytes() > 0);
        assertEquals(1, observations.stages().get("issuer").get("SIGN").calls());
        assertEquals(1, observations.stages().get("receiver1").get("BOOKING").calls());
      }
    }
  }
}
