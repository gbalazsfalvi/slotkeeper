package io.github.gbalazsfalvi.slotkeeper.intelligence;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** One series per receiver, without URL, user or workspace labels. */
@Component
@ConditionalOnProperty(name = "slotkeeper.analytics.mode", havingValue = "api")
final class ApiLatency extends OncePerRequestFilter {
  private final Telemetry telemetry;
  private final Telemetry.Samples holds = new Telemetry.Samples(1024);

  ApiLatency(HikariDataSource source) {
    telemetry = new Telemetry(source);
    telemetry.timings("hold", holds);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (!"POST".equals(request.getMethod()) || !request.getRequestURI().endsWith("/holds")) {
      chain.doFilter(request, response);
      return;
    }
    long start = System.nanoTime();
    try {
      chain.doFilter(request, response);
    } finally {
      holds.record((System.nanoTime() - start) / 1e6);
    }
  }

  @PreDestroy
  void close() {
    telemetry.close();
  }
}
