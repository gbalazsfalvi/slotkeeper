package io.github.gbalazsfalvi.slotkeeper.permit;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import javax.net.ssl.*;

/** Exact local leaf trust stores plus normal JSSE chain and hostname verification. */
public final class PinnedTls {
  private PinnedTls() {}

  /**
   * Creates mutually authenticated TLS without changing any global SSL defaults.
   *
   * @param identity caller-owned PKCS12 key store
   * @param trust pinned peer leaf store
   * @param password local private-store password
   * @return isolated TLS context
   * @throws GeneralSecurityException if identity or trust cannot be loaded
   * @throws IOException if a private file is unavailable
   */
  public static SSLContext context(Path identity, Path trust, char[] password)
      throws GeneralSecurityException, IOException {
    var keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
    keys.init(store(identity, password), password);
    var peers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
    KeyStore trusted = store(trust, password);
    peers.init(trusted);
    Set<String> pins = new HashSet<>();
    for (String alias : Collections.list(trusted.aliases()))
      pins.add(fingerprint((X509Certificate) trusted.getCertificate(alias)));
    var manager =
        Arrays.stream(peers.getTrustManagers())
            .filter(X509ExtendedTrustManager.class::isInstance)
            .map(X509ExtendedTrustManager.class::cast)
            .findFirst()
            .orElseThrow(
                () -> new KeyStoreException("An extended JSSE trust manager is required."));
    SSLContext context = SSLContext.getInstance("TLSv1.3");
    context.init(
        keys.getKeyManagers(),
        new TrustManager[] {new LeafPinnedTrustManager(manager, pins)},
        new SecureRandom());
    return context;
  }

  /**
   * Computes a stable public leaf identity after TLS authentication.
   *
   * @param certificate authenticated leaf
   * @return lowercase SHA-256 of DER
   * @throws GeneralSecurityException if encoding/digest is unavailable
   */
  public static String fingerprint(X509Certificate certificate) throws GeneralSecurityException {
    return HexFormat.of()
        .formatHex(MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded()));
  }

  private static KeyStore store(Path file, char[] password)
      throws GeneralSecurityException, IOException {
    KeyStore store = KeyStore.getInstance("PKCS12");
    try (InputStream input = Files.newInputStream(file)) {
      store.load(input, password);
    }
    if (store.size() == 0)
      throw new KeyStoreException("An empty trust or identity store is not allowed.");
    return store;
  }
}
