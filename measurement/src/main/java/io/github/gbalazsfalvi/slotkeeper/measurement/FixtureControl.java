package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;

/** Private owned control plane; no network route or normal product switch is added. */
final class FixtureControl implements Runnable {
  private static final JsonMapper JSON = JsonMapper.builder().build();
  private final Path directory;
  private final ServerWorkFence fence;
  private final StageRecorder metrics;
  private String last = "";

  FixtureControl(Path directory, ServerWorkFence fence, StageRecorder metrics) {
    this.directory = directory;
    this.fence = fence;
    this.metrics = metrics;
  }

  @Override
  public void run() {
    try {
      Path file = null;
      // Immutable commands avoid replacing a file held open by a Windows reader.
      try (var requests = Files.newDirectoryStream(directory, "*.request")) {
        for (Path candidate : requests) {
          String name = candidate.getFileName().toString();
          String id = name.substring(0, name.length() - ".request".length());
          if (!canonical(id)) continue;
          if (Files.exists(directory.resolve(id + ".json"))) {
            try {
              Files.deleteIfExists(candidate);
            } catch (java.io.IOException busy) {
              /* Retry on the next tick. */
            }
            continue;
          }
          file = candidate;
          break;
        }
      }
      if (file == null || !Files.isRegularFile(file) || Files.size(file) > 512) return;
      var request = JSON.readValue(Files.readAllBytes(file), Command.class);
      if (!canonical(request.id()) || !canonical(request.epoch()) || request.id().equals(last))
        return;
      boolean success = false;
      if (request.operation().equals("FREEZE") && request.epoch().equals(fence.epoch()))
        success = fence.freeze(Duration.ofSeconds(10));
      else if (request.operation().equals("RESUME")) {
        fence.resume(request.epoch());
        success = true;
      } else if (request.operation().equals("SNAPSHOT"))
        success = fence.frozen() && fence.active() == 0 && request.epoch().equals(fence.epoch());
      Path temporary = directory.resolve(request.id() + ".reply.tmp");
      Files.writeString(
          temporary,
          JSON.writeValueAsString(
              new Reply(
                  request.id(),
                  success,
                  fence.epoch(),
                  fence.frozen(),
                  fence.active(),
                  metrics.snapshot(),
                  metrics.sizes())),
          StandardCharsets.UTF_8,
          StandardOpenOption.CREATE_NEW);
      Files.move(
          temporary, directory.resolve(request.id() + ".json"), StandardCopyOption.ATOMIC_MOVE);
      last = request.id();
      Files.deleteIfExists(file);
    } catch (Exception incomplete) {
      if (incomplete instanceof InterruptedException) Thread.currentThread().interrupt();
      // A missing acknowledgement cannot become a successful snapshot or permit a data reset.
    }
  }

  private static boolean canonical(String value) {
    try {
      return value != null && UUID.fromString(value).toString().equals(value);
    } catch (IllegalArgumentException invalid) {
      return false;
    }
  }

  record Command(String id, String operation, String epoch) {}

  record Reply(
      String id,
      boolean success,
      String epoch,
      boolean frozen,
      int active,
      Map<String, StageRecorder.StageValue> stages,
      StageRecorder.PermitSizes permitSizes) {}
}
