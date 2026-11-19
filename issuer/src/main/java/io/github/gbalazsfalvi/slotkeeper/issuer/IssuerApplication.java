package io.github.gbalazsfalvi.slotkeeper.issuer;

import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Independent composition root; never scans or depends on the booking application. */
@SpringBootApplication
public class IssuerApplication {
  /** Creates the issuer composition root. */
  public IssuerApplication() {}

  /**
   * Runs the mTLS-only issuer using its dedicated configuration resource.
   *
   * @param args standard Spring options, no algorithm/policy switches
   */
  public static void main(String[] args) {
    var application = new SpringApplication(IssuerApplication.class);
    application.setDefaultProperties(Map.of("spring.config.name", "issuer"));
    application.run(args);
  }
}
