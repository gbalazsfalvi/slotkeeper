package io.github.gbalazsfalvi.slotkeeper.measurement;

import io.github.gbalazsfalvi.slotkeeper.permit.PermitSignatures;
import java.security.*;
import java.security.interfaces.EdECKey;

/** Classical comparison primitive, available only on the isolated measurement classpath. */
final class Ed25519Signatures implements PermitSignatures {
  @Override
  public String algorithm() {
    return "Ed25519";
  }

  @Override
  public int signatureBytes() {
    return 64;
  }

  @Override
  public byte[] sign(byte[] message, PrivateKey key) throws GeneralSecurityException {
    requireKey(key);
    var signer = Signature.getInstance("Ed25519");
    signer.initSign(key);
    signer.update(message);
    return signer.sign();
  }

  @Override
  public boolean verify(byte[] message, byte[] signature, PublicKey key)
      throws GeneralSecurityException {
    requireKey(key);
    if (signature.length != 64) return false;
    var verifier = Signature.getInstance("Ed25519");
    verifier.initVerify(key);
    verifier.update(message);
    return verifier.verify(signature);
  }

  private static void requireKey(Key key) throws InvalidKeyException {
    if (!(key instanceof EdECKey ed) || !ed.getParams().getName().equals("Ed25519"))
      throw new InvalidKeyException("The comparison requires the exact Ed25519 parameter set.");
  }
}
