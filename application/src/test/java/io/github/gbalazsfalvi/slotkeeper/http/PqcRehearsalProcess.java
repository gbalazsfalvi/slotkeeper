package io.github.gbalazsfalvi.slotkeeper.http;

import io.github.gbalazsfalvi.slotkeeper.admission.IssuerClient;
import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.permit.PinnedTls;
import io.github.gbalazsfalvi.slotkeeper.persistence.DemoSeed;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import tools.jackson.databind.json.JsonMapper;

/** Test-only ownership, private IPC and sanitized observations for independently spawned JVMs. */
final class PqcRehearsalProcess {
  static final JsonMapper JSON = JsonMapper.builder().build();

  private PqcRehearsalProcess() {}

  static Process startContention(
      int worker, Path directory, TestIssuer issuer, Instant slot, String jdbc, boolean replay)
      throws Exception {
    var builder = builder(directory, "contention", Integer.toString(worker), directory.toString());
    var env = builder.environment();
    env.put("SK_PQC_DB_URL", jdbc);
    env.put("SK_PQC_DB_PASSWORD", "local-http-test-only");
    env.put("SK_PQC_SLOT", slot.toString());
    env.put("SK_PQC_WORKLOAD", replay ? "replay" : "distinct");
    env.put("SK_PQC_MATERIAL", issuer.material.toString());
    env.put("SK_PQC_STORE_PASSWORD", issuer.password);
    env.put("SK_PQC_ISSUER_PORT", Integer.toString(issuer.port));
    env.put("SK_PQC_KEY_ID", issuer.keyId);
    return builder
        .redirectOutput(directory.resolve("worker-" + worker + "-private.log").toFile())
        .redirectErrorStream(true)
        .start();
  }

  private static ProcessBuilder builder(Path directory, String... args) throws IOException {
    Files.createDirectories(directory);
    Path argumentFile = directory.resolve("java-" + UUID.randomUUID() + ".args");
    String classpath = System.getProperty("slotkeeper.test.classpath");
    Files.writeString(
        argumentFile,
        "-Xmx256m\n-cp\n\""
            + classpath.replace("\\", "\\\\")
            + "\"\n"
            + PqcReceiverWorker.class.getName()
            + "\n",
        StandardCharsets.UTF_8);
    var command =
        new ArrayList<String>(
            List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "@" + argumentFile));
    command.addAll(List.of(args));
    return new ProcessBuilder(command);
  }

  static void awaitFiles(Path directory, List<String> names, List<Process> processes, int seconds)
      throws Exception {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
    while (names.stream().anyMatch(name -> !Files.isRegularFile(directory.resolve(name)))) {
      if (processes.stream().anyMatch(process -> !process.isAlive()))
        throw new IllegalStateException(
            "An owned receiver exited; inspect its retained private synthetic log.");
      if (System.nanoTime() > deadline)
        throw new IllegalStateException("Owned receiver readiness timed out.");
      Thread.sleep(10);
    }
  }

  static HttpClient transport(TestIssuer issuer, String identity) throws Exception {
    return HttpClient.newBuilder()
        .sslContext(
            PinnedTls.context(
                issuer.material.resolve(identity + "/identity.p12"),
                issuer.material.resolve(identity + "/trust.p12"),
                issuer.password.toCharArray()))
        .connectTimeout(Duration.ofSeconds(1))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build();
  }

  static String issue(TestIssuer issuer, HoldIntent intent) throws Exception {
    try (var client = transport(issuer, "receiver1")) {
      return new IssuerClient(
              client, URI.create("https://localhost:" + issuer.port + "/v1/hold-permits"))
          .issue(intent);
    }
  }

  static void warmIssuer(TestIssuer issuer, Instant slot) throws Exception {
    var intent =
        HoldIntent.of(
            new Actor(DemoSeed.id("alex")),
            DemoSeed.id("harbor"),
            DemoSeed.id("harbor-oak"),
            slot,
            "separate-contention-warmup");
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
    while (true) {
      try {
        issue(issuer, intent);
        return;
      } catch (RuleViolation unavailable) {
        if (unavailable.code() != ProblemCode.SERVICE_UNAVAILABLE || System.nanoTime() > deadline)
          throw unavailable;
        Thread.sleep(25);
      }
    }
  }

  static List<TrustWorker> startTrustPair(Path directory, TestIssuer issuer) throws Exception {
    var workers = new ArrayList<TrustWorker>();
    try {
      for (int i = 0; i < 2; i++) {
        var builder =
            builder(
                directory,
                "trust",
                issuer.material.resolve("receiver" + (i + 1) + "/signing.pub").toString(),
                issuer.keyId);
        Process process =
            builder
                .redirectError(directory.resolve("trust-" + i + "-private.log").toFile())
                .start();
        var worker = new TrustWorker(process);
        workers.add(worker);
        if (!"READY".equals(worker.read()))
          throw new IllegalStateException("Fixed-trust receiver failed readiness.");
      }
      return List.copyOf(workers);
    } catch (Exception failure) {
      for (var worker : workers) worker.close();
      throw failure;
    }
  }

  static void record(String name, Map<String, ? extends Number> observations) throws IOException {
    Path root = Path.of(System.getProperty("user.dir")).toAbsolutePath().getParent();
    Path output =
        Path.of(
                System.getenv()
                    .getOrDefault(
                        "SLOTKEEPER_PQC_SECURITY_OUTPUT",
                        root.resolve("application/build/evidence/pqc").toString()))
            .toAbsolutePath()
            .normalize();
    if (!output.startsWith(root)
        || !(output.startsWith(root.resolve(".local"))
            || output.startsWith(root.resolve("artifacts"))
            || output.startsWith(root.resolve("application/build"))))
      throw new IOException("Evidence must stay in an owned project output directory.");
    Files.createDirectories(output);
    var report =
        Map.of(
            "schema",
            "slotkeeper.process-observation.v1",
            "runId",
            System.getenv().getOrDefault("SLOTKEEPER_PQC_RUN_ID", "unrecorded"),
            "sourceSha256",
            System.getenv().getOrDefault("SLOTKEEPER_PQC_SOURCE_SHA256", "unrecorded"),
            "observations",
            new TreeMap<>(observations));
    Path temporary = output.resolve(name + "-" + UUID.randomUUID() + ".tmp");
    Files.writeString(temporary, JSON.writerWithDefaultPrettyPrinter().writeValueAsString(report));
    Files.move(
        temporary,
        output.resolve(name + ".json"),
        StandardCopyOption.REPLACE_EXISTING,
        StandardCopyOption.ATOMIC_MOVE);
  }

  static void stop(List<Process> processes) throws InterruptedException {
    for (Process process : processes) {
      if (process.isAlive()) process.destroyForcibly();
      process.waitFor(5, TimeUnit.SECONDS);
    }
  }

  static final class TrustWorker implements AutoCloseable {
    private final Process process;
    private final BufferedWriter input;
    private final BufferedReader output;
    private final ExecutorService reader = Executors.newSingleThreadExecutor();

    TrustWorker(Process process) {
      this.process = process;
      input = process.outputWriter(StandardCharsets.UTF_8);
      output = process.inputReader(StandardCharsets.UTF_8);
    }

    String read() throws Exception {
      return reader.submit(output::readLine).get(8, TimeUnit.SECONDS);
    }

    boolean verify(String grant, HoldIntent expected) throws Exception {
      input.write(JSON.writeValueAsString(Map.of("envelope", grant, "expected", expected)));
      input.newLine();
      input.flush();
      String result = read();
      if (!List.of("ACCEPT", "REJECT").contains(result))
        throw new IllegalStateException("Unexpected fixed-trust worker observation.");
      return result.equals("ACCEPT");
    }

    boolean alive() {
      return process.isAlive();
    }

    @Override
    public void close() {
      try {
        input.close();
        if (!process.waitFor(3, TimeUnit.SECONDS)) process.destroyForcibly();
        process.waitFor(3, TimeUnit.SECONDS);
      } catch (IOException | InterruptedException unavailable) {
        process.destroyForcibly();
        if (unavailable instanceof InterruptedException) Thread.currentThread().interrupt();
      }
      reader.shutdownNow();
    }
  }
}
