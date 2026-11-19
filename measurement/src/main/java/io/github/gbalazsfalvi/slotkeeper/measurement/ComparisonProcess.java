package io.github.gbalazsfalvi.slotkeeper.measurement;

import io.github.gbalazsfalvi.slotkeeper.SlotkeeperApplication;
import io.github.gbalazsfalvi.slotkeeper.admission.*;
import io.github.gbalazsfalvi.slotkeeper.issuer.*;
import io.github.gbalazsfalvi.slotkeeper.permit.*;
import io.github.gbalazsfalvi.slotkeeper.persistence.DemoSeed;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.boot.SpringApplication;
import org.springframework.context.support.GenericApplicationContext;
import tools.jackson.databind.json.JsonMapper;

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
                            context.getBean(HttpClient.class),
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
    var last = new java.util.concurrent.atomic.AtomicReference<String>("");
    monitor.scheduleWithFixedDelay(
        () -> {
          try {
            Path request = control.resolve("snapshot.request");
            if (!Files.isRegularFile(request) || Files.size(request) > 64) return;
            String id = Files.readString(request, StandardCharsets.US_ASCII);
            if (!id.matches("[0-9a-f-]{36}") || id.equals(last.get())) return;
            Path temporary = control.resolve(id + ".tmp"), output = control.resolve(id + ".json");
            Files.writeString(
                temporary,
                JsonMapper.builder()
                    .build()
                    .writeValueAsString(
                        Map.of("stages", metrics.snapshot(), "permitSizes", metrics.sizes())),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW);
            Files.move(temporary, output, StandardCopyOption.ATOMIC_MOVE);
            last.set(id);
          } catch (Exception unavailable) {
            /* Missing snapshot remains an explicit harness failure. */
          }
        },
        0,
        25,
        TimeUnit.MILLISECONDS);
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
