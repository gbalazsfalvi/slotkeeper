package io.github.gbalazsfalvi.slotkeeper.admission;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.admission.HoldIntent;
import io.github.gbalazsfalvi.slotkeeper.permit.PermitCodec;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.Flow.*;
import tools.jackson.databind.json.JsonMapper;

/** An asynchronous bounded body subscriber makes the deadline cover headers AND the last byte. */
public final class IssuerClient implements IssuerGateway {
  private static final java.util.concurrent.atomic.LongAdder DEADLINES =
      new java.util.concurrent.atomic.LongAdder();
  private static final java.util.concurrent.atomic.LongAdder TRANSPORT_FAILURES =
      new java.util.concurrent.atomic.LongAdder();
  private static final java.util.concurrent.atomic.LongAdder STATUS_FAILURES =
      new java.util.concurrent.atomic.LongAdder();

  /**
   * Exposes aggregate bounded diagnostic categories, without request or exception contents.
   *
   * @return process-wide counts; no subject, key, token, URL or certificate data
   */
  public static Map<String, Long> observedFailures() {
    return Map.of(
        "deadlines",
        DEADLINES.sum(),
        "transport",
        TRANSPORT_FAILURES.sum(),
        "status",
        STATUS_FAILURES.sum());
  }

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private final HttpClient client;
  private final URI endpoint;

  /**
   * Installs an isolated mTLS transport and a fixed HTTPS service address.
   *
   * @param client bounded mutually authenticated transport, redirects disabled by composition
   * @param endpoint configured issuer address
   */
  public IssuerClient(HttpClient client, URI endpoint) {
    if (!"https".equals(endpoint.getScheme())
        || endpoint.getHost() == null
        || endpoint.getUserInfo() != null
        || endpoint.getFragment() != null
        || endpoint.getQuery() != null)
      throw new IllegalArgumentException("A fixed HTTPS issuer endpoint is required.");
    this.client = client;
    this.endpoint = endpoint;
  }

  @Override
  public String issue(HoldIntent intent) {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
    String body = JSON.writeValueAsString(Map.of("intent", intent, "allowRenewal", true));
    var request =
        HttpRequest.newBuilder(endpoint)
            .timeout(Duration.ofSeconds(2))
            .header("Content-Type", "application/json")
            .header("Accept", "application/jose, application/problem+json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
    CompletableFuture<HttpResponse<byte[]>> pending;
    try {
      pending =
          client.sendAsync(
              request,
              info ->
                  new BoundedBody(
                      info.headers().firstValueAsLong("Content-Length").orElse(0)
                          > PermitCodec.MAX_ENCODED_BYTES));
    } catch (RuntimeException saturated) {
      TRANSPORT_FAILURES.increment();
      throw unavailable();
    }
    try {
      var response = pending.get(Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
      if (response.statusCode() == 429) {
        int retry = 60;
        try {
          retry = Integer.parseInt(response.headers().firstValue("Retry-After").orElse("60"));
        } catch (NumberFormatException ignored) {
          /* Keep a bounded safe fallback. */
        }
        throw new AdmissionBackoff(retry);
      }
      if (response.statusCode() == 409) {
        String code = JSON.readTree(response.body()).path("code").asString("");
        throw new RuleViolation(
            "IDEMPOTENCY_CONFLICT".equals(code)
                ? ProblemCode.IDEMPOTENCY_CONFLICT
                : ProblemCode.ADMISSION_EXPIRED);
      }
      if (response.statusCode() == 403) throw new RuleViolation(ProblemCode.ADMISSION_REJECTED);
      if (response.statusCode() != 200
          || !response
              .headers()
              .firstValue("Content-Type")
              .orElse("")
              .split(";", 2)[0]
              .equalsIgnoreCase("application/jose")) {
        STATUS_FAILURES.increment();
        throw unavailable();
      }
      return new String(response.body(), StandardCharsets.ISO_8859_1);
    } catch (InterruptedException interrupted) {
      pending.cancel(true);
      Thread.currentThread().interrupt();
      throw unavailable();
    } catch (TimeoutException failed) {
      DEADLINES.increment();
      pending.cancel(true);
      throw unavailable();
    } catch (ExecutionException failed) {
      TRANSPORT_FAILURES.increment();
      pending.cancel(true);
      throw unavailable();
    } catch (AdmissionBackoff | RuleViolation safe) {
      throw safe;
    } catch (RuntimeException invalid) {
      pending.cancel(true);
      throw unavailable();
    }
  }

  private static RuleViolation unavailable() {
    return new RuleViolation(ProblemCode.SERVICE_UNAVAILABLE);
  }

  private static final class BoundedBody implements HttpResponse.BodySubscriber<byte[]> {
    private final CompletableFuture<byte[]> body = new CompletableFuture<>();
    private final ByteArrayOutputStream bytes =
        new ByteArrayOutputStream(PermitCodec.MAX_ENCODED_BYTES);
    private final boolean rejected;
    private Subscription subscription;

    BoundedBody(boolean rejected) {
      this.rejected = rejected;
    }

    @Override
    public CompletionStage<byte[]> getBody() {
      return body;
    }

    @Override
    public void onSubscribe(Subscription value) {
      subscription = value;
      if (rejected) {
        value.cancel();
        body.completeExceptionally(unavailable());
      } else value.request(1);
    }

    @Override
    public void onNext(List<ByteBuffer> buffers) {
      long offered = bytes.size();
      for (var buffer : buffers) offered += buffer.remaining();
      if (offered > PermitCodec.MAX_ENCODED_BYTES) {
        subscription.cancel();
        body.completeExceptionally(unavailable());
        return;
      }
      for (var buffer : buffers) while (buffer.hasRemaining()) bytes.write(buffer.get());
      subscription.request(1);
    }

    @Override
    public void onError(Throwable failure) {
      body.completeExceptionally(unavailable());
    }

    @Override
    public void onComplete() {
      body.complete(bytes.toByteArray());
    }
  }
}
