package io.github.gbalazsfalvi.slotkeeper.measurement;

import io.github.gbalazsfalvi.slotkeeper.core.ProblemCode;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;
import tools.jackson.databind.json.JsonMapper;

/** Private preauthenticated session; ordinary HTTP security and current membership stay enabled. */
final class BrowserActor {
  private static final JsonMapper JSON = JsonMapper.builder().build();
  private final HttpClient http;
  private final URI base;
  private final String cookie;
  private final String csrfHeader, csrf;
  private final Map<String, UUID> reservations = new ConcurrentHashMap<>();
  private final LongAdder sent = new LongAdder(), received = new LongAdder();
  private final java.util.concurrent.atomic.AtomicBoolean unacknowledged =
      new java.util.concurrent.atomic.AtomicBoolean();

  BrowserActor(HttpClient http, int port, String cookie) throws Exception {
    this.http = http;
    this.base = URI.create("http://127.0.0.1:" + port);
    this.cookie = cookie;
    var request =
        HttpRequest.newBuilder(base.resolve("/api/csrf"))
            .header("Cookie", cookie)
            .timeout(Duration.ofSeconds(3))
            .GET()
            .build();
    var response = http.send(request, ignored -> new LimitedBody());
    if (response.statusCode() != 200)
      throw new IOException("Authenticated fixture CSRF setup failed.");
    var node = JSON.readTree(response.body());
    csrfHeader = node.required("headerName").asString();
    csrf = node.required("token").asString();
    if (!csrfHeader.equals("X-CSRF-TOKEN") || csrf.isEmpty() || csrf.length() > 512)
      throw new IOException("Invalid fixture CSRF response.");
    var session =
        http.send(
            HttpRequest.newBuilder(base.resolve("/api/session"))
                .header("Cookie", cookie)
                .timeout(Duration.ofSeconds(3))
                .GET()
                .build(),
            ignored -> new LimitedBody());
    if (session.statusCode() != 200
        || !JSON.readTree(session.body()).path("authenticated").asBoolean())
      throw new IOException("Synthetic session was not authenticated.");
  }

  RequestSample hold(WorkloadIntent intent, long offeredNanos, int deadlineMillis, Random random) {
    long deadline = offeredNanos + TimeUnit.MILLISECONDS.toNanos(deadlineMillis);
    int attempts = 0;
    Exchange terminal = new Exchange(0, "DEADLINE_EXCEEDED", null, 0);
    while (System.nanoTime() < deadline) {
      attempts++;
      terminal =
          exchange(
              "/api/workspaces/" + intent.workspace() + "/holds",
              JSON.writeValueAsBytes(Map.of("roomId", intent.room(), "startAt", intent.start())),
              intent.key(),
              deadline);
      if (terminal.id != null) reservations.put(intent.key(), terminal.id);
      if ((terminal.status != 0 && terminal.status != 429 && terminal.status != 503)
          || attempts >= 150) break;
      long pause = Math.max(40 + random.nextInt(61), terminal.retryAfter * 1000L);
      if (System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(pause) >= deadline) break;
      try {
        Thread.sleep(pause);
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        break;
      }
    }
    long finished = System.nanoTime();
    return new RequestSample(
        terminal.status,
        terminal.code,
        Math.max(0, finished - offeredNanos),
        finished <= deadline,
        attempts);
  }

  int cancel(WorkloadIntent intent) {
    UUID id = reservations.get(intent.key());
    if (id == null) return 0;
    return exchange(
            "/api/workspaces/" + intent.workspace() + "/reservations/" + id + "/cancel",
            new byte[] {123, 125},
            null,
            System.nanoTime() + TimeUnit.SECONDS.toNanos(5))
        .status;
  }

  long sentEntityBytes() {
    return sent.sum();
  }

  long receivedEntityBytes() {
    return received.sum();
  }

  boolean hasUnacknowledgedExchange() {
    return unacknowledged.get();
  }

  private Exchange exchange(String path, byte[] body, String key, long deadline) {
    CompletableFuture<HttpResponse<byte[]>> pending = null;
    try {
      long remaining = deadline - System.nanoTime();
      if (remaining <= 0) return new Exchange(0, "DEADLINE_EXCEEDED", null, 0);
      var builder =
          HttpRequest.newBuilder(base.resolve(path))
              .header("Cookie", cookie)
              .header(csrfHeader, csrf)
              .header("Content-Type", "application/json")
              .timeout(Duration.ofNanos(Math.min(remaining, TimeUnit.SECONDS.toNanos(2))))
              .POST(HttpRequest.BodyPublishers.ofByteArray(body));
      if (key != null) builder.header("Idempotency-Key", key);
      sent.add(body.length);
      pending = http.sendAsync(builder.build(), ignored -> new LimitedBody());
      var response =
          pending.get(Math.min(remaining, TimeUnit.SECONDS.toNanos(2)), TimeUnit.NANOSECONDS);
      received.add(response.body().length);
      var node = JSON.readTree(response.body());
      String code = "NONE";
      UUID id = null;
      if (response.statusCode() == 200 || response.statusCode() == 201) {
        if (key != null) id = UUID.fromString(node.required("id").asString());
      } else {
        String candidate = node.path("code").asString("");
        try {
          code = ProblemCode.valueOf(candidate).name();
        } catch (IllegalArgumentException invalid) {
          code = "PROTOCOL_ERROR";
        }
      }
      long retry = 0;
      try {
        retry =
            Math.max(
                0,
                Math.min(
                    600, Long.parseLong(response.headers().firstValue("Retry-After").orElse("0"))));
      } catch (NumberFormatException invalid) {
        /* Bounded seeded backoff remains. */
      }
      return new Exchange(response.statusCode(), code, id, retry);
    } catch (Exception unavailable) {
      if (pending != null) {
        unacknowledged.set(true);
        pending.cancel(true);
      }
      if (unavailable instanceof InterruptedException) Thread.currentThread().interrupt();
      return new Exchange(0, "TRANSPORT_ERROR", null, 0);
    }
  }

  private record Exchange(int status, String code, UUID id, long retryAfter) {}

  private static final class LimitedBody implements HttpResponse.BodySubscriber<byte[]> {
    private final CompletableFuture<byte[]> result = new CompletableFuture<>();
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private Flow.Subscription subscription;

    @Override
    public CompletionStage<byte[]> getBody() {
      return result;
    }

    @Override
    public void onSubscribe(Flow.Subscription value) {
      subscription = value;
      value.request(1);
    }

    @Override
    public void onNext(List<ByteBuffer> buffers) {
      for (var buffer : buffers) {
        if (bytes.size() + buffer.remaining() > 32768) {
          subscription.cancel();
          result.completeExceptionally(new IOException("Owned response exceeded its bound."));
          return;
        }
        byte[] part = new byte[buffer.remaining()];
        buffer.get(part);
        bytes.writeBytes(part);
      }
      subscription.request(1);
    }

    @Override
    public void onError(Throwable error) {
      result.completeExceptionally(error);
    }

    @Override
    public void onComplete() {
      result.complete(bytes.toByteArray());
    }
  }
}
