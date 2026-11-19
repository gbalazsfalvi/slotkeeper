package io.github.gbalazsfalvi.slotkeeper.issuer;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** Small authenticated service API; errors contain only stable codes and bounded retry hints. */
@RestController
@RestControllerAdvice
public final class IssuerController {
  private final GrantIssuer issuer;

  /**
   * Wires the durable signing use case.
   *
   * @param issuer fixed authority
   */
  public IssuerController(GrantIssuer issuer) {
    this.issuer = issuer;
  }

  /**
   * Issues authority only after the caller pin filter has authenticated the receiver.
   *
   * @param request trusted typed intent
   * @return compact JWS, never cached
   */
  @PostMapping(
      path = "/v1/hold-permits",
      consumes = "application/json",
      produces = "application/jose")
  public ResponseEntity<String> issue(@RequestBody GrantRequest request) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(issuer.issue(request));
  }

  /**
   * Checks process liveness through authenticated TLS; no database or key details are exposed.
   *
   * @return fixed status
   */
  @GetMapping("/health")
  public Map<String, String> health() {
    return Map.of("status", "UP");
  }

  /**
   * Emits safe errors without request, certificate, exception or SQL content.
   *
   * @param failure observed failure
   * @return stable safe problem
   */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<Map<String, Object>> failure(Exception failure) {
    if (failure instanceof ApprovalLimit limit)
      return ResponseEntity.status(429)
          .contentType(MediaType.APPLICATION_PROBLEM_JSON)
          .header("Retry-After", Integer.toString(limit.retryAfter()))
          .cacheControl(CacheControl.noStore())
          .body(Map.of("code", "ADMISSION_LIMITED", "retryAfter", limit.retryAfter()));
    ProblemCode code =
        failure instanceof RuleViolation rule
            ? rule.code()
            : failure instanceof IllegalArgumentException
                    || failure
                        instanceof
                        org.springframework.http.converter.HttpMessageNotReadableException
                ? ProblemCode.VALIDATION_ERROR
                : ProblemCode.SERVICE_UNAVAILABLE;
    int status =
        switch (code) {
          case ADMISSION_REJECTED -> 403;
          case ADMISSION_EXPIRED, IDEMPOTENCY_CONFLICT -> 409;
          case VALIDATION_ERROR -> 400;
          default -> 503;
        };
    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .cacheControl(CacheControl.noStore())
        .body(Map.of("code", code.name()));
  }
}
