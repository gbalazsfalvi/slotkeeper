package io.github.gbalazsfalvi.slotkeeper.permit;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import tools.jackson.core.*;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

/** Strict compact JWS for one application purpose; no token-supplied key or algorithm lookup. */
public final class PermitCodec {
  /** Fixed application-purpose discriminator in the protected header. */
  public static final String TYPE = "slotkeeper-hold-permit+jwt";

  /** Fixed signed application contract version. */
  public static final String PROFILE = "slotkeeper.hold-admission.v1";

  /** The encoded internal authority is bounded before any decoding or cryptography. */
  public static final int MAX_ENCODED_BYTES = 8192;

  private static final Set<String> HEADER_FIELDS = Set.of("alg", "typ", "kid");
  private static final Set<String> CLAIM_FIELDS =
      Set.of(
          "iss",
          "aud",
          "profile",
          "sub",
          "workspace",
          "operation",
          "room",
          "startAt",
          "keyDigest",
          "iat",
          "exp",
          "jti");
  private static final JsonMapper JSON =
      JsonMapper.builder(
              JsonFactory.builder()
                  .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                  .streamReadConstraints(
                      StreamReadConstraints.builder()
                          .maxNestingDepth(8)
                          .maxStringLength(2048)
                          .maxNumberLength(20)
                          .build())
                  .build())
          .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
          .build();
  private final PermitSignatures signatures;
  private final String issuer;
  private final String audience;

  /**
   * Pins the service profile to server-owned configuration.
   *
   * @param signatures fixed cryptographic implementation
   * @param issuer exact expected issuer
   * @param audience exact expected receiver audience
   */
  public PermitCodec(PermitSignatures signatures, String issuer, String audience) {
    this.signatures = Objects.requireNonNull(signatures);
    this.issuer = boundedIdentity(issuer);
    this.audience = boundedIdentity(audience);
  }

  /**
   * Produces a compact envelope from reserved issuer metadata.
   *
   * @param permit committed grant metadata
   * @param privateKey issuer-owned signing key; never needed by a receiver
   * @return signed ASCII envelope
   * @throws RuleViolation when the signing operation is unavailable
   */
  public String sign(HoldPermit permit, PrivateKey privateKey) {
    if (!issuer.equals(permit.issuer()))
      throw new IllegalArgumentException("Grant issuer is inconsistent.");
    Map<String, Object> claims = new LinkedHashMap<>();
    claims.put("iss", issuer);
    claims.put("aud", audience);
    claims.put("profile", PROFILE);
    claims.put("sub", permit.intent().actorId().toString());
    claims.put("workspace", permit.intent().workspaceId().toString());
    claims.put("operation", "CREATE_HOLD");
    claims.put("room", permit.intent().roomId().toString());
    claims.put("startAt", permit.intent().startAt().toString());
    claims.put("keyDigest", permit.intent().keyDigest());
    claims.put("iat", permit.issuedAt());
    claims.put("exp", permit.expiresAt());
    claims.put("jti", permit.nonce());
    String input =
        encode(
                JSON.writeValueAsBytes(
                    Map.of("alg", signatures.algorithm(), "typ", TYPE, "kid", permit.keyId())))
            + "."
            + encode(JSON.writeValueAsBytes(claims));
    try {
      String result =
          input
              + "."
              + encode(signatures.sign(input.getBytes(StandardCharsets.US_ASCII), privateKey));
      if (result.length() > MAX_ENCODED_BYTES)
        throw new IllegalStateException("The configured permit profile exceeds its bound.");
      return result;
    } catch (GeneralSecurityException unavailable) {
      throw new RuleViolation(ProblemCode.SERVICE_UNAVAILABLE);
    }
  }

  /**
   * Checks structure and expected policy before invoking the pinned signature verifier. This does
   * not replace the transaction's post-lock live-time and redemption checks.
   *
   * @param compact bounded untrusted envelope
   * @param expected current authenticated typed intent
   * @param trustedKeys local immutable public-key policy, never supplied by a browser
   * @return verified authority metadata
   * @throws RuleViolation when the envelope, policy, signature or binding is invalid
   */
  public HoldPermit verify(
      String compact, HoldIntent expected, Map<String, PublicKey> trustedKeys) {
    try {
      if (compact == null
          || compact.isEmpty()
          || compact.length() > MAX_ENCODED_BYTES
          || !compact.matches("[A-Za-z0-9_.-]+")) throw invalid();
      String[] parts = compact.split("\\.", -1);
      if (parts.length != 3) throw invalid();
      JsonNode header = document(decode(parts[0]), HEADER_FIELDS);
      if (!TYPE.equals(text(header, "typ")) || !signatures.algorithm().equals(text(header, "alg")))
        throw invalid();
      String kid = text(header, "kid");
      PublicKey key = trustedKeys.get(kid);
      if (key == null) throw invalid();
      JsonNode claims = document(decode(parts[1]), CLAIM_FIELDS);
      if (!issuer.equals(text(claims, "iss"))
          || !audience.equals(text(claims, "aud"))
          || !PROFILE.equals(text(claims, "profile"))
          || !"CREATE_HOLD".equals(text(claims, "operation"))) throw invalid();
      HoldIntent intent =
          new HoldIntent(
              uuid(claims, "sub"),
              uuid(claims, "workspace"),
              uuid(claims, "room"),
              instant(claims, "startAt"),
              text(claims, "keyDigest"));
      HoldPermit permit =
          new HoldPermit(
              issuer,
              kid,
              text(claims, "jti"),
              intent,
              number(claims, "iat"),
              number(claims, "exp"));
      permit.requireMatches(expected);
      byte[] signature = decode(parts[2]);
      if (signature.length != signatures.signatureBytes()
          || !signatures.verify(
              (parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII), signature, key))
        throw invalid();
      return permit;
    } catch (GeneralSecurityException | RuntimeException rejected) {
      // Do not echo parsing errors, claim values, key details or signature bytes.
      throw invalid();
    }
  }

  private static JsonNode document(byte[] bytes, Set<String> fields) {
    JsonNode node = JSON.readTree(bytes);
    if (node == null || !node.isObject() || !Set.copyOf(node.propertyNames()).equals(fields))
      throw invalid();
    return node;
  }

  private static String text(JsonNode node, String field) {
    JsonNode value = node.get(field);
    if (!value.isString()) throw invalid();
    return value.asString();
  }

  private static long number(JsonNode node, String field) {
    JsonNode value = node.get(field);
    if (!value.isIntegralNumber() || !value.canConvertToLong()) throw invalid();
    return value.asLong();
  }

  private static UUID uuid(JsonNode node, String field) {
    String value = text(node, field);
    UUID id = UUID.fromString(value);
    if (!id.toString().equals(value)) throw invalid();
    return id;
  }

  private static Instant instant(JsonNode node, String field) {
    String value = text(node, field);
    Instant parsed = Instant.parse(value);
    if (!parsed.toString().equals(value)) throw invalid();
    return parsed;
  }

  private static byte[] decode(String value) {
    if (value.isEmpty()) throw invalid();
    byte[] bytes = Base64.getUrlDecoder().decode(value);
    if (!encode(bytes).equals(value)) throw invalid();
    return bytes;
  }

  private static String encode(byte[] value) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
  }

  private static String boundedIdentity(String value) {
    if (value == null || value.isBlank() || value.length() > 256)
      throw new IllegalArgumentException("A bounded configured service identity is required.");
    return value;
  }

  private static RuleViolation invalid() {
    return new RuleViolation(ProblemCode.ADMISSION_REJECTED);
  }
}
