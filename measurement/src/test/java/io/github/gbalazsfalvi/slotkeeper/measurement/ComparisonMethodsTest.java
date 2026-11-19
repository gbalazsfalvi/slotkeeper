package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.net.*;
import java.security.*;
import java.util.*;
import org.junit.jupiter.api.Test;

/**
 * Frozen comparison statistics and the encrypted transport meter have independently checked
 * semantics.
 */
class ComparisonMethodsTest {
  @Test
  void conflictsAreExcludedButDenialOnAFreeIntentRemainsAFalsePositive() {
    var summary =
        WorkloadSummary.of(
            List.of(
                new RequestSample(201, "NONE", 10_000_000L, true, 1),
                new RequestSample(409, "SLOT_UNAVAILABLE", 20_000_000L, true, 1),
                new RequestSample(429, "ADMISSION_LIMITED", 30_000_000L, true, 1)));
    assertEquals(2, summary.eligible());
    assertEquals(1, summary.successes());
    assertEquals(1, summary.falsePositives());
    assertEquals(.5, summary.falsePositiveRate());
    assertEquals(30, summary.p95Millis());
    assertNull(WorkloadSummary.of(List.of()).falsePositiveRate());
  }

  @Test
  void nearestRankPercentilesIncludeLateAndFailedEligibleTerminals() {
    var samples = new ArrayList<RequestSample>();
    for (int i = 1; i <= 100; i++)
      samples.add(new RequestSample(i == 100 ? 503 : 201, "NONE", i * 1_000_000L, i != 100, 1));
    var summary = WorkloadSummary.of(samples);
    assertEquals(50, summary.p50Millis());
    assertEquals(95, summary.p95Millis());
    assertEquals(99, summary.p99Millis());
    assertEquals(1, summary.falsePositives());
  }

  @Test
  void ed25519ComparisonIsRealJdkCryptoAndNeverAcceptsModifiedBytes() throws Exception {
    var primitive = new Ed25519Signatures();
    var keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    byte[] bytes = {1, 2, 3};
    var signature = primitive.sign(bytes, keys.getPrivate());
    assertEquals(64, signature.length);
    assertTrue(primitive.verify(bytes, signature, keys.getPublic()));
    bytes[0] ^= 1;
    assertFalse(primitive.verify(bytes, signature, keys.getPublic()));
  }

  @Test
  void opaqueBridgeCountsTransferredBytesWithoutLookingInsideTheStream() throws Exception {
    try (var upstream = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        var meter = new EncryptedByteMeter(upstream.getLocalPort());
        var executor = java.util.concurrent.Executors.newSingleThreadExecutor()) {
      var echo =
          executor.submit(
              () -> {
                try (var socket = upstream.accept()) {
                  var bytes = socket.getInputStream().readNBytes(8);
                  socket.getOutputStream().write(bytes);
                  socket.getOutputStream().flush();
                  return bytes.length;
                }
              });
      try (var socket = new Socket(InetAddress.getLoopbackAddress(), meter.port())) {
        socket.setSoTimeout(3000);
        socket.getOutputStream().write(new byte[] {22, 3, 3, 0, 3, 1, 2, 3});
        socket.getOutputStream().flush();
        assertEquals(8, socket.getInputStream().readNBytes(8).length);
      }
      assertEquals(8, echo.get(3, java.util.concurrent.TimeUnit.SECONDS));
      var totals = meter.snapshot();
      assertEquals(8, totals.upstreamBytes());
      assertEquals(8, totals.downstreamBytes());
    }
  }

  @Test
  void stageRecorderCountsExceptionalWorkAndExposesNoRequestPayload() {
    var recorder = new StageRecorder();
    assertThrows(
        IllegalStateException.class,
        () ->
            recorder.measure(
                io.github.gbalazsfalvi.slotkeeper.permit.AdmissionTelemetry.Stage.SIGN,
                () -> {
                  throw new IllegalStateException("private input");
                }));
    var values = recorder.snapshot();
    assertEquals(1, values.get("SIGN").calls());
    assertEquals(1, values.get("SIGN").failures());
    assertFalse(values.toString().contains("private input"));
  }
}
