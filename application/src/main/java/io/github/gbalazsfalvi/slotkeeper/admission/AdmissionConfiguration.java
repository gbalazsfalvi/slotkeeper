package io.github.gbalazsfalvi.slotkeeper.admission;

import io.github.gbalazsfalvi.slotkeeper.core.reservation.ReservationService;
import io.github.gbalazsfalvi.slotkeeper.permit.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;

/** Fixed production composition; there is no unsigned, classical or budget-off runtime flag. */
@Configuration(proxyBeanMethods = false)
public class AdmissionConfiguration {
  /** Creates explicit receiver wiring. */
  public AdmissionConfiguration() {}

  /**
   * Keeps normal product observations inert unless an explicit composition supplies a collector.
   *
   * @return no-op work observation
   */
  @Bean
  @ConditionalOnMissingBean(AdmissionTelemetry.class)
  public AdmissionTelemetry telemetry() {
    return AdmissionTelemetry.none();
  }

  /**
   * Bounds JSSE/HTTP tasks independently from the two workspace admission positions.
   *
   * @return four transport threads with a fixed sixteen-task queue
   */
  @Bean(destroyMethod = "shutdownNow")
  public ExecutorService issuerTransportExecutor() {
    return new ThreadPoolExecutor(
        4,
        4,
        0,
        TimeUnit.MILLISECONDS,
        new ArrayBlockingQueue<>(16),
        Thread.ofPlatform().daemon().name("issuer-transport-", 0).factory(),
        new ThreadPoolExecutor.AbortPolicy());
  }

  /**
   * Loads only this receiver's TLS identity and pinned issuer leaf store.
   *
   * @param env trusted private configuration
   * @param issuerTransportExecutor bounded process transport resources
   * @return isolated mTLS HTTP/1.1 transport without redirect following
   * @throws Exception if private identity/trust is unavailable
   */
  @Bean(destroyMethod = "close")
  public HttpClient issuerTransport(Environment env, ExecutorService issuerTransportExecutor)
      throws Exception {
    char[] password = env.getRequiredProperty("slotkeeper.admission.tls-password").toCharArray();
    try {
      var tls =
          PinnedTls.context(
              Path.of(env.getRequiredProperty("slotkeeper.admission.tls-identity")),
              Path.of(env.getRequiredProperty("slotkeeper.admission.tls-trust")),
              password);
      return HttpClient.newBuilder()
          .sslContext(tls)
          .executor(issuerTransportExecutor)
          .connectTimeout(Duration.ofSeconds(1))
          .followRedirects(HttpClient.Redirect.NEVER)
          .version(HttpClient.Version.HTTP_1_1)
          .build();
    } finally {
      Arrays.fill(password, '\0');
    }
  }

  /**
   * Pins the ML-DSA-65 public key and two configured workspace positions for this process.
   *
   * @param env trusted configuration
   * @param issuerTransport isolated transport
   * @param telemetry numeric observations
   * @return required fixed-profile admission
   * @throws Exception if key or scope configuration is invalid
   */
  @Bean
  @ConditionalOnMissingBean(PermitAdmission.class)
  public PermitAdmission permitAdmission(
      Environment env, HttpClient issuerTransport, AdmissionTelemetry telemetry) throws Exception {
    var primitive = new MlDsa65Signatures();
    var key =
        primitive.readPublicKey(
            Files.readAllBytes(
                Path.of(env.getRequiredProperty("slotkeeper.admission.public-key"))));
    Set<UUID> scopes = new HashSet<>();
    for (String id : env.getRequiredProperty("slotkeeper.admission.workspaces").split(","))
      scopes.add(UUID.fromString(id));
    return new PermitAdmission(
        new IssuerClient(
            issuerTransport, URI.create(env.getRequiredProperty("slotkeeper.admission.endpoint"))),
        new PermitCodec(
            primitive,
            env.getRequiredProperty("slotkeeper.admission.issuer"),
            env.getRequiredProperty("slotkeeper.admission.audience")),
        Map.of(env.getRequiredProperty("slotkeeper.admission.key-id"), key),
        new WorkspaceCapacity(scopes),
        telemetry);
  }

  /**
   * Makes signed authority mandatory for the existing HTTP hold endpoint.
   *
   * @param reservations transactional core
   * @param admission fixed issuer/verifier
   * @param telemetry numeric observations
   * @return receipt-first signed orchestration
   */
  @Bean
  public HoldCreation holds(
      ReservationService reservations, PermitAdmission admission, AdmissionTelemetry telemetry) {
    return new SignedHoldCreation(reservations, admission, telemetry);
  }
}
