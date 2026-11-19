package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;

/** Setup SQL must reuse a bounded connection set instead of churning thousands of local sockets. */
@Tag("docker")
class FixtureConnectionReuseTest {
  @Test
  void temporaryClockObservationsDoNotRetainConnectionPools() throws Exception {
    LocalDocker.requireLocal(Path.of(System.getProperty("slotkeeper.checkout")));
    try (var database = new FixtureDatabase(ComparisonArm.ML_DSA_65_BUDGET_ON)) {
      Instant previous = Instant.MIN;
      for (int observation = 0; observation < 40; observation++) {
        Instant next = database.time();
        assertFalse(next.isBefore(previous));
        previous = next;
      }
      String count =
          "SELECT count(*) FROM pg_stat_activity WHERE datname=current_database() AND application_name='slotkeeper-clock'";
      long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
      while (database.owner().queryForObject(count, Integer.class) != 0
          && System.nanoTime() < deadline) Thread.sleep(10);
      int remaining = database.owner().queryForObject(count, Integer.class);
      System.out.printf(
          "Temporary fixture clocks: observations=40, remainingBackends=%d%n", remaining);
      assertEquals(0, remaining, "Each one-off fixture clock must release its independent pool.");
    }
  }

  @Test
  void repeatedOwnerQueriesUseAtMostTwoActualPostgresBackends() throws Exception {
    LocalDocker.requireLocal(Path.of(System.getProperty("slotkeeper.checkout")));
    try (var database = new FixtureDatabase(ComparisonArm.ML_DSA_65_BUDGET_ON)) {
      Set<Integer> backends = new HashSet<>();
      for (int query = 0; query < 40; query++)
        backends.add(database.owner().queryForObject("SELECT pg_backend_pid()", Integer.class));
      assertTrue(
          backends.size() <= 2,
          "Owned setup queries must reuse at most two PostgreSQL backends; observed "
              + backends.size());
    }
  }
}
