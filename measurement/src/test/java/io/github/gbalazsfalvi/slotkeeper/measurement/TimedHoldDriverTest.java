package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Actual HTTP checks for client scheduling; no product/database capacity claim is made. */
class TimedHoldDriverTest {
  private static final UUID QUIET = UUID.fromString("00000000-0000-0000-0000-000000000001");
  private static final UUID PRESSURE = UUID.fromString("00000000-0000-0000-0000-000000000002");
  private static final UUID ROOM = UUID.fromString("00000000-0000-0000-0000-000000000003");
  private HttpServer server;
  private ExecutorService handlers;
  private HttpClient http;
  private BrowserActor actor;
  private final AtomicInteger holdRequests = new AtomicInteger();
  private final CountDownLatch quietArrived = new CountDownLatch(1);
  private volatile long quietDelayMillis = 1800;
  private volatile int retryAfterSeconds = 1;

  @BeforeEach
  void openOwnedTarget() throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 32);
    handlers = Executors.newFixedThreadPool(20);
    server.setExecutor(handlers);
    server.createContext("/", this::respond);
    server.start();
    http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    actor = new BrowserActor(http, server.getAddress().getPort(), "synthetic=scheduling-test");
  }

  @AfterEach
  void closeOwnedTarget() throws Exception {
    server.stop(0);
    handlers.shutdownNow();
    assertTrue(handlers.awaitTermination(4, TimeUnit.SECONDS));
    http.close();
  }

  @Test
  void retryWaitingCannotStarveAnIndependentlyEligibleQuietRequest() throws Exception {
    RequestSample control =
        actor.hold(intent(QUIET, "control"), System.nanoTime(), 5000, new Random(17));
    assertTrue(control.successful(), "The actual quiet target must first pass independently.");
    long begins = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(100);
    var offers = new ArrayList<TimedHoldDriver.Offer>();
    for (int index = 0; index < 16; index++)
      offers.add(
          new TimedHoldDriver.Offer(
              actor,
              intent(PRESSURE, "pressure-" + index),
              begins + TimeUnit.MILLISECONDS.toNanos(index * 20L),
              index));
    offers.add(
        new TimedHoldDriver.Offer(
            actor, intent(QUIET, "queued-quiet"), begins + TimeUnit.MILLISECONDS.toNanos(300), 17));
    var result = TimedHoldDriver.execute(offers);
    assertTrue(
        result.samples().getLast().successful(),
        "Retry-After waits must not consume all sixteen workers needed by a ready quiet request.");
    assertTrue(result.maximumActiveWorkers() <= 16);
    assertTrue(result.maximumPendingContinuations() <= 512);
    assertTrue(
        result.maximumConcurrentIntents() > 16,
        "Report waiting logical intents separately from the bounded HTTP-worker count.");
  }

  @Test
  void liveLogicalPeakIncludesOffersWaitingForTheirFirstWorker() throws Exception {
    quietDelayMillis = 300;
    long offered = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(100);
    var offers = new ArrayList<TimedHoldDriver.Offer>();
    for (int index = 0; index < 17; index++)
      offers.add(
          new TimedHoldDriver.Offer(actor, intent(QUIET, "same-time-" + index), offered, index));
    var result = TimedHoldDriver.execute(offers);
    assertTrue(
        result.samples().stream()
            .allMatch(sample -> sample.successful() && sample.attempts() == 1));
    assertEquals(
        17,
        result.maximumConcurrentIntents(),
        "An offered intent is live while it awaits its first worker, even without retries.");
    assertTrue(result.maximumActiveWorkers() <= 16);
  }

  @Test
  void lateOfferKeepsItsOriginalDeadlineAndNeverStartsHttp() throws Exception {
    long offered = System.nanoTime() - TimeUnit.SECONDS.toNanos(6);
    var result =
        TimedHoldDriver.execute(
            List.of(new TimedHoldDriver.Offer(actor, intent(QUIET, "late"), offered, 5)));
    var sample = result.samples().getFirst();
    assertEquals(0, sample.attempts());
    assertFalse(sample.beforeDeadline());
    assertTrue(sample.elapsedNanos() >= TimeUnit.SECONDS.toNanos(6));
    assertEquals(0, holdRequests.get());
  }

  @Test
  void retryAfterBeyondRemainingDeadlineEndsAtTheSameResponse() throws Exception {
    retryAfterSeconds = 600;
    var result =
        TimedHoldDriver.execute(
            List.of(
                new TimedHoldDriver.Offer(
                    actor, intent(PRESSURE, "overlong-retry"), System.nanoTime(), 4)));
    var sample = result.samples().getFirst();
    assertEquals(503, sample.status());
    assertEquals("RESOURCE_BUSY", sample.code());
    assertEquals(1, sample.attempts());
    assertEquals(1, holdRequests.get());
    assertTrue(sample.beforeDeadline());
  }

  @ParameterizedTest
  @ValueSource(ints = {512, 513})
  void pendingAdmissionIsBoundedBeforeAnyRequestStarts(int count) throws Exception {
    var late =
        new TimedHoldDriver.Offer(
            actor,
            intent(QUIET, "bounded-late"),
            System.nanoTime() - TimeUnit.SECONDS.toNanos(6),
            1);
    var offers = Collections.nCopies(count, late);
    if (count == 513)
      assertThrows(IllegalArgumentException.class, () -> TimedHoldDriver.execute(offers));
    else {
      var result = TimedHoldDriver.execute(offers);
      assertEquals(512, result.samples().size());
      assertTrue(result.maximumActiveWorkers() <= 16);
      assertTrue(result.maximumPendingContinuations() <= 512);
      assertTrue(
          result.samples().stream()
              .allMatch(sample -> sample.attempts() == 0 && !sample.beforeDeadline()));
    }
    assertEquals(0, holdRequests.get());
  }

  @Test
  void interruptedRunDrainsOwnedWorkersAndRetainsUnacknowledgedExchange() throws Exception {
    quietDelayMillis = 10000;
    var failure = new AtomicReference<Throwable>();
    var exited = new CountDownLatch(1);
    Thread caller =
        Thread.ofPlatform()
            .start(
                () -> {
                  try {
                    TimedHoldDriver.execute(
                        List.of(
                            new TimedHoldDriver.Offer(
                                actor, intent(QUIET, "interrupted"), System.nanoTime(), 2)));
                    failure.set(
                        new AssertionError(
                            "An interrupted run must not produce a passing result."));
                  } catch (Exception observed) {
                    failure.set(observed);
                  } finally {
                    exited.countDown();
                  }
                });
    try {
      assertTrue(quietArrived.await(4, TimeUnit.SECONDS));
      caller.interrupt();
      assertTrue(
          exited.await(4, TimeUnit.SECONDS), "Owned HTTP workers must drain after interruption.");
      assertInstanceOf(InterruptedException.class, failure.get());
      assertTrue(actor.hasUnacknowledgedExchange());
    } finally {
      caller.interrupt();
      caller.join(4000);
      assertFalse(caller.isAlive());
    }
  }

  private WorkloadIntent intent(UUID workspace, String key) {
    return new WorkloadIntent(0, workspace, ROOM, Instant.now().plusSeconds(86400), key);
  }

  private void respond(HttpExchange exchange) {
    try {
      if (exchange.getRequestBody().readAllBytes().length > 4096)
        throw new IllegalStateException("Owned request exceeded its bound.");
      String path = exchange.getRequestURI().getPath();
      int status = 200;
      String body;
      if (path.equals("/api/csrf"))
        body = "{\"headerName\":\"X-CSRF-TOKEN\",\"token\":\"synthetic-test\"}";
      else if (path.equals("/api/session")) body = "{\"authenticated\":true}";
      else {
        holdRequests.incrementAndGet();
        if (path.contains(QUIET.toString())) {
          quietArrived.countDown();
          Thread.sleep(quietDelayMillis);
          status = 201;
          body = "{\"id\":\"00000000-0000-0000-0000-000000000004\"}";
        } else {
          status = 503;
          exchange.getResponseHeaders().set("Retry-After", Integer.toString(retryAfterSeconds));
          body = "{\"code\":\"RESOURCE_BUSY\"}";
        }
      }
      byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().set("Content-Type", "application/json");
      exchange.sendResponseHeaders(status, bytes.length);
      try (var stream = exchange.getResponseBody()) {
        stream.write(bytes);
      }
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    } catch (IOException canceledOwnedClient) {
      // Deadline/interruption cases deliberately cancel a response still owned by this target.
    } finally {
      exchange.close();
    }
  }
}
