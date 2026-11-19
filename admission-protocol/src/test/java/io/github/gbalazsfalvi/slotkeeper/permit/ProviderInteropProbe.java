package io.github.gbalazsfalvi.slotkeeper.permit;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;

/** Runs in the pinned supported JRE; only a public summary leaves the process. */
public final class ProviderInteropProbe {
  private ProviderInteropProbe() {}

  /**
   * Proves BC-to-SUN and SUN-to-BC compatibility with empty contexts.
   *
   * @param args unused
   * @throws Exception if either independent provider rejects the other
   */
  public static void main(String[] args) throws Exception {
    var bc = new MlDsa65Signatures();
    byte[] message = "slotkeeper-cross-provider-conformance".getBytes(StandardCharsets.US_ASCII);
    KeyPair bcKeys = bc.generateKeyPair();
    var nativeFactory = KeyFactory.getInstance("ML-DSA-65", "SUN");
    var nativeVerifier = Signature.getInstance("ML-DSA-65", "SUN");
    nativeVerifier.initVerify(
        nativeFactory.generatePublic(new X509EncodedKeySpec(bcKeys.getPublic().getEncoded())));
    nativeVerifier.update(message);
    if (!nativeVerifier.verify(bc.sign(message, bcKeys.getPrivate())))
      throw new AssertionError("BC to SUN failed.");
    KeyPair sunKeys = KeyPairGenerator.getInstance("ML-DSA-65", "SUN").generateKeyPair();
    var nativeSigner = Signature.getInstance("ML-DSA-65", "SUN");
    nativeSigner.initSign(sunKeys.getPrivate());
    nativeSigner.update(message);
    if (!bc.verify(
        message, nativeSigner.sign(), bc.readPublicKey(sunKeys.getPublic().getEncoded())))
      throw new AssertionError("SUN to BC failed.");
    System.out.println(
        "PASS: BC 1.83 <-> SUN ML-DSA-65, empty context, "
            + System.getProperty("java.runtime.version"));
  }
}
