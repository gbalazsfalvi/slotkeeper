package io.github.gbalazsfalvi.slotkeeper.permit;

import static org.junit.jupiter.api.Assertions.*;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Exercises actual signatures and strict parsing; no caller controls trust or the algorithm. */
class PermitCodecTest {
  @ParameterizedTest(name = "{displayName} [{index}]")
  @ValueSource(
      strings = {
        "iss",
        "aud",
        "profile",
        "operation",
        "iat-fraction",
        "exp-string",
        "extra-field",
        "embedded-key"
      })
  void rejectsWrongClaimPolicyBeforeInvokingCryptography(String mutation) {
    String[] parts = CODEC.sign(permit(), keys.getPrivate()).split("\\.");
    var mapper = tools.jackson.databind.json.JsonMapper.builder().build();
    var payload =
        (tools.jackson.databind.node.ObjectNode)
            mapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
    switch (mutation) {
      case "iss", "aud", "profile", "operation" -> payload.put(mutation, "wrong-policy");
      case "iat-fraction" -> payload.put("iat", 1795089600.5);
      case "exp-string" -> payload.put("exp", "1795089630");
      case "extra-field" -> payload.put("unexpected", true);
      case "embedded-key" -> payload.putObject("jwk").put("kty", "AKP");
      default -> throw new AssertionError("Unknown fixture mutation.");
    }
    String invalid = parts[0] + "." + encode(mapper.writeValueAsBytes(payload)) + "." + parts[2];
    var cheap = new PermitCodec(new VerificationMustNotRun(), ISSUER, AUDIENCE);
    assertEquals(
        ProblemCode.ADMISSION_REJECTED,
        assertThrows(
                RuleViolation.class,
                () -> cheap.verify(invalid, INTENT, Map.of(KID, keys.getPublic())))
            .code());
  }

  private static final String ISSUER = "urn:slotkeeper:issuer:test";
  private static final String AUDIENCE = "urn:slotkeeper:booking:test";
  private static final String KID = "ml65-test-key";
  private static final MlDsa65Signatures SIGNATURES = new MlDsa65Signatures();
  private static final PermitCodec CODEC = new PermitCodec(SIGNATURES, ISSUER, AUDIENCE);
  private static final Actor ACTOR =
      new Actor(UUID.fromString("00000000-0000-4000-8000-000000000001"));
  private static final UUID WORKSPACE = UUID.fromString("00000000-0000-4000-8000-000000000002");
  private static final UUID ROOM = UUID.fromString("00000000-0000-4000-8000-000000000003");
  private static final HoldIntent INTENT =
      HoldIntent.of(
          ACTOR, WORKSPACE, ROOM, Instant.parse("2026-11-20T10:00:00Z"), "scoped-request-one");
  private static KeyPair keys;

  @BeforeAll
  static void keyPair() throws GeneralSecurityException {
    keys = SIGNATURES.generateKeyPair();
  }

  private static HoldPermit permit() {
    return new HoldPermit(ISSUER, KID, "ABEiM0RVZneImaq7zN3u_w", INTENT, 1795089600L, 1795089630L);
  }

  @Test
  void verifiesAnActualMlDsa65JwsWithTheExpectedTypedBinding() {
    String encoded = CODEC.sign(permit(), keys.getPrivate());
    assertTrue(encoded.length() < 8192);
    assertEquals(3309, Base64.getUrlDecoder().decode(encoded.split("\\.")[2]).length);
    assertEquals(permit(), CODEC.verify(encoded, INTENT, Map.of(KID, keys.getPublic())));
  }

  @Test
  void rejectsChangedSignatureAndDifferentTrustedKey() throws GeneralSecurityException {
    String[] parts = CODEC.sign(permit(), keys.getPrivate()).split("\\.");
    byte[] signature = Base64.getUrlDecoder().decode(parts[2]);
    signature[signature.length - 1] ^= 1;
    assertRejected(String.join(".", parts[0], parts[1], encode(signature)), INTENT);
    KeyPair other = SIGNATURES.generateKeyPair();
    assertEquals(
        ProblemCode.ADMISSION_REJECTED,
        assertThrows(
                RuleViolation.class,
                () ->
                    CODEC.verify(
                        CODEC.sign(permit(), keys.getPrivate()),
                        INTENT,
                        Map.of(KID, other.getPublic())))
            .code());
  }

  @Test
  void rejectsAnAlteredActorWorkspaceRoomTimeOrIdempotencyIdentity() {
    String encoded = CODEC.sign(permit(), keys.getPrivate());
    for (HoldIntent wrong :
        List.of(
            HoldIntent.of(
                new Actor(UUID.randomUUID()),
                WORKSPACE,
                ROOM,
                INTENT.startAt(),
                "scoped-request-one"),
            HoldIntent.of(ACTOR, UUID.randomUUID(), ROOM, INTENT.startAt(), "scoped-request-one"),
            HoldIntent.of(
                ACTOR, WORKSPACE, UUID.randomUUID(), INTENT.startAt(), "scoped-request-one"),
            HoldIntent.of(
                ACTOR, WORKSPACE, ROOM, INTENT.startAt().plusSeconds(1800), "scoped-request-one"),
            HoldIntent.of(ACTOR, WORKSPACE, ROOM, INTENT.startAt(), "scoped-request-two"))) {
      assertRejected(encoded, wrong);
    }
  }

  @ParameterizedTest(name = "{displayName} [{index}]")
  @ValueSource(
      strings = {
        "{\"alg\":\"none\",\"typ\":\"slotkeeper-hold-permit+jwt\",\"kid\":\"ml65-test-key\"}",
        "{\"alg\":\"Ed25519\",\"typ\":\"slotkeeper-hold-permit+jwt\",\"kid\":\"ml65-test-key\"}",
        "{\"alg\":\"ML-DSA-65\",\"typ\":\"other-profile\",\"kid\":\"ml65-test-key\"}",
        "{\"alg\":\"ML-DSA-65\",\"typ\":\"slotkeeper-hold-permit+jwt\",\"kid\":\"removed-key\"}",
        "{\"alg\":\"ML-DSA-65\",\"typ\":\"slotkeeper-hold-permit+jwt\",\"kid\":\"ml65-test-key\",\"kid\":\"ml65-test-key\"}",
        "{\"alg\":\"ML-DSA-65\",\"typ\":\"slotkeeper-hold-permit+jwt\",\"kid\":\"ml65-test-key\",\"jku\":\"https://untrusted.invalid/key\"}"
      })
  void rejectsWrongPolicyBeforeInvokingExpensiveVerification(String header) {
    String[] parts = CODEC.sign(permit(), keys.getPrivate()).split("\\.");
    PermitCodec cheap = new PermitCodec(new VerificationMustNotRun(), ISSUER, AUDIENCE);
    assertEquals(
        ProblemCode.ADMISSION_REJECTED,
        assertThrows(
                RuleViolation.class,
                () ->
                    cheap.verify(
                        encode(header.getBytes(StandardCharsets.UTF_8))
                            + "."
                            + parts[1]
                            + "."
                            + parts[2],
                        INTENT,
                        Map.of(KID, keys.getPublic())))
            .code());
  }

  @ParameterizedTest(name = "{displayName} [{index}]")
  @ValueSource(strings = {"", "a.b", "a.b.c.d", "a=.b.c", "a.b.c\n"})
  void rejectsMalformedAndNoncanonicalSerialization(String value) {
    assertRejected(value, INTENT);
  }

  @Test
  void rejectsAnOversizedEnvelopeAndDuplicatePayloadFieldsBeforeCrypto() {
    assertRejected("a".repeat(8193), INTENT);
    String[] parts = CODEC.sign(permit(), keys.getPrivate()).split("\\.");
    String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
    payload = "{\"iss\":\"" + ISSUER + "\"," + payload.substring(1);
    PermitCodec cheap = new PermitCodec(new VerificationMustNotRun(), ISSUER, AUDIENCE);
    String invalid =
        parts[0] + "." + encode(payload.getBytes(StandardCharsets.UTF_8)) + "." + parts[2];
    assertEquals(
        ProblemCode.ADMISSION_REJECTED,
        assertThrows(
                RuleViolation.class,
                () -> cheap.verify(invalid, INTENT, Map.of(KID, keys.getPublic())))
            .code());
  }

  private static void assertRejected(String encoded, HoldIntent expected) {
    assertEquals(
        ProblemCode.ADMISSION_REJECTED,
        assertThrows(
                RuleViolation.class,
                () -> CODEC.verify(encoded, expected, Map.of(KID, keys.getPublic())))
            .code());
  }

  private static String encode(byte[] value) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
  }

  private static final class VerificationMustNotRun implements PermitSignatures {
    @Override
    public String algorithm() {
      return "ML-DSA-65";
    }

    @Override
    public int signatureBytes() {
      return 3309;
    }

    @Override
    public byte[] sign(byte[] message, PrivateKey key) {
      throw new AssertionError("No signing expected.");
    }

    @Override
    public boolean verify(byte[] message, byte[] signature, PublicKey key) {
      throw new AssertionError("Wrong-policy input reached cryptography.");
    }
  }
}
