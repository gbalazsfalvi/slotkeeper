package io.github.gbalazsfalvi.slotkeeper.intelligence;

import java.io.IOException;
import java.time.Instant;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;

/** A single eligible population for the three reference lists and the frozen hybrid. */
final class Ranking {
  private Ranking() {}

  private record Calibration(String version, String forest, int[] weights, double[][] reference) {}

  private static final Calibration FIT = load();

  private static Calibration load() {
    try (var stream =
        Objects.requireNonNull(Ranking.class.getResourceAsStream("/daily-ecdf.json"))) {
      var fit = JsonMapper.builder().build().readValue(stream, Calibration.class);
      if (fit.reference.length != 3
          || fit.weights.length != 3
          || Arrays.stream(fit.weights).sum() != 20
          || Arrays.stream(fit.weights).anyMatch(w -> w < 0))
        throw new IllegalStateException("Invalid weights");
      for (var column : fit.reference) {
        if (column.length == 0) throw new IllegalStateException("Empty distribution");
        double last = Double.NEGATIVE_INFINITY;
        for (double x : column) {
          if (!Double.isFinite(x) || x < last)
            throw new IllegalStateException("Invalid calibration");
          last = x;
        }
      }
      return fit;
    } catch (IOException e) {
      throw new IllegalStateException("Unreadable calibration", e);
    }
  }

  record Input(String member, Instant observed, double rules, double fuzzy, Double forest) {}

  record Row(
      String member,
      Instant observed,
      List<Double> scores,
      List<Double> percentiles,
      List<Integer> ranks) {}

  record Result(
      String version,
      String forestVersion,
      List<Double> weights,
      int eligible,
      int pending,
      int common,
      List<Integer> unique,
      List<List<Integer>> overlaps,
      List<Row> rows) {}

  static double cdf(double[] sorted, double score) {
    int lo = 0, hi = sorted.length;
    while (lo < hi) {
      int mid = (lo + hi) >>> 1;
      if (sorted[mid] <= score) lo = mid + 1;
      else hi = mid;
    }
    return (double) lo / sorted.length;
  }

  private static Row score(Input x) {
    var p =
        List.of(
            cdf(FIT.reference[0], x.rules),
            cdf(FIT.reference[1], x.fuzzy),
            cdf(FIT.reference[2], x.forest));
    double hybrid =
        (p.get(0) * FIT.weights[0] + p.get(1) * FIT.weights[1] + p.get(2) * FIT.weights[2]) / 20;
    return new Row(x.member, x.observed, List.of(x.rules, x.fuzzy, x.forest, hybrid), p, List.of());
  }

  static Result compare(List<Input> population, int k) {
    var candidates =
        new ArrayList<>(
            population.stream().filter(x -> x.forest != null).map(Ranking::score).toList());
    var ranks = new HashMap<String, List<Integer>>();
    for (int model = 0; model < 4; model++) {
      int index = model;
      candidates.sort(
          Comparator.comparingDouble((Row r) -> r.scores.get(index))
              .reversed()
              .thenComparing(Row::member));
      int rank = 0;
      for (var row : candidates)
        ranks.computeIfAbsent(row.member, unused -> new ArrayList<>()).add(++rank);
    }
    // Preserve hybrid order, including members surfaced only by another model.
    int[] unique = new int[4];
    int[][] overlap = new int[4][4];
    int common = 0;
    var union = new ArrayList<Row>();
    for (var row : candidates) {
      var positions = ranks.get(row.member);
      long count = positions.stream().filter(r -> r <= k).count();
      if (count == 0) continue;
      if (count == 4) common++;
      for (int i = 0; i < 4; i++) {
        if (positions.get(i) > k) continue;
        if (count == 1) unique[i]++;
        for (int j = 0; j < 4; j++) if (positions.get(j) <= k) overlap[i][j]++;
      }
      union.add(
          new Row(row.member, row.observed, row.scores, row.percentiles, List.copyOf(positions)));
    }
    return new Result(
        FIT.version,
        FIT.forest,
        Arrays.stream(FIT.weights).mapToObj(w -> w / 20.0).toList(),
        candidates.size(),
        population.size() - candidates.size(),
        common,
        Arrays.stream(unique).boxed().toList(),
        Arrays.stream(overlap).map(a -> Arrays.stream(a).boxed().toList()).toList(),
        List.copyOf(union));
  }
}
