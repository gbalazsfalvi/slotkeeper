package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.util.*;

/**
 * Nearest-rank intent statistics; conflict exclusion does not hide denials on genuinely free slots.
 */
record WorkloadSummary(
    int offered,
    int eligible,
    int successes,
    int falsePositives,
    Double falsePositiveRate,
    Double p50Millis,
    Double p95Millis,
    Double p99Millis,
    Double successfulP95Millis,
    Map<String, Long> terminalCounts) {
  static WorkloadSummary of(List<RequestSample> samples) {
    var eligible = samples.stream().filter(s -> !s.conflict()).toList();
    var successful = eligible.stream().filter(RequestSample::successful).toList();
    var counts = new TreeMap<String, Long>();
    for (var sample : samples) counts.merge(sample.status() + "_" + sample.code(), 1L, Long::sum);
    int failures = eligible.size() - successful.size();
    return new WorkloadSummary(
        samples.size(),
        eligible.size(),
        successful.size(),
        failures,
        eligible.isEmpty() ? null : (double) failures / eligible.size(),
        percentile(eligible, .5),
        percentile(eligible, .95),
        percentile(eligible, .99),
        percentile(successful, .95),
        Map.copyOf(counts));
  }

  private static Double percentile(List<RequestSample> samples, double fraction) {
    if (samples.isEmpty()) return null;
    long[] values = samples.stream().mapToLong(RequestSample::elapsedNanos).sorted().toArray();
    return values[(int) Math.ceil(values.length * fraction) - 1] / 1_000_000.0;
  }
}
