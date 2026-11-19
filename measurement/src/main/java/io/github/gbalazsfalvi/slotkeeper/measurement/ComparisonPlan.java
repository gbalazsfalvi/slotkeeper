package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the already committed workload bytes; command-line tuning cannot change this experiment.
 */
record ComparisonPlan(String digest, List<Long> seeds, String baselineDigest) {
  static final String FROZEN_DIGEST =
      "4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c";

  static ComparisonPlan read(Path root) throws IOException {
    byte[] bytes = Files.readAllBytes(root.resolve("docs/measurement/pqc-v0.2-plan.json"));
    String digest = SourceSnapshot.hash(bytes);
    if (!digest.equals(FROZEN_DIGEST))
      throw new IOException(
          "The frozen workload differs; create a separately versioned experiment.");
    var node = JsonMapper.builder().build().readTree(bytes);
    var seeds = new ArrayList<Long>();
    for (var seed : node.required("seeds")) seeds.add(seed.asLong());
    if (!node.required("schema").asString().equals("slotkeeper.pqc-comparison-plan.v1")
        || seeds.size() != 3) throw new IOException("Invalid frozen workload.");
    return new ComparisonPlan(
        digest, List.copyOf(seeds), node.required("baselineSha256").asString());
  }
}
