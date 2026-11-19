package io.github.gbalazsfalvi.slotkeeper.measurement;

import io.github.gbalazsfalvi.slotkeeper.SlotkeeperApplication;
import io.github.gbalazsfalvi.slotkeeper.admission.*;
import io.github.gbalazsfalvi.slotkeeper.issuer.*;
import io.github.gbalazsfalvi.slotkeeper.permit.*;
import io.github.gbalazsfalvi.slotkeeper.persistence.DemoSeed;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.*;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.boot.SpringApplication;
import org.springframework.context.support.GenericApplicationContext;

/**
 * Fixture-only composition root; neither product executable includes this class or its switches.
 */
public final class ComparisonProcess {
  private ComparisonProcess() {}

  /**
   * Starts one owned receiver or issuer with the same product controls and explicit comparison DI.
   *
   * @param args role, frozen signed arm and private owned control directory
   * @throws Exception if a prerequisite or startup fails
   */
  public static void main(String[] args) throws Exception {
    if (args.length != 3 || !Set.of("issuer", "receiver").contains(args[0]))
      throw new IllegalArgumentException("Invalid fixture role.");
    var arm = ComparisonArm.valueOf(args[1]);
    if (!arm.signed()) throw new IllegalArgumentException("Use the preserved executable for v1.");
    Path control = Path.of(args[2]).toRealPath();
    if (!Files.readString(control.resolve("owner.marker"))
        .equals("slotkeeper-comparison-process.v1"))
      throw new IllegalArgumentException("Missing owned fixture marker.");
    var metrics = new StageRecorder();
    var fence = new ServerWorkFence(System.getenv("SLOTKEEPER_FIXTURE_EPOCH"));
    var application =
        new SpringApplication(
            args[0].equals("issuer") ? IssuerApplication.class : SlotkeeperApplication.class);
    if (args[0].equals("issuer")) {
      // The shared fixture classpath contains receiver-only security/session dependencies. The
      // packaged issuer never has them. These exclusions reproduce that issuer classpath boundary.
      application.setDefaultProperties(
          Map.of(
              "spring.config.name",
              "issuer",
              "spring.autoconfigure.exclude",
              String.join(
                  ",",
                  "org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration",
                  "org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration",
                  "org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration",
                  "org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterAutoConfiguration",
                  "org.springframework.boot.security.autoconfigure.actuate.web.servlet.ManagementWebSecurityAutoConfiguration",
                  "org.springframework.boot.session.autoconfigure.SessionAutoConfiguration",
                  "org.springframework.boot.session.jdbc.autoconfigure.JdbcSessionAutoConfiguration")));
    }
    application.addInitializers(
        context -> {
          var registry = (GenericApplicationContext) context;
          registry.registerBean("fixtureTelemetry", AdmissionTelemetry.class, () -> metrics);
          registry.registerBean(
              "fixtureWorkFilter",
              org.springframework.boot.web.servlet.FilterRegistrationBean.class,
              () -> {
                var registration =
                    new org.springframework.boot.web.servlet.FilterRegistrationBean<>(
                        new FixtureWorkFilter(fence));
                registration.setOrder(Integer.MIN_VALUE);
                // Current product handlers are synchronous; future async handlers need their own
                // fence.
                registration.setAsyncSupported(false);
                return registration;
              });
          if (args[0].equals("issuer")) {
            registry.registerBean("fixturePrimitive", PermitSignatures.class, arm::primitive);
            registry.registerBean(
                "fixtureBudget",
                ApprovalBudget.class,
                () -> arm.budget() ? ApprovalBudget.standard() : count -> true);
          } else
            registry.registerBean(
                "fixtureAdmission",
                PermitAdmission.class,
                () -> {
                  try {
                    var env = context.getEnvironment();
                    var primitive = arm.primitive();
                    byte[] publicBytes =
                        Files.readAllBytes(
                            Path.of(env.getRequiredProperty("slotkeeper.admission.public-key")));
                    PublicKey key =
                        primitive instanceof MlDsa65Signatures ml
                            ? ml.readPublicKey(publicBytes)
                            : KeyFactory.getInstance("Ed25519")
                                .generatePublic(new X509EncodedKeySpec(publicBytes));
                    return new PermitAdmission(
                        new IssuerClient(
                            new EpochHttpClient(
                                context.getBean(HttpClient.class), ServerWorkFence::requestEpoch),
                            URI.create(env.getRequiredProperty("slotkeeper.admission.endpoint"))),
                        new PermitCodec(
                            primitive,
                            env.getRequiredProperty("slotkeeper.admission.issuer"),
                            env.getRequiredProperty("slotkeeper.admission.audience")),
                        Map.of(env.getRequiredProperty("slotkeeper.admission.key-id"), key),
                        new WorkspaceCapacity(Set.of(DemoSeed.id("harbor"), DemoSeed.id("studio"))),
                        metrics);
                  } catch (Exception unavailable) {
                    throw new IllegalStateException(
                        "Fixture verifier construction failed.", unavailable);
                  }
                });
        });
    var context = application.run();
    var monitor =
        Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("fixture-observation", 0).factory());
    monitor.scheduleWithFixedDelay(
        new FixtureControl(control, fence, metrics), 0, 25, TimeUnit.MILLISECONDS);
    Runtime.getRuntime()
        .addShutdownHook(
            new Thread(
                () -> {
                  monitor.shutdownNow();
                  context.close();
                },
                "fixture-owned-shutdown"));
    new CountDownLatch(1).await();
  }
}
