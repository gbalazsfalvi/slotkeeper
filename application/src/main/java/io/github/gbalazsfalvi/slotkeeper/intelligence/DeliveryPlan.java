package io.github.gbalazsfalvi.slotkeeper.intelligence;

/** Each purpose owns its offsets and its failure routes. */
enum DeliveryPlan {
  SEARCH("search"),
  RISK("risk");
  static final int MAX_RETRIES = 3;
  final String name;

  DeliveryPlan(String name) {
    this.name = name;
  }

  String group() {
    return "slotkeeper." + name + ".v2";
  }

  String retry() {
    return BookingContract.TOPIC + "." + name + ".retry";
  }

  String dead() {
    return BookingContract.TOPIC + "." + name + ".dlt";
  }

  static long delay(int attempt) {
    if (attempt < 1 || attempt > MAX_RETRIES) throw new IllegalArgumentException("Invalid attempt");
    return 1000L << (attempt - 1);
  }
}
