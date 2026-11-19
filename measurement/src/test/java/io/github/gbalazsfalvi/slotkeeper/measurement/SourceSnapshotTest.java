package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Build identity covers catalogs and strict verification metadata while excluding private state.
 */
class SourceSnapshotTest {
  @TempDir Path root;

  @Test
  void dependencyCatalogAndVerificationMetadataAreExecutionInputs() throws Exception {
    initialize();
    String first = SourceSnapshot.capture(root).digest();
    Files.writeString(root.resolve("gradle/libs.versions.toml"), "version='second'\n");
    String second = SourceSnapshot.capture(root).digest();
    assertNotEquals(first, second);
    Files.writeString(
        root.resolve("gradle/verification-metadata.xml"), "<verification>second</verification>\n");
    assertNotEquals(second, SourceSnapshot.capture(root).digest());
  }

  @Test
  void ignoredPrivateStateAndNarrativeChangesDoNotMasqueradeAsCodeChanges() throws Exception {
    initialize();
    String before = SourceSnapshot.capture(root).digest();
    Files.createDirectories(root.resolve(".local/runtime"));
    Files.writeString(root.resolve(".local/runtime/private.json"), "private-canary");
    Files.writeString(root.resolve("README.md"), "Narrative changes only.\n");
    assertEquals(before, SourceSnapshot.capture(root).digest());
    Path manifest = root.resolve("manifest.txt");
    SourceSnapshot.capture(root).write(manifest);
    assertFalse(Files.readString(manifest).contains("private-canary"));
  }

  private void initialize() throws Exception {
    LocalCommand.capture(root, List.of("git", "init", "--quiet"), 10, 4096);
    Files.createDirectories(root.resolve("gradle"));
    Files.writeString(root.resolve(".gitignore"), ".local/\nmanifest.txt\n");
    Files.writeString(root.resolve("build.gradle.kts"), "plugins { base }\n");
    Files.writeString(root.resolve("gradle/libs.versions.toml"), "version='first'\n");
    Files.writeString(
        root.resolve("gradle/verification-metadata.xml"), "<verification>first</verification>\n");
    LocalCommand.capture(root, List.of("git", "add", "."), 10, 4096);
  }
}
