package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** A client finishing is not an acknowledgement that its detached server work finished. */
@Timeout(8)
@SuppressWarnings("try") // These resources exist only to retain and release a server-work lease.
class ServerWorkFenceTest {
  @Test
  void freezingWaitsForWorkWhichOutlivedItsClient() throws Exception {
    String epoch = UUID.randomUUID().toString();
    var fence = new ServerWorkFence(epoch);
    var entered = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      var service =
          pool.submit(
              () -> {
                try (var work = fence.enter(epoch).orElseThrow()) {
                  entered.countDown();
                  release.await();
                }
                return true;
              });
      assertTrue(entered.await(2, TimeUnit.SECONDS));
      var drained = pool.submit(() -> fence.freeze(Duration.ofSeconds(4)));
      try {
        assertThrows(TimeoutException.class, () -> drained.get(100, TimeUnit.MILLISECONDS));
        assertEquals(1, fence.active());
      } finally {
        release.countDown();
      }
      assertTrue(service.get(2, TimeUnit.SECONDS));
      assertTrue(drained.get(2, TimeUnit.SECONDS));
      assertEquals(0, fence.active());
      assertTrue(fence.frozen());
    }
  }

  @Test
  void aLateOldEpochCannotEnterAfterTheDatasetResumes() throws Exception {
    String old = UUID.randomUUID().toString(), next = UUID.randomUUID().toString();
    var fence = new ServerWorkFence(old);
    assertTrue(fence.freeze(Duration.ofMillis(100)));
    assertTrue(fence.enter(old).isEmpty());
    fence.resume(next);
    assertTrue(fence.enter(old).isEmpty());
    try (var current = fence.enter(next).orElseThrow()) {
      assertEquals(next, ServerWorkFence.requestEpoch());
      assertEquals(1, fence.active());
    }
    assertEquals(0, fence.active());
  }

  @Test
  void anIncompleteDrainStaysClosedAndCannotBeRelabeledAsResumed() throws Exception {
    String epoch = UUID.randomUUID().toString();
    var fence = new ServerWorkFence(epoch);
    try (var active = fence.enter(epoch).orElseThrow()) {
      assertFalse(fence.freeze(Duration.ofMillis(25)));
      assertTrue(fence.frozen());
      assertThrows(IllegalStateException.class, () -> fence.resume(UUID.randomUUID().toString()));
      assertTrue(fence.enter(epoch).isEmpty());
    }
    fence.resume(UUID.randomUUID().toString());
  }
}
