package io.github.gbalazsfalvi.slotkeeper.measurement;

import io.github.gbalazsfalvi.slotkeeper.permit.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import tools.jackson.databind.json.JsonMapper;

/**
 * Owns isolated native processes and one disposable database; it never touches a Compose runtime.
 */
final class MeasurementFixture implements AutoCloseable {
  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final String STORE_PASSWORD = "synthetic-measurement-tls-only";
  private final Path root, directory, material;
  private final ComparisonArm arm;
  private FixtureDatabase database;
  private EncryptedByteMeter meter;
  private final List<Child> children = new ArrayList<>();
  private final java.util.concurrent.atomic.AtomicBoolean closed =
      new java.util.concurrent.atomic.AtomicBoolean();
  private final Thread shutdown = new Thread(this::close, "owned-comparison-shutdown");
  private final List<Integer> receiverPorts = new ArrayList<>();
  private final List<BrowserActor> actors = new ArrayList<>();
  private final java.util.concurrent.atomic.AtomicReference<String> epoch =
      new java.util.concurrent.atomic.AtomicReference<>(UUID.randomUUID().toString());
  private volatile boolean frozen;
  private boolean poisoned;
  private int acknowledgements;
  private final HttpClient browser =
      new EpochHttpClient(
          HttpClient.newBuilder()
              .connectTimeout(Duration.ofSeconds(1))
              .version(HttpClient.Version.HTTP_1_1)
              .build(),
          () -> {
            if (frozen) throw new IllegalStateException("The dataset is frozen.");
            return epoch.get();
          });

  MeasurementFixture(Path root, Path directory, ComparisonArm arm) throws Exception {
    this.root = root.toRealPath();
    this.directory = directory.toAbsolutePath().normalize();
    this.material = this.directory.resolve("material");
    this.arm = arm;
    if (!this.directory.startsWith(this.root.resolve(".local")) || Files.exists(this.directory))
      throw new IOException("A fresh private owned fixture directory is required.");
    Files.createDirectories(this.directory);
    Runtime.getRuntime().addShutdownHook(shutdown);
    try {
      if (!arm.signed()) {
        Path baseline = this.root.resolve(".local/v1-baseline/application-v1-baseline.jar");
        if (!Files.isRegularFile(baseline)
            || !SourceSnapshot.hash(Files.readAllBytes(baseline))
                .equals(ComparisonPlan.read(root).baselineDigest()))
          throw new IOException("The preserved historical baseline is missing or differs.");
      }
      LocalDocker.requireLocal(this.root);
      database = new FixtureDatabase(arm);
      if (arm.signed()) {
        LocalMaterial.initialize(material, STORE_PASSWORD.toCharArray());
        if (arm.name().startsWith("ED25519")) {
          var pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
          Files.write(material.resolve("issuer/signing.key"), pair.getPrivate().getEncoded());
          for (String identity : List.of("receiver1", "receiver2"))
            Files.write(material.resolve(identity + "/signing.pub"), pair.getPublic().getEncoded());
          // This fixture owns a different primitive; its inventory must still describe real bytes.
          var inventory = new ArrayList<String>();
          for (String line : Files.readAllLines(material.resolve("complete.sha256"))) {
            String[] parts = line.split("  ", 2);
            inventory.add(
                SourceSnapshot.hash(Files.readAllBytes(material.resolve(parts[1])))
                    + "  "
                    + parts[1]);
          }
          Files.write(material.resolve("complete.sha256"), inventory, StandardCharsets.UTF_8);
        }
        int issuerPort = freePort();
        start("issuer", issuerPort, 0);
        waitIssuer(issuerPort);
        meter = new EncryptedByteMeter(issuerPort);
      }
      for (int index = 1; index <= 2; index++) {
        int port = freePort();
        start("receiver" + index, port, index);
        receiverPorts.add(port);
        waitReceiver(port, children.getLast().instance, children.getLast().process);
      }
    } catch (Exception failed) {
      close();
      throw failed;
    }
  }

  ComparisonArm arm() {
    return arm;
  }

  FixtureDatabase database() {
    return database;
  }

  List<BrowserActor> actors() {
    return List.copyOf(actors);
  }

  int browserPort() {
    return receiverPorts.getFirst();
  }

  URI issuerEndpoint() {
    if (meter == null) throw new IllegalStateException("The historical binary has no issuer.");
    return URI.create("https://localhost:" + meter.port() + "/v1/hold-permits");
  }

  void prepare() throws Exception {
    prepare(100);
  }

  synchronized void prepare(int count) throws Exception {
    quiesce();
    actors.clear();
    database.reset(count);
    resume();
    for (int actor = 0; actor < count; actor++)
      actors.add(new BrowserActor(browser, receiverPorts.get(actor % 2), database.session(actor)));
  }

  String epoch() {
    return epoch.get();
  }

  int acknowledgedServices() {
    return acknowledgements;
  }

  /** Close both receivers before draining detached issuer work; stale epochs remain rejected. */
  synchronized void quiesce() throws Exception {
    if (poisoned) throw new UnresolvedServerWork();
    if (frozen) return;
    frozen = true;
    acknowledgements = 0;
    try {
      if (!arm.signed()) {
        // The pinned historical handler is synchronous and has no external issuer. A missing
        // complete response provides no server acknowledgement, even if a later retry succeeds.
        ResponseAcknowledgements.require(actors);
        acknowledgements = 2;
        return;
      }
      for (Child child : children)
        if (!child.role.equals("issuer")) {
          control(child, "FREEZE", epoch.get());
          acknowledgements++;
        }
      for (Child child : children)
        if (child.role.equals("issuer")) {
          control(child, "FREEZE", epoch.get());
          acknowledgements++;
        }
    } catch (Exception incomplete) {
      poisoned = true;
      if (!arm.signed()) close();
      if (incomplete instanceof InterruptedException) Thread.currentThread().interrupt();
      throw new UnresolvedServerWork();
    }
  }

  synchronized void resume() throws Exception {
    if (poisoned || !frozen) throw new UnresolvedServerWork();
    String next = UUID.randomUUID().toString();
    if (arm.signed()) {
      // The issuer must accept the new epoch before a receiver can delegate new work.
      for (Child child : children) if (child.role.equals("issuer")) control(child, "RESUME", next);
      for (Child child : children) if (!child.role.equals("issuer")) control(child, "RESUME", next);
    }
    epoch.set(next);
    frozen = false;
  }

  synchronized void advanceDecisionTo(java.time.Instant target) throws Exception {
    quiesce();
    database.advanceTo(target);
    resume();
  }

  WorkloadIntent intent(int actor, int ordinal, String key) {
    return database.intent(actor, ordinal, key);
  }

  void warm() throws Exception {
    prepare(100);
    for (int index : List.of(0, 1, 50, 51))
      for (int ordinal = 0; ordinal < 2; ordinal++) {
        var intent = intent(index, ordinal, "uniform-warm-" + index + "-" + ordinal);
        var result = actors.get(index).hold(intent, System.nanoTime(), 5000, new Random(7));
        if (!result.successful() || actors.get(index).cancel(intent) != 200)
          throw new IOException("The declared warmup failed.");
      }
  }

  synchronized ObservationSnapshot observations() throws Exception {
    quiesce();
    Map<String, Map<String, StageRecorder.StageValue>> stages =
        arm.signed() ? new TreeMap<>() : null;
    Map<String, StageRecorder.PermitSizes> sizes = arm.signed() ? new TreeMap<>() : null;
    var cpu = new TreeMap<String, Long>();
    for (Child child : children) {
      cpu.put(
          child.role, child.process.info().totalCpuDuration().map(Duration::toNanos).orElse(null));
      if (!arm.signed()) continue;
      var snapshot = control(child, "SNAPSHOT", epoch.get());
      if (!snapshot
          .stages()
          .keySet()
          .equals(Set.of("LEDGER", "SIGN", "ISSUER_CALL", "VERIFY", "BOOKING")))
        throw new IOException("Unknown stage observations.");
      stages.put(child.role, snapshot.stages());
      sizes.put(child.role, snapshot.permitSizes());
    }
    long sent = actors.stream().mapToLong(BrowserActor::sentEntityBytes).sum(),
        received = actors.stream().mapToLong(BrowserActor::receivedEntityBytes).sum();
    return new ObservationSnapshot(
        stages,
        sizes,
        Collections.unmodifiableMap(cpu),
        meter == null ? null : meter.snapshot(),
        sent,
        received,
        new Boundary(
            arm.signed() ? "SERVER_FENCE" : "SYNCHRONOUS_RESPONSE_ACK", 2, arm.signed() ? 1 : 0));
  }

  private FixtureControl.Reply control(Child child, String operation, String generation)
      throws Exception {
    String id = UUID.randomUUID().toString();
    Path temporary = child.control.resolve(id + ".command.tmp"),
        request = child.control.resolve(id + ".request");
    Files.writeString(
        temporary,
        JSON.writeValueAsString(new FixtureControl.Command(id, operation, generation)),
        StandardCharsets.UTF_8,
        StandardOpenOption.CREATE_NEW);
    Files.move(temporary, request, StandardCopyOption.ATOMIC_MOVE);
    Path response = child.control.resolve(id + ".json");
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
    while (!Files.isRegularFile(response)) {
      if (!child.process.isAlive() || System.nanoTime() > deadline)
        throw new UnresolvedServerWork();
      Thread.sleep(10);
    }
    if (Files.size(response) > 32768) throw new UnresolvedServerWork();
    var reply = JSON.readValue(Files.readAllBytes(response), FixtureControl.Reply.class);
    if (!reply.id().equals(id)
        || !reply.success()
        || !reply.epoch().equals(generation)
        || reply.active() != 0
        || reply.frozen() != !operation.equals("RESUME")) throw new UnresolvedServerWork();
    return reply;
  }

  private void start(String role, int port, int identity) throws Exception {
    Path control = directory.resolve(role);
    Files.createDirectories(control);
    Files.writeString(control.resolve("owner.marker"), "slotkeeper-comparison-process.v1");
    UUID instance = UUID.randomUUID();
    var command =
        new ArrayList<String>(List.of("-Xms64m", "-Xmx256m", "-XX:ActiveProcessorCount=2"));
    if (arm.signed())
      command.addAll(
          List.of(
              "-cp",
              System.getProperty(
                  "slotkeeper.fixture.classpath", System.getProperty("java.class.path")),
              ComparisonProcess.class.getName(),
              role.equals("issuer") ? "issuer" : "receiver",
              arm.name(),
              control.toString()));
    else
      command.addAll(
          List.of(
              "-jar", root.resolve(".local/v1-baseline/application-v1-baseline.jar").toString()));
    // The fixture process accepts normal Spring configuration via environment; no secret appears in
    // argv.
    Path arguments = control.resolve("java.args");
    var lines = new ArrayList<String>();
    for (String arg : command)
      lines.add("\"" + arg.replace("\\", "\\\\").replace("\"", "\\\"") + "\"");
    Files.write(arguments, lines, StandardCharsets.UTF_8);
    var builder =
        new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(), "@" + arguments)
            .directory(root.toFile())
            .redirectErrorStream(true)
            .redirectOutput(control.resolve("process-private.log").toFile());
    var env = builder.environment();
    env.keySet().removeIf(key -> key.startsWith("SLOTKEEPER_") || key.startsWith("SPRING_"));
    env.put("PORT", Integer.toString(port));
    env.put("SERVER_ADDRESS", "127.0.0.1");
    env.put("SLOTKEEPER_DB_URL", database.jdbc());
    env.put("SLOTKEEPER_INSTANCE_ID", instance.toString());
    env.put("SLOTKEEPER_MAINTENANCE_ENABLED", "false");
    env.put("SLOTKEEPER_FIXTURE_EPOCH", epoch.get());
    if (role.equals("issuer")) {
      var pins = LocalMaterial.pins(material, STORE_PASSWORD.toCharArray());
      env.put("SLOTKEEPER_ISSUER_PASSWORD", FixtureDatabase.ISSUER_PASSWORD);
      env.put("SLOTKEEPER_SIGNING_KEY", material.resolve("issuer/signing.key").toString());
      env.put("SLOTKEEPER_TLS_IDENTITY", material.resolve("issuer/identity.p12").toString());
      env.put("SLOTKEEPER_TLS_TRUST", material.resolve("issuer/trust.p12").toString());
      env.put("SLOTKEEPER_RECEIVER_PINS", pins.get("receiver1") + "," + pins.get("receiver2"));
      env.put("SLOTKEEPER_HEALTH_PIN", pins.get("health"));
      env.put("SLOTKEEPER_ISSUER_MAINTENANCE_ENABLED", "false");
    } else {
      env.put("SLOTKEEPER_DB_PASSWORD", FixtureDatabase.APP_PASSWORD);
      if (arm.signed()) {
        String name = "receiver" + identity;
        env.put(
            "SLOTKEEPER_ISSUER_ENDPOINT", "https://localhost:" + meter.port() + "/v1/hold-permits");
        env.put(
            "SLOTKEEPER_SIGNING_PUBLIC_KEY", material.resolve(name + "/signing.pub").toString());
        env.put("SLOTKEEPER_TLS_IDENTITY", material.resolve(name + "/identity.p12").toString());
        env.put("SLOTKEEPER_TLS_TRUST", material.resolve(name + "/trust.p12").toString());
      }
    }
    if (arm.signed()) {
      env.put("SLOTKEEPER_TLS_PASSWORD", STORE_PASSWORD);
      env.put(
          "SLOTKEEPER_ADMISSION_WORKSPACES",
          io.github.gbalazsfalvi.slotkeeper.persistence.DemoSeed.id("harbor")
              + ","
              + io.github.gbalazsfalvi.slotkeeper.persistence.DemoSeed.id("studio"));
    }
    Process process = builder.start();
    children.add(new Child(role, process, control, instance));
  }

  private void waitIssuer(int port) throws Exception {
    try (var http =
        HttpClient.newBuilder()
            .sslContext(
                PinnedTls.context(
                    material.resolve("health/identity.p12"),
                    material.resolve("health/trust.p12"),
                    STORE_PASSWORD.toCharArray()))
            .connectTimeout(Duration.ofSeconds(1))
            .build()) {
      long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
      while (true) {
        if (!children.getFirst().process.isAlive())
          throw new IOException("Fixture issuer exited; inspect its retained private log.");
        try {
          if (http.send(
                      HttpRequest.newBuilder(URI.create("https://localhost:" + port + "/health"))
                          .timeout(Duration.ofSeconds(1))
                          .GET()
                          .build(),
                      HttpResponse.BodyHandlers.discarding())
                  .statusCode()
              == 200) return;
        } catch (IOException unavailable) {
          /* Bounded readiness, never assumed. */
        }
        if (System.nanoTime() > deadline) throw new IOException("Issuer readiness timed out.");
        Thread.sleep(50);
      }
    }
  }

  private void waitReceiver(int port, UUID expected, Process process) throws Exception {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
    while (true) {
      if (!process.isAlive())
        throw new IOException("Fixture receiver exited; inspect its retained private log.");
      try {
        var response =
            browser.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/instance"))
                    .timeout(Duration.ofSeconds(1))
                    .GET()
                    .build(),
                HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 200) {
          var node = JSON.readTree(response.body());
          if (!node.path("project").asString().equals("Slotkeeper")
              || !node.path("instanceId").asString().equals(expected.toString()))
            throw new IOException("Owned receiver identity differs.");
          return;
        }
      } catch (java.net.ConnectException | java.net.http.HttpTimeoutException unavailable) {
        /* Bounded owned readiness. */
      }
      if (System.nanoTime() > deadline) throw new IOException("Receiver readiness timed out.");
      Thread.sleep(50);
    }
  }

  private static int freePort() throws IOException {
    try (var socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
      return socket.getLocalPort();
    }
  }

  @Override
  public void close() {
    if (!closed.compareAndSet(false, true)) return;
    try {
      Runtime.getRuntime().removeShutdownHook(shutdown);
    } catch (IllegalStateException stopping) {
      /* Shutdown already owns cleanup. */
    }
    for (int i = children.size() - 1; i >= 0; i--) {
      Process child = children.get(i).process;
      if (!child.isAlive()) continue;
      child.destroy();
      try {
        if (!child.waitFor(5, TimeUnit.SECONDS)) {
          child.destroyForcibly();
          child.waitFor(5, TimeUnit.SECONDS);
        }
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        child.destroyForcibly();
      }
    }
    if (meter != null) meter.close();
    browser.close();
    if (database != null) database.close();
  }

  private record Child(String role, Process process, Path control, UUID instance) {}

  record Boundary(String mode, int acknowledgedReceivers, int acknowledgedIssuers) {}

  record ObservationSnapshot(
      Map<String, Map<String, StageRecorder.StageValue>> stages,
      Map<String, StageRecorder.PermitSizes> permitSizes,
      Map<String, Long> wholeProcessCpuNanos,
      EncryptedByteMeter.Totals encryptedBytes,
      long browserRequestEntityBytes,
      long browserResponseEntityBytes,
      Boundary boundary) {
    ObservationSnapshot minus(ObservationSnapshot before) {
      var cpu = new TreeMap<String, Long>();
      for (var entry : wholeProcessCpuNanos.entrySet()) {
        Long earlier = before.wholeProcessCpuNanos.get(entry.getKey());
        cpu.put(
            entry.getKey(),
            entry.getValue() == null || earlier == null ? null : entry.getValue() - earlier);
      }
      Map<String, Map<String, StageRecorder.StageValue>> delta =
          stages == null ? null : new TreeMap<>();
      Map<String, StageRecorder.PermitSizes> sizeDelta = stages == null ? null : new TreeMap<>();
      if (stages != null)
        for (var process : stages.entrySet()) {
          var values = new TreeMap<String, StageRecorder.StageValue>();
          for (var entry : process.getValue().entrySet()) {
            var after = entry.getValue();
            var old = before.stages.get(process.getKey()).get(entry.getKey());
            values.put(
                entry.getKey(),
                new StageRecorder.StageValue(
                    after.calls() - old.calls(),
                    after.failures() - old.failures(),
                    after.elapsedNanos() - old.elapsedNanos(),
                    subtract(after.callingThreadCpuNanos(), old.callingThreadCpuNanos()),
                    subtract(
                        after.callingThreadAllocatedBytes(), old.callingThreadAllocatedBytes())));
          }
          delta.put(process.getKey(), values);
          var after = permitSizes.get(process.getKey());
          var old = before.permitSizes.get(process.getKey());
          sizeDelta.put(
              process.getKey(),
              new StageRecorder.PermitSizes(
                  after.envelopes() - old.envelopes(),
                  after.encodedBytes() - old.encodedBytes(),
                  after.maximumEncodedBytes()));
        }
      return new ObservationSnapshot(
          delta,
          sizeDelta,
          cpu,
          encryptedBytes == null ? null : encryptedBytes.minus(before.encryptedBytes),
          browserRequestEntityBytes - before.browserRequestEntityBytes,
          browserResponseEntityBytes - before.browserResponseEntityBytes,
          boundary);
    }

    private static Long subtract(Long after, Long before) {
      return after == null || before == null ? null : after - before;
    }
  }
}
