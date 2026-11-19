package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.time.Instant;
import java.util.UUID;

/** Private fixture intent; deliberately absent from report DTOs. */
record WorkloadIntent(int subject, UUID workspace, UUID room, Instant start, String key) {}
