package io.github.gbalazsfalvi.slotkeeper.issuer;

import io.github.gbalazsfalvi.slotkeeper.permit.PinnedTls;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.*;
import java.security.GeneralSecurityException;
import java.security.cert.X509Certificate;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Authenticates exact TLS peers before bounded body reads or any ledger/crypto admission. */
@Component
public final class CallerPinFilter extends OncePerRequestFilter {
  private final Set<String> receivers;
  private final String healthPin;

  /**
   * Loads fixed caller pins, not request headers or user-controlled key URLs.
   *
   * @param env trusted process configuration
   */
  public CallerPinFilter(Environment env) {
    receivers =
        Set.copyOf(
            Arrays.asList(
                env.getRequiredProperty("slotkeeper.admission.receiver-pins").split(",")));
    healthPin = env.getRequiredProperty("slotkeeper.admission.health-pin");
    if (receivers.size() != 2
        || receivers.stream().anyMatch(pin -> !pin.matches("[0-9a-f]{64}"))
        || !healthPin.matches("[0-9a-f]{64}"))
      throw new IllegalArgumentException("Exact service leaf pins are required.");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String pin = "";
    try {
      Object peers = request.getAttribute("jakarta.servlet.request.X509Certificate");
      if (request.isSecure()
          && peers instanceof X509Certificate[] certificates
          && certificates.length > 0) pin = PinnedTls.fingerprint(certificates[0]);
    } catch (GeneralSecurityException invalid) {
      pin = "";
    }
    boolean health = request.getRequestURI().equals("/health") && request.getMethod().equals("GET");
    boolean issue =
        request.getRequestURI().equals("/v1/hold-permits") && request.getMethod().equals("POST");
    if (!receivers.contains(pin) && !(health && healthPin.equals(pin))) {
      deny(response, 403);
      return;
    }
    if (!health && !issue) {
      deny(response, 404);
      return;
    }
    if (!issue) {
      chain.doFilter(request, response);
      return;
    }
    if (request.getContentLengthLong() > 2048) {
      deny(response, 413);
      return;
    }
    byte[] body = request.getInputStream().readNBytes(2049);
    if (body.length > 2048) {
      deny(response, 413);
      return;
    }
    chain.doFilter(
        new HttpServletRequestWrapper(request) {
          @Override
          public ServletInputStream getInputStream() {
            var input = new ByteArrayInputStream(body);
            return new ServletInputStream() {
              @Override
              public int read() {
                return input.read();
              }

              @Override
              public boolean isFinished() {
                return input.available() == 0;
              }

              @Override
              public boolean isReady() {
                return true;
              }

              @Override
              public void setReadListener(ReadListener listener) {
                throw new UnsupportedOperationException("Synchronous bounded service body.");
              }
            };
          }
        },
        response);
  }

  private static void deny(HttpServletResponse response, int status) throws IOException {
    response.setStatus(status);
    response.setContentType("application/problem+json");
    response.setHeader("Cache-Control", "no-store");
    response.getWriter().write("{\"code\":\"ADMISSION_REJECTED\"}");
  }
}
