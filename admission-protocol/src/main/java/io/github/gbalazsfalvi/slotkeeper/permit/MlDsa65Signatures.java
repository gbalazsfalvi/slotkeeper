package io.github.gbalazsfalvi.slotkeeper.permit;

import java.security.*;
import java.security.spec.*;
import org.bouncycastle.jcajce.spec.ContextParameterSpec;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

/**
 * Fixed ML-DSA-65 with RFC 9964's empty context. Provider selection is explicit and does not mutate
 * the VM's global provider registry. Fresh Signature objects avoid sharing mutable signing state.
 */
public final class MlDsa65Signatures implements PermitSignatures {
  private static final Provider PROVIDER = new BouncyCastleProvider();
  private final SecureRandom random = new SecureRandom();

  /** Creates the fixed, thread-safe primitive factory. */
  public MlDsa65Signatures() {}

  @Override
  public String algorithm() {
    return "ML-DSA-65";
  }

  @Override
  public int signatureBytes() {
    return 3309;
  }

  @Override
  public byte[] sign(byte[] message, PrivateKey key) throws GeneralSecurityException {
    requireLevel(key);
    Signature signer = signature();
    signer.initSign(key, random);
    signer.setParameter(ContextParameterSpec.EMPTY_CONTEXT_SPEC);
    signer.update(message);
    return signer.sign();
  }

  @Override
  public boolean verify(byte[] message, byte[] value, PublicKey key)
      throws GeneralSecurityException {
    requireLevel(key);
    if (value.length != signatureBytes()) return false;
    Signature verifier = signature();
    verifier.initVerify(key);
    verifier.setParameter(ContextParameterSpec.EMPTY_CONTEXT_SPEC);
    verifier.update(message);
    return verifier.verify(value);
  }

  /**
   * Generates local issuer material without persisting or printing private bytes.
   *
   * @return an ML-DSA-65 key pair
   * @throws GeneralSecurityException when the provider is unavailable
   */
  public KeyPair generateKeyPair() throws GeneralSecurityException {
    return KeyPairGenerator.getInstance(algorithm(), PROVIDER).generateKeyPair();
  }

  /**
   * Loads only the configured parameter level from an X.509 SubjectPublicKeyInfo.
   *
   * @param encoded configured DER public key
   * @return a validated fixed-level public key
   * @throws GeneralSecurityException for invalid key material or a different parameter set
   */
  public PublicKey readPublicKey(byte[] encoded) throws GeneralSecurityException {
    PublicKey key =
        KeyFactory.getInstance(algorithm(), PROVIDER)
            .generatePublic(new X509EncodedKeySpec(encoded));
    requireLevel(key);
    return key;
  }

  /**
   * Loads an issuer-owned PKCS#8 key; callers must enforce private-file isolation.
   *
   * @param encoded issuer-owned DER private key
   * @return a validated fixed-level private key
   * @throws GeneralSecurityException for invalid material or a different parameter set
   */
  public PrivateKey readPrivateKey(byte[] encoded) throws GeneralSecurityException {
    PrivateKey key =
        KeyFactory.getInstance(algorithm(), PROVIDER)
            .generatePrivate(new PKCS8EncodedKeySpec(encoded));
    requireLevel(key);
    return key;
  }

  private Signature signature() throws GeneralSecurityException {
    Signature value = Signature.getInstance(algorithm(), PROVIDER);
    return value;
  }

  private static void requireLevel(Key key) throws InvalidKeyException {
    if (key == null || !"ML-DSA-65".equals(key.getAlgorithm()))
      throw new InvalidKeyException("The configured key must use ML-DSA-65.");
  }
}
