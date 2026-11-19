package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.*;

/** Setup SQL must reuse a bounded connection set instead of churning thousands of local sockets. */
@Tag("docker")
class FixtureConnectionReuseTest {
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
