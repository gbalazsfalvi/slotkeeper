package io.github.gbalazsfalvi.slotkeeper.permit;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers;
import org.bouncycastle.asn1.x509.*;
import org.junit.jupiter.api.Test;

/** External RFC vector and provider key round trips, independent from the permit serializer. */
class MlDsa65SignaturesTest {
  @Test
  void verifiesRfc9964FigureFourAndRejectsAnAlteredMessage() throws Exception {
    var primitive = new MlDsa65Signatures();
    try (var input = getClass().getResourceAsStream("/rfc9964-ml65-public.json")) {
      var vector = tools.jackson.databind.json.JsonMapper.builder().build().readTree(input);
      byte[] publicBytes = Base64.getUrlDecoder().decode(vector.get("publicKey").asString());
      var spki =
          new SubjectPublicKeyInfo(
              new AlgorithmIdentifier(NISTObjectIdentifiers.id_ml_dsa_65), publicBytes);
      PublicKey key = primitive.readPublicKey(spki.getEncoded());
      byte[] message = vector.get("signingInput").asString().getBytes(StandardCharsets.US_ASCII);
      byte[] signature = Base64.getUrlDecoder().decode(vector.get("signature").asString());
      assertTrue(primitive.verify(message, signature, key));
      message[0] ^= 1;
      assertFalse(primitive.verify(message, signature, key));
      assertFalse(primitive.verify(message, new byte[0], key));
    }
  }

  @Test
  void persistsOnlyTheFixedParameterSetAndRejectsOtherKeys() throws Exception {
    var primitive = new MlDsa65Signatures();
    KeyPair keys = primitive.generateKeyPair();
    PublicKey publicKey = primitive.readPublicKey(keys.getPublic().getEncoded());
    PrivateKey privateKey = primitive.readPrivateKey(keys.getPrivate().getEncoded());
    byte[] message = "isolated-key-roundtrip".getBytes(StandardCharsets.UTF_8);
    assertTrue(primitive.verify(message, primitive.sign(message, privateKey), publicKey));
    var wrong = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    assertThrows(InvalidKeyException.class, () -> primitive.sign(message, wrong.getPrivate()));
    assertThrows(
        InvalidKeyException.class,
        () -> primitive.verify(message, new byte[3309], wrong.getPublic()));
    assertThrows(
        GeneralSecurityException.class,
        () -> primitive.readPublicKey(wrong.getPublic().getEncoded()));
    assertThrows(
        GeneralSecurityException.class,
        () -> primitive.readPrivateKey(wrong.getPrivate().getEncoded()));
  }
}
