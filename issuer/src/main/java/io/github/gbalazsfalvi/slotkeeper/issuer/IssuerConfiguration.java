package io.github.gbalazsfalvi.slotkeeper.issuer;

import io.github.gbalazsfalvi.slotkeeper.permit.*;
import java.io.IOException;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.jackson.autoconfigure.*;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;

/** Fixed product policy/key wiring; comparison alternatives exist only in a separate artifact. */
@Configuration(proxyBeanMethods = false)
public class IssuerConfiguration {
  /** Creates explicit issuer wiring. */
  public IssuerConfiguration() {}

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
   * Installs the only production signature algorithm.
   *
   * @return fixed ML-DSA-65 implementation
   */
  @Bean
  @ConditionalOnMissingBean(PermitSignatures.class)
  public PermitSignatures signatures() {
    return new MlDsa65Signatures();
  }

  /**
   * Installs the product's nonrefundable policy.
   *
   * @return three distinct intents per rolling ten minutes
   */
  @Bean
  @ConditionalOnMissingBean(ApprovalBudget.class)
  public ApprovalBudget budget() {
    return ApprovalBudget.standard();
  }

  /**
   * Loads issuer-only material and durable authority.
   *
   * @param source issuer-role connections
   * @param env fixed process configuration
   * @param signatures fixed primitive
   * @param budget composition-time approval policy
   * @param telemetry bounded numeric observations
   * @return issuer use case
   * @throws IOException for unavailable private material
   * @throws GeneralSecurityException for invalid fixed-level key material
   */
  @Bean
  public GrantIssuer issuer(
      DataSource source,
      Environment env,
      PermitSignatures signatures,
      ApprovalBudget budget,
      AdmissionTelemetry telemetry)
      throws IOException, GeneralSecurityException {
    String issuer = env.getRequiredProperty("slotkeeper.admission.issuer");
    String audience = env.getRequiredProperty("slotkeeper.admission.audience");
    byte[] encoded =
        Files.readAllBytes(Path.of(env.getRequiredProperty("slotkeeper.admission.private-key")));
    PrivateKey key =
        signatures instanceof MlDsa65Signatures ml
            ? ml.readPrivateKey(encoded)
            : KeyFactory.getInstance(signatures.algorithm())
                .generatePrivate(new java.security.spec.PKCS8EncodedKeySpec(encoded));
    Arrays.fill(encoded, (byte) 0);
    Set<UUID> scopes = new HashSet<>();
    for (String id : env.getRequiredProperty("slotkeeper.admission.workspaces").split(","))
      scopes.add(UUID.fromString(id));
    return new GrantIssuer(
        new JdbcGrantLedger(source, issuer, budget),
        new PermitCodec(signatures, issuer, audience),
        env.getRequiredProperty("slotkeeper.admission.key-id"),
        key,
        new WorkspaceCapacity(scopes),
        telemetry);
  }

  /**
   * Rejects ambiguous service JSON before issuing authority.
   *
   * @return duplicate-key rejection
   */
  @Bean
  public JsonFactoryBuilderCustomizer duplicateKeys() {
    return builder -> builder.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION);
  }

  /**
   * Keeps the service request schema closed.
   *
   * @return strict unknown/trailing/null rules
   */
  @Bean
  public JsonMapperBuilderCustomizer strictJson() {
    return builder ->
        builder.enable(
            DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
            DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
            DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES);
  }
}
