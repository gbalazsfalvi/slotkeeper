package io.github.gbalazsfalvi.slotkeeper.measurement;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;

/** Counts the real synchronous mutation handler, rather than a canceled caller's future. */
final class FixtureWorkFilter implements Filter {
  private final ServerWorkFence fence;

  FixtureWorkFilter(ServerWorkFence fence) {
    this.fence = fence;
  }

  @Override
  public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
      throws IOException, ServletException {
    var http = (HttpServletRequest) request;
    if (http.getMethod().equals("GET")
        || http.getMethod().equals("HEAD")
        || http.getMethod().equals("OPTIONS")) {
      chain.doFilter(request, response);
      return;
    }
    var admission = fence.enter(http.getHeader(ServerWorkFence.HEADER));
    if (admission.isEmpty()) {
      var rejected = (HttpServletResponse) response;
      rejected.setStatus(503);
      rejected.setContentType("application/problem+json");
      rejected.getWriter().write("{\"code\":\"SERVICE_UNAVAILABLE\"}");
      return;
    }
    var requestWork = admission.orElseThrow();
    try {
      chain.doFilter(request, response);
    } finally {
      requestWork.close();
    }
  }
}
