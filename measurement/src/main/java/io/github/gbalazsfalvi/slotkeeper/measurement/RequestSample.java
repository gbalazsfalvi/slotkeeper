package io.github.gbalazsfalvi.slotkeeper.measurement;

/**
 * One sanitized terminal intent; identities, bodies, session state and keys never enter this value.
 */
record RequestSample(
    int status, String code, long elapsedNanos, boolean beforeDeadline, int attempts) {
  RequestSample {
    if (status < 0
        || status > 599
        || !code.matches("[A-Z][A-Z0-9_]{0,63}")
        || elapsedNanos < 0
        || attempts < 0
        || attempts > 200) throw new IllegalArgumentException("Invalid bounded observation.");
  }

  boolean conflict() {
    return status == 409 && code.equals("SLOT_UNAVAILABLE");
  }

  boolean successful() {
    return (status == 200 || status == 201) && beforeDeadline;
  }
}
