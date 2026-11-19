package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

/** Direct harness entry points obey the same local-daemon and honest-outcome rules as launchers. */
class LocalExecutionTest {
  @Test
  void onlyLocalDaemonEndpointsAreAccepted() {
    for (String endpoint :
        List.of(
            "unix:///var/run/docker.sock",
            "npipe:////./pipe/docker_engine",
            "tcp://127.0.0.1:2375",
            "tcp://[::1]:2375")) assertTrue(LocalDocker.accepts(endpoint));
    for (String endpoint :
        List.of(
            "ssh://remote",
            "tcp://someone@127.0.0.1:2375",
            "npipe:////foreign/pipe/docker_engine",
            "tcp://192.168.1.2:2375",
            "unix://foreign/path")) assertFalse(LocalDocker.accepts(endpoint));
  }

  @Test
  void changingSourceIdentityCannotEraseAnAlreadyObservedFailedSecurityCase() {
    var failed =
        new CaseObservation(
            SecurityCase.STRICT_PROFILE, Outcome.FAIL, Map.of(Observation.TESTS, 1L));
    var report =
        new SecurityReport(
            "a".repeat(64),
            List.of(
                failed,
                new CaseObservation(
                    SecurityCase.VERIFICATION_RUN,
                    Outcome.PASS,
                    Map.of(Observation.COMMANDS, 1L))));
    var changed = SecurityRun.withExecutionOutcome(report, Outcome.INCOMPLETE);
    assertEquals(Outcome.FAIL, changed.outcome());
    assertTrue(changed.cases().contains(failed));
  }
}
