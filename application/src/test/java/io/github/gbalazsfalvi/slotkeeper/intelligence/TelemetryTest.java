package io.github.gbalazsfalvi.slotkeeper.intelligence;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TelemetryTest {
  @Test
  void boundedTailAndEmptySamples() {
    var samples = new Telemetry.Samples(4);
    assertTrue(Double.isNaN(samples.quantile(.95)));
    samples.record(99);
    for (int i = 1; i <= 4; i++) samples.record(i);
    assertEquals(2, samples.quantile(.50));
    assertEquals(4, samples.quantile(.95));
  }
}
