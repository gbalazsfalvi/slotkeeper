package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.json.JsonMapper;

/** Hashes only declared execution inputs returned by Git, never an ignored runtime-folder dump. */
public final class SourceSnapshot {
  private final String manifest;
  private final String digest;

  private SourceSnapshot(String manifest) {
    this.manifest = manifest;
    this.digest = hash(manifest.getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Captures source, build, runtime and frozen workload inputs, including nonignored new files.
   * Narrative documentation and historical evidence are outside this execution-input scope.
   *
   * @param root owned Slotkeeper checkout
   * @return canonical source manifest and its exact digest
   * @throws IOException if an input cannot be inspected
   * @throws InterruptedException if local Git inspection is interrupted
   */
  public static SourceSnapshot capture(Path root) throws IOException, InterruptedException {
    Path canonical = root.toRealPath();
    byte[] listing = git(canonical, "ls-files", "-z", "--cached", "--others", "--exclude-standard");
    var inputs = new TreeMap<String, String>();
    for (String name : new String(listing, StandardCharsets.UTF_8).split("\u0000")) {
      if (name.isEmpty() || !executionInput(name)) continue;
      Path file = canonical.resolve(name).normalize();
      if (!file.startsWith(canonical)
          || Files.isSymbolicLink(file)
          || !file.toRealPath().startsWith(canonical)
          || !Files.isRegularFile(file)
          || Files.size(file) > 8_388_608)
        throw new IOException(
            "Execution inputs must be bounded regular files inside the checkout.");
      inputs.put(name, hash(Files.readAllBytes(file)));
    }
    if (inputs.isEmpty()) throw new IOException("No execution inputs were found.");
    String manifest =
        JsonMapper.builder()
                .build()
                .writerWithDefaultPrettyPrinter()
                .writeValueAsString(
                    new TreeMap<>(
                        Map.of(
                            "schema",
                            "slotkeeper.execution-inputs.v1",
                            "scope",
                            "code, build, runtime and frozen workload inputs; ignored private state excluded",
                            "inputs",
                            inputs)))
            + "\n";
    return new SourceSnapshot(manifest);
  }

  private static boolean executionInput(String name) {
    if (name.startsWith("docs/") && !name.startsWith("docs/measurement/")) return false;
    return name.matches(
            ".*\\.(java|kts|properties|sql|yaml|yml|sh|ps1|bat|py|ts|tsx|json|html|css|svg|lockfile|toml|xml)$")
        || name.equals("gradle/wrapper/gradle-wrapper.jar")
        || name.equals("Dockerfile")
        || name.startsWith("Dockerfile.")
        || name.equals(".dockerignore")
        || java.util.Set.of(
                "gradlew", ".gitignore", ".gitattributes", ".npmrc", "LICENSE", "NOTICE")
            .contains(name);
  }

  /**
   * Reads the exact digest of the canonical manifest bytes.
   *
   * @return lowercase SHA-256
   */
  public String digest() {
    return digest;
  }

  /**
   * Writes the public relative-path/hash inventory without private file contents.
   *
   * @param path fresh manifest destination
   * @throws IOException if the destination cannot be created
   */
  public void write(Path path) throws IOException {
    Files.writeString(path, manifest, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
  }

  /**
   * Reads a local Git revision without accessing any remote.
   *
   * @param root owned repository
   * @return full current revision
   * @throws IOException if Git or the revision is unavailable
   * @throws InterruptedException if inspection is interrupted
   */
  public static String revision(Path root) throws IOException, InterruptedException {
    String revision = new String(git(root, "rev-parse", "HEAD"), StandardCharsets.US_ASCII).strip();
    if (!revision.matches("[0-9a-f]{40}"))
      throw new IOException("A local committed revision is required.");
    return revision;
  }

  /**
   * Hashes public source/artifact bytes using the required JDK primitive.
   *
   * @param bytes bytes to bind
   * @return lowercase SHA-256
   */
  public static String hash(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException("The JDK digest is required.", impossible);
    }
  }

  private static byte[] git(Path root, String... arguments)
      throws IOException, InterruptedException {
    var command = new ArrayList<String>(List.of("git", "-C", root.toString()));
    command.addAll(List.of(arguments));
    Process process =
        new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
    byte[] result = process.getInputStream().readNBytes(1_048_577);
    if (result.length > 1_048_576 || !process.waitFor(10, TimeUnit.SECONDS)) {
      process.destroyForcibly();
      throw new IOException("Local source inventory exceeded its bound.");
    }
    if (process.exitValue() != 0) throw new IOException("Local source inspection failed.");
    return result;
  }
}
