package io.github.gbalazsfalvi.slotkeeper.analytics;

import java.util.*;

/** Shared causal feature extraction and interpretable reference models, version 1. */
public final class Behaviour {
  private Behaviour() {}

  /**
   * Group transitions by reservation, never by arrival order.
   *
   * @param events deduplicated stream for one member and workspace
   * @param end inclusive decision time in seconds
   * @param seconds trailing window width
   * @return the cohort of holds created in the window
   */
  public static Features window(Collection<Event> events, long end, int seconds) {
    var holds = new HashMap<String, Event>();
    Set<String> expired = new HashSet<>(), confirmed = new HashSet<>(), cancelled = new HashSet<>();
    int rejected = 0;
    for (var e : events) {
      if (e.time() > end || e.time() <= end - seconds) continue;
      switch (e.kind()) {
        case "HOLD_CREATED" -> holds.put(e.reservation(), e);
        case "EXPIRED" -> expired.add(e.reservation());
        case "CONFIRMED" -> confirmed.add(e.reservation());
        case "CANCELLED" -> cancelled.add(e.reservation());
        case "SLOT_UNAVAILABLE", "QUOTA_EXCEEDED", "ADMISSION_LIMITED", "RATE_LIMITED" ->
            rejected += e.count();
        default -> throw new IllegalArgumentException("Unknown observation");
      }
    }
    expired.retainAll(holds.keySet());
    confirmed.retainAll(holds.keySet());
    cancelled.retainAll(holds.keySet());
    var times = holds.values().stream().mapToLong(Event::time).sorted().toArray();
    double sum = 0, squares = 0;
    for (int i = 1; i < times.length; i++) {
      double d = times[i] - times[i - 1];
      sum += d;
      squares += d * d;
    }
    int gaps = Math.max(1, times.length - 1);
    double mean = sum / gaps;
    int slots = (int) holds.values().stream().map(Event::slot).distinct().count();
    int rooms = (int) holds.values().stream().map(Event::room).distinct().count();
    return new Features(
        holds.size(),
        expired.size(),
        confirmed.size(),
        cancelled.size(),
        holds.size() - slots,
        rooms,
        rejected,
        mean,
        Math.sqrt(Math.max(0, squares / gaps - mean * mean)));
  }

  /**
   * Explain which conditions fired.
   *
   * @param f observed hour
   * @return additive rule contributions, in points
   */
  public static Map<String, Integer> contributions(Features f) {
    return Map.of(
        "frequentHolds",
        f.holds() >= 5 ? 25 : 0,
        "expirations",
        f.expired() >= 3 ? 45 : 0,
        "repeatedSlots",
        f.repeats() >= 2 ? 20 : 0,
        "cancellations",
        f.cancelled() >= 3 ? 25 : 0,
        "contention",
        f.rejected() >= 4 ? 10 : 0);
  }

  /**
   * Compute the crisp baseline.
   *
   * @param f observed hour
   * @return capped total, never an enforcement decision
   */
  public static int rules(Features f) {
    return Math.min(100, contributions(f).values().stream().mapToInt(Integer::intValue).sum());
  }

  /**
   * Preserve individual rule activations.
   *
   * @param score weighted Sugeno result
   * @param weights rule firing strengths
   */
  public record Inference(double score, Map<String, Double> weights) {}

  private static double ramp(double x, double low, double high) {
    return Math.clamp((x - low) / (high - low), 0, 1);
  }

  /**
   * Combine partially activated rules.
   *
   * @param f observed hour
   * @return zero-order Sugeno assessment with a complementary low-risk rule
   */
  public static Inference fuzzy(Features f) {
    double frequent = ramp(f.holds(), 2, 7);
    double recurring = ramp(f.repeats(), 0, 4);
    double abandon =
        Math.min(
            ramp(f.expired(), 1, 4),
            ramp((double) f.expired() / Math.max(1, f.expired() + f.confirmed()), .25, .85));
    double churn = Math.min(frequent, ramp(f.cancelled(), 1, 5));
    double loop = Math.min(recurring, Math.max(abandon, churn));
    double pressure = Math.min(frequent, ramp(f.rejected(), 2, 8));
    double baseline = 1 - Math.max(Math.max(abandon, churn), loop);
    double score =
        (8 * baseline + 84 * abandon + 74 * churn + 99 * loop + 40 * pressure)
            / (baseline + abandon + churn + loop + pressure);
    return new Inference(
        score,
        Map.of(
            "baseline",
            baseline,
            "abandonment",
            abandon,
            "churn",
            churn,
            "loop",
            loop,
            "pressure",
            pressure));
  }
}
