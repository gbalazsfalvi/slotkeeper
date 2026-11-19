package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.*;

/**
 * Bounded local CLI inspection; error payloads and environment values never enter public output.
 */
final class LocalCommand {
  private LocalCommand() {}

  static byte[] capture(Path root, List<String> arguments, int seconds, int maximumBytes)
      throws IOException, InterruptedException {
    Process process =
        new ProcessBuilder(arguments)
            .directory(root.toFile())
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start();
    try (var reader = Executors.newVirtualThreadPerTaskExecutor()) {
      Future<byte[]> output =
          reader.submit(() -> process.getInputStream().readNBytes(maximumBytes + 1));
      try {
        if (!process.waitFor(seconds, TimeUnit.SECONDS))
          throw new IOException("Local inspection exceeded its time bound.");
        byte[] bytes = output.get(2, TimeUnit.SECONDS);
        if (bytes.length > maximumBytes || process.exitValue() != 0)
          throw new IOException("Local inspection failed or exceeded its output bound.");
        return bytes;
      } catch (ExecutionException | TimeoutException failed) {
        throw new IOException("Local inspection could not be completed.", failed);
      } finally {
        if (process.isAlive()) process.destroyForcibly();
        process.getInputStream().close();
        output.cancel(true);
      }
    }
  }
}
