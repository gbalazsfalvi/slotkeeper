package io.github.gbalazsfalvi.slotkeeper.permit;

import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.cert.*;
import java.util.Set;
import javax.net.ssl.*;

/**
 * JSSE's normal validation and endpoint checks remain intact; exact leaf equality is additional.
 */
final class LeafPinnedTrustManager extends X509ExtendedTrustManager {
  private final X509ExtendedTrustManager delegate;
  private final Set<String> pins;

  LeafPinnedTrustManager(X509ExtendedTrustManager delegate, Set<String> pins) {
    this.delegate = delegate;
    this.pins = Set.copyOf(pins);
  }

  private void pin(X509Certificate[] chain) throws CertificateException {
    try {
      if (chain == null || chain.length == 0 || !pins.contains(PinnedTls.fingerprint(chain[0])))
        throw new CertificateException("The authenticated leaf is not a pinned peer.");
    } catch (GeneralSecurityException invalid) {
      throw new CertificateException("The authenticated leaf is not a pinned peer.");
    }
  }

  @Override
  public X509Certificate[] getAcceptedIssuers() {
    return delegate.getAcceptedIssuers();
  }

  @Override
  public void checkClientTrusted(X509Certificate[] chain, String auth) throws CertificateException {
    delegate.checkClientTrusted(chain, auth);
    pin(chain);
  }

  @Override
  public void checkServerTrusted(X509Certificate[] chain, String auth) throws CertificateException {
    delegate.checkServerTrusted(chain, auth);
    pin(chain);
  }

  @Override
  public void checkClientTrusted(X509Certificate[] chain, String auth, Socket socket)
      throws CertificateException {
    delegate.checkClientTrusted(chain, auth, socket);
    pin(chain);
  }

  @Override
  public void checkServerTrusted(X509Certificate[] chain, String auth, Socket socket)
      throws CertificateException {
    delegate.checkServerTrusted(chain, auth, socket);
    pin(chain);
  }

  @Override
  public void checkClientTrusted(X509Certificate[] chain, String auth, SSLEngine engine)
      throws CertificateException {
    delegate.checkClientTrusted(chain, auth, engine);
    pin(chain);
  }

  @Override
  public void checkServerTrusted(X509Certificate[] chain, String auth, SSLEngine engine)
      throws CertificateException {
    delegate.checkServerTrusted(chain, auth, engine);
    pin(chain);
  }
}
