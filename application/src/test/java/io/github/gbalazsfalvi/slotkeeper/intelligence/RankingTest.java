package io.github.gbalazsfalvi.slotkeeper.intelligence;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class RankingTest {
  @Test
  void empiricalCdfIncludesTiesAndHasBoundaries() {
    double[] sorted = {1, 1, 3};
    assertEquals(2.0 / 3, Ranking.cdf(sorted, 1));
    assertEquals(0, Ranking.cdf(sorted, 0));
    assertEquals(1, Ranking.cdf(sorted, 4));
  }

  @Test
  void modelsUseTheSameTieBreakAndExcludePendingMembersFromEveryList() {
    var a = new Ranking.Input("a", Instant.EPOCH, 10, 20, 30.0);
    var b = new Ranking.Input("b", Instant.EPOCH, 10, 20, 30.0);
    var pending = new Ranking.Input("c", Instant.EPOCH, 100, 100, null);
    var ranked = Ranking.compare(List.of(b, pending, a), 1);
    assertEquals(1, ranked.pending());
    assertEquals(2, ranked.eligible());
    assertEquals("a", ranked.rows().getFirst().member());
    assertEquals(List.of(1, 1, 1, 1), ranked.rows().getFirst().ranks());
    assertEquals(1, ranked.common());
    assertEquals(1, ranked.rows().size());
    assertEquals(ranked, Ranking.compare(List.of(a, b, pending), 1));
  }
}
