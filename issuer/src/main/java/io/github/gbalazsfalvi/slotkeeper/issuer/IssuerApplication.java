package io.github.gbalazsfalvi.slotkeeper.issuer;

import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Independent composition root; never scans or depends on the booking application. */
@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class IssuerApplication {
  /** Creates the issuer composition root. */
  public IssuerApplication() {}

  /**
   * Runs the mTLS-only issuer using its dedicated configuration resource.
   *
   * @param args standard Spring options, no algorithm/policy switches
   */
  public static void main(String[] args) {
    if (args.length == 1 && "health".equals(args[0])) {
      System.exit(health());
      return;
    }
    var application = new SpringApplication(IssuerApplication.class);
    application.setDefaultProperties(Map.of("spring.config.name", "issuer"));
    application.run(args);
  }

  private static int health() {
    try {
      var env = System.getenv();
      var context =
          io.github.gbalazsfalvi.slotkeeper.permit.PinnedTls.context(
              java.nio.file.Path.of(env.get("SLOTKEEPER_HEALTH_IDENTITY")),
              java.nio.file.Path.of(env.get("SLOTKEEPER_HEALTH_TRUST")),
              env.get("SLOTKEEPER_TLS_PASSWORD").toCharArray());
      try (var client =
          java.net.http.HttpClient.newBuilder()
              .sslContext(context)
              .connectTimeout(java.time.Duration.ofSeconds(1))
              .build()) {
        var request =
            java.net.http.HttpRequest.newBuilder(
                    java.net.URI.create(
                        "https://localhost:"
                            + Integer.parseInt(env.getOrDefault("PORT", "4194"))
                            + "/health"))
                .timeout(java.time.Duration.ofSeconds(2))
                .GET()
                .build();
        return client
                    .send(request, java.net.http.HttpResponse.BodyHandlers.discarding())
                    .statusCode()
                == 200
            ? 0
            : 1;
      }
    } catch (Exception unavailable) {
      return 1;
    }
  }
}
