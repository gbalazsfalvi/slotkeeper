package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;

/** An unacknowledged boundary is incomplete evidence; its dataset must never be reused. */
final class UnresolvedServerWork extends IOException {
  private static final long serialVersionUID = 1L;

  UnresolvedServerWork() {
    super("Owned server work could not be acknowledged; evidence is incomplete.");
  }
}
