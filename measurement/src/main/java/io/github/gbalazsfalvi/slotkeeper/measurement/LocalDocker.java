package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/**
 * Both direct CLI use and fixture construction reject remote daemon redirection before mutation.
 */
final class LocalDocker {
  private LocalDocker() {}

  static boolean accepts(String endpoint) {
    return endpoint != null
        && (endpoint.startsWith("unix:///")
            || endpoint.matches("npipe:/{2,4}\\./pipe/[a-zA-Z0-9._-]+")
            || endpoint.matches("tcp://(127\\.0\\.0\\.1|localhost|\\[::1\\]):[0-9]+"));
  }

  static void requireLocal(Path root) throws Exception {
    String override = System.getenv("TESTCONTAINERS_HOST_OVERRIDE");
    if (override != null
        && !override.isBlank()
        && !java.util.Set.of("127.0.0.1", "localhost", "::1").contains(override))
      throw new IOException("Only a local Testcontainers host override is accepted.");
    String inherited = System.getenv("DOCKER_HOST");
    if (inherited != null && !inherited.isBlank() && !accepts(inherited))
      throw new IOException("Only a local Docker endpoint is accepted.");
    byte[] output =
        LocalCommand.capture(
            root,
            List.of("docker", "context", "inspect", "--format", "{{json .Endpoints.docker.Host}}"),
            10,
            4096);
    String endpoint = JsonMapper.builder().build().readValue(output, String.class);
    if (!accepts(endpoint)) throw new IOException("Only a local Docker endpoint is accepted.");
    LocalCommand.capture(
        root, List.of("docker", "info", "--format", "{{.ServerVersion}}"), 10, 4096);
  }
}
