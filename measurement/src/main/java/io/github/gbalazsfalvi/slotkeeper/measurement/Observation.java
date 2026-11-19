package io.github.gbalazsfalvi.slotkeeper.measurement;

/** Numeric allowlist; no string, request, envelope or credential slot exists in public evidence. */
public enum Observation {
  /** Observed passing/failing named tests. */
  TESTS,
  /** Completed verification commands. */
  COMMANDS,
  /** Physical scenario duration. */
  DURATION_MILLIS,
  /** Completed signature-verified intents before the business barrier. */
  ADMITTED,
  /** Distinct receiver JVMs. */
  WORKERS,
  /** Early unavailable/busy admissions, excluded from admitted count. */
  EARLY_REJECTIONS,
  /** Maximum directly observed SQL lock waiters. */
  SQL_PEAK_WAITERS,
  /** Concurrently observed worker processes waiting in SQL. */
  OVERLAPPING_WORKERS,
  /** Committed reservations. */
  RESERVATIONS,
  /** Committed retry receipts. */
  RECEIPTS,
  /** Committed nonce redemptions. */
  REDEMPTIONS,
  /** Committed hold-created events. */
  EVENTS,
  /** Independently queried broken relational invariants. */
  INVARIANT_VIOLATIONS,
  /** Old running trust snapshots still accepting their pinned key. */
  OLD_TRUST_ACCEPTED,
  /** Restarted snapshots rejecting the removed key. */
  REMOVED_TRUST_REJECTED,
  /** Restarted snapshots accepting the replacement key. */
  NEW_TRUST_ACCEPTED,
  /** Durable charges for the sampled contention subjects. */
  CHARGED_INTENTS,
  /** Authorized replays, distinct from new creations. */
  REPLAYED,
  /** Actual slot-unavailable business decisions. */
  DATABASE_TIMEOUTS,
  /** Authoritative slot conflicts, distinct from technical rejection. */
  SLOT_CONFLICTS
}
