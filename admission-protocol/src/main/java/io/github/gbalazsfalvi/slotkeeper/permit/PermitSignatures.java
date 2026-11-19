package io.github.gbalazsfalvi.slotkeeper.permit;

import java.security.*;

/** A fixed trusted primitive; envelope fields never select a cryptographic implementation. */
public interface PermitSignatures {
  /**
   * Identifies the fixed primitive.
   *
   * @return the fully specified trusted JOSE algorithm name
   */
  String algorithm();

  /**
   * Bounds signature decoding.
   *
   * @return the exact raw signature length
   */
  int signatureBytes();

  /**
   * Signs the exact ASCII JWS signing input.
   *
   * @param message protected-header and payload bytes
   * @param key issuer-owned private key
   * @return raw signature bytes
   * @throws GeneralSecurityException when key or provider operation fails
   */
  byte[] sign(byte[] message, PrivateKey key) throws GeneralSecurityException;

  /**
   * Verifies the exact signing input with a locally trusted public key.
   *
   * @param message exact JWS signing input
   * @param signature raw signature bytes
   * @param key locally configured public key
   * @return whether the signature is valid
   * @throws GeneralSecurityException when the cryptographic operation fails
   */
  boolean verify(byte[] message, byte[] signature, PublicKey key) throws GeneralSecurityException;
}
