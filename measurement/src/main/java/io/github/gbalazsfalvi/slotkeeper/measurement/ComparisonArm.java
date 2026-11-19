package io.github.gbalazsfalvi.slotkeeper.measurement;

import io.github.gbalazsfalvi.slotkeeper.permit.*;

/** Fixed factorial arms; the historical baseline is a separate immutable executable. */
enum ComparisonArm {
  V1_BASELINE,
  ED25519_BUDGET_OFF,
  ED25519_BUDGET_ON,
  ML_DSA_65_BUDGET_OFF,
  ML_DSA_65_BUDGET_ON;

  boolean signed() {
    return this != V1_BASELINE;
  }

  boolean budget() {
    return this == ED25519_BUDGET_ON || this == ML_DSA_65_BUDGET_ON;
  }

  PermitSignatures primitive() {
    if (!signed())
      throw new IllegalStateException("The historical binary has no permit primitive.");
    return name().startsWith("ED25519") ? new Ed25519Signatures() : new MlDsa65Signatures();
  }
}
