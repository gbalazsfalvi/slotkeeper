package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.util.*;

/** Versioned public evidence contains typed observations and allowlisted platform facts only. */
record ComparisonReport(
    String schema,
    String sourceSha256,
    String workloadSha256,
    String gitRevision,
    String startedAt,
    String finishedAt,
    boolean sourceChanged,
    Outcome outcome,
    Environment environment,
    List<Long> seeds,
    List<ArmRun> runs,
    List<BenchmarkGates.GateObservation> gates) {
  static ComparisonReport create(
      String source,
      String workload,
      String revision,
      List<Long> seeds,
      List<ArmRun> runs,
      boolean sourceChanged,
      String started,
      String finished) {
    if (!source.matches("[0-9a-f]{64}")
        || !workload.matches("[0-9a-f]{64}")
        || !revision.matches("[0-9a-f]{40}"))
      throw new IllegalArgumentException("Invalid evidence identity.");
    java.time.Instant.parse(started);
    java.time.Instant.parse(finished);
    var gates = BenchmarkGates.evaluate(runs, seeds);
    return new ComparisonReport(
        "slotkeeper.pqc-comparison.v1",
        source,
        workload,
        revision,
        started,
        finished,
        sourceChanged,
        BenchmarkGates.overall(runs, gates, sourceChanged),
        Environment.observe(),
        List.copyOf(seeds),
        List.copyOf(runs),
        gates);
  }

  record Environment(
      String os,
      String architecture,
      String javaRuntime,
      String javaVendor,
      String ed25519Provider,
      int hostLogicalProcessors,
      int childJvmHeapMiB,
      int childJvmProcessorHint,
      int databaseCpuQuota,
      int databaseMemoryMiB,
      String scope) {
    static Environment observe() {
      String provider = "UNRECORDED";
      try {
        provider = java.security.Signature.getInstance("Ed25519").getProvider().getName();
      } catch (java.security.GeneralSecurityException unavailable) {
        /* Missing observations remain explicit. */
      }
      return new Environment(
          safe(System.getProperty("os.name")),
          safe(System.getProperty("os.arch")),
          safe(System.getProperty("java.runtime.version")),
          safe(System.getProperty("java.vendor")),
          safe(provider),
          Runtime.getRuntime().availableProcessors(),
          256,
          2,
          2,
          512,
          "Native JVMs share a contended host; processor hints are not CPU quotas. PostgreSQL has an actual Docker quota. Three local repetitions do not establish production capacity.");
    }

    private static String safe(String value) {
      return value != null && value.matches("[A-Za-z0-9 ._+()-]{1,100}") ? value : "UNRECORDED";
    }
  }
}
