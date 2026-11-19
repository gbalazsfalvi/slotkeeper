package io.github.gbalazsfalvi.slotkeeper.permit;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Local-only offline bootstrap; private files stay in the launcher's ignored runtime folder. */
public final class LocalMaterial {
  private static final List<String> IDENTITIES =
      List.of("issuer", "receiver1", "receiver2", "health");

  private LocalMaterial() {}

  /**
   * Creates fixed, self-signed leaf identities and an independent ML-DSA signing key. A
   * partial/mismatched directory is refused; existing completed material is never overwritten.
   *
   * @param directory private, owner-controlled destination
   * @param password private store password (not a command argument)
   * @throws Exception if any identity cannot be created or validated
   */
  public static void initialize(Path directory, char[] password) throws Exception {
    Files.createDirectories(directory);
    Path marker = directory.resolve("complete.sha256");
    if (Files.exists(marker)) {
      validate(directory);
      pins(directory, password);
      return;
    }
    try (var entries = Files.list(directory)) {
      if (entries.findAny().isPresent())
        throw new IOException("Partial private material requires explicit owner inspection.");
    }
    if (password.length < 20)
      throw new IllegalArgumentException(
          "A private store password of at least twenty characters is required.");
    var certificates = new LinkedHashMap<String, X509Certificate>();
    for (String name : IDENTITIES) {
      Path scope = Files.createDirectory(directory.resolve(name));
      String executable =
          System.getProperty("os.name").startsWith("Windows") ? "keytool.exe" : "keytool";
      var command =
          new ArrayList<>(
              List.of(
                  Path.of(System.getProperty("java.home"), "bin", executable).toString(),
                  "-genkeypair",
                  "-alias",
                  name,
                  "-keyalg",
                  "EC",
                  "-groupname",
                  "secp256r1",
                  "-dname",
                  "CN=slotkeeper-" + name,
                  "-validity",
                  "365",
                  "-storetype",
                  "PKCS12",
                  "-keystore",
                  scope.resolve("identity.p12").toString(),
                  "-storepass:env",
                  "SLOTKEEPER_BOOTSTRAP_STORE_PASSWORD",
                  "-ext",
                  "EKU=" + (name.equals("issuer") ? "serverAuth" : "clientAuth")));
      if (name.equals("issuer"))
        command.addAll(List.of("-ext", "SAN=dns:issuer,dns:localhost,ip:127.0.0.1"));
      ProcessBuilder builder =
          new ProcessBuilder(command)
              .redirectOutput(ProcessBuilder.Redirect.DISCARD)
              .redirectError(ProcessBuilder.Redirect.DISCARD);
      builder.environment().put("SLOTKEEPER_BOOTSTRAP_STORE_PASSWORD", new String(password));
      Process process = builder.start();
      if (!process.waitFor(30, TimeUnit.SECONDS)) {
        process.destroyForcibly();
        throw new IOException("Local identity generation timed out.");
      }
      if (process.exitValue() != 0) throw new IOException("Local identity generation failed.");
      KeyStore identity = load(scope.resolve("identity.p12"), password);
      certificates.put(name, (X509Certificate) identity.getCertificate(name));
    }
    for (String name : IDENTITIES) {
      KeyStore trust = KeyStore.getInstance("PKCS12");
      trust.load(null, password);
      for (var entry : certificates.entrySet()) {
        if (name.equals("issuer")
            ? !entry.getKey().equals("issuer")
            : entry.getKey().equals("issuer"))
          trust.setCertificateEntry(entry.getKey(), entry.getValue());
      }
      try (OutputStream output =
          Files.newOutputStream(
              directory.resolve(name + "/trust.p12"), StandardOpenOption.CREATE_NEW)) {
        trust.store(output, password);
      }
    }
    KeyPair signing = new MlDsa65Signatures().generateKeyPair();
    Files.write(
        directory.resolve("issuer/signing.key"),
        signing.getPrivate().getEncoded(),
        StandardOpenOption.CREATE_NEW);
    for (String receiver : List.of("receiver1", "receiver2"))
      Files.write(
          directory.resolve(receiver + "/signing.pub"),
          signing.getPublic().getEncoded(),
          StandardOpenOption.CREATE_NEW);
    var inventory = new ArrayList<String>();
    try (var files = Files.walk(directory)) {
      for (Path file : files.filter(Files::isRegularFile).sorted().toList())
        inventory.add(
            digest(file) + "  " + directory.relativize(file).toString().replace('\\', '/'));
    }
    Files.write(marker, inventory, StandardOpenOption.CREATE_NEW);
  }

  /**
   * Exposes public certificate pins only, after validating the private inventory.
   *
   * @param directory completed private directory
   * @param password private store password
   * @return fixed identity-to-public-fingerprint map
   * @throws Exception if any material differs or cannot be read
   */
  public static Map<String, String> pins(Path directory, char[] password) throws Exception {
    validate(directory);
    var result = new LinkedHashMap<String, String>();
    for (String name : IDENTITIES)
      result.put(
          name,
          PinnedTls.fingerprint(
              (X509Certificate)
                  load(directory.resolve(name + "/identity.p12"), password).getCertificate(name)));
    return Map.copyOf(result);
  }

  /**
   * Bootstraps material without printing passwords, private keys or complete signed grants.
   *
   * @param args destination directory and name of the password environment variable
   * @throws Exception if configuration or generation fails
   */
  public static void main(String[] args) throws Exception {
    if (args.length != 2 || !args[1].matches("[A-Z][A-Z0-9_]{1,80}"))
      throw new IllegalArgumentException(
          "Expected private destination and password variable name.");
    String secret = System.getenv(args[1]);
    if (secret == null)
      throw new IllegalArgumentException("The private store password variable is required.");
    char[] password = secret.toCharArray();
    try {
      initialize(Path.of(args[0]), password);
      var publicPins = pins(Path.of(args[0]), password);
      for (String name : IDENTITIES) System.out.println(name + "=" + publicPins.get(name));
    } finally {
      Arrays.fill(password, '\0');
    }
  }

  private static void validate(Path directory) throws Exception {
    for (String line : Files.readAllLines(directory.resolve("complete.sha256"))) {
      String[] parts = line.split("  ", 2);
      Path file = directory.resolve(parts[1]).normalize();
      if (!file.startsWith(directory.normalize()) || !digest(file).equals(parts[0]))
        throw new IOException("Private material inventory mismatch.");
    }
  }

  private static String digest(Path file) throws Exception {
    return HexFormat.of()
        .formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
  }

  private static KeyStore load(Path file, char[] password) throws Exception {
    KeyStore store = KeyStore.getInstance("PKCS12");
    try (var input = Files.newInputStream(file)) {
      store.load(input, password);
    }
    return store;
  }
}
