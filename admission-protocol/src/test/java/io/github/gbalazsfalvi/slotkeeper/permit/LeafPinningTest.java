package io.github.gbalazsfalvi.slotkeeper.permit;

import static org.junit.jupiter.api.Assertions.*;

import java.net.Socket;
import java.nio.file.*;
import java.security.KeyStore;
import java.security.cert.*;
import java.util.Set;
import javax.net.ssl.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Trusting a certificate as an anchor is insufficient: the peer leaf must match exactly. */
class LeafPinningTest {
  @TempDir Path files;

  @Test
  void everyJsseEntryPointRequiresTheExactLeafEvenWhenChainValidationAccepts() throws Exception {
    char[] password = "synthetic-pinning-fixture".toCharArray();
    LocalMaterial.initialize(files, password);
    KeyStore store = KeyStore.getInstance("PKCS12");
    try (var input = Files.newInputStream(files.resolve("issuer/trust.p12"))) {
      store.load(input, password);
    }
    X509Certificate one = (X509Certificate) store.getCertificate("receiver1"),
        other = (X509Certificate) store.getCertificate("receiver2");
    var manager =
        new LeafPinnedTrustManager(new AcceptingChainFixture(), Set.of(PinnedTls.fingerprint(one)));
    var accepted = new X509Certificate[] {one};
    var denied = new X509Certificate[] {other};
    manager.checkServerTrusted(accepted, "EC");
    manager.checkClientTrusted(accepted, "EC");
    manager.checkServerTrusted(accepted, "EC", (Socket) null);
    manager.checkClientTrusted(accepted, "EC", (Socket) null);
    manager.checkServerTrusted(accepted, "EC", (SSLEngine) null);
    manager.checkClientTrusted(accepted, "EC", (SSLEngine) null);
    assertThrows(CertificateException.class, () -> manager.checkServerTrusted(denied, "EC"));
    assertThrows(CertificateException.class, () -> manager.checkClientTrusted(denied, "EC"));
    assertThrows(
        CertificateException.class, () -> manager.checkServerTrusted(denied, "EC", (Socket) null));
    assertThrows(
        CertificateException.class, () -> manager.checkClientTrusted(denied, "EC", (Socket) null));
    assertThrows(
        CertificateException.class,
        () -> manager.checkServerTrusted(denied, "EC", (SSLEngine) null));
    assertThrows(
        CertificateException.class,
        () -> manager.checkClientTrusted(denied, "EC", (SSLEngine) null));
    assertThrows(
        CertificateException.class, () -> manager.checkServerTrusted(new X509Certificate[0], "EC"));
  }

  private static final class AcceptingChainFixture extends X509ExtendedTrustManager {
    @Override
    public X509Certificate[] getAcceptedIssuers() {
      return new X509Certificate[0];
    }

    @Override
    public void checkClientTrusted(X509Certificate[] c, String a) {}

    @Override
    public void checkServerTrusted(X509Certificate[] c, String a) {}

    @Override
    public void checkClientTrusted(X509Certificate[] c, String a, Socket s) {}

    @Override
    public void checkServerTrusted(X509Certificate[] c, String a, Socket s) {}

    @Override
    public void checkClientTrusted(X509Certificate[] c, String a, SSLEngine e) {}

    @Override
    public void checkServerTrusted(X509Certificate[] c, String a, SSLEngine e) {}
  }
}
