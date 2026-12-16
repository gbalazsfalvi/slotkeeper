package io.github.gbalazsfalvi.slotkeeper.intelligence;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import java.util.Set;

record Decision(int version, String action) {
  String target() {
    if (version == 0 && "START".equals(action)) return "IN_REVIEW";
    if (version == 1
        && action != null
        && Set.of("EXPECTED", "SUSPICIOUS", "INCONCLUSIVE").contains(action)) return "CLOSED";
    throw new RuleViolation(ProblemCode.VALIDATION_ERROR);
  }
}
