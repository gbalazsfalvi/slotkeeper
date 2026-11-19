package io.github.gbalazsfalvi.slotkeeper.admission;

import io.github.gbalazsfalvi.slotkeeper.core.admission.HoldIntent;
import io.github.gbalazsfalvi.slotkeeper.core.reservation.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Receipt-first authorization avoids turning an issuer outage into an ambiguous duplicate write.
 */
public final class SignedHoldCreation implements HoldCreation {
  private final ReservationService reservations;
  private final PermitAdmission admission;
  private final io.github.gbalazsfalvi.slotkeeper.permit.AdmissionTelemetry telemetry;

  /**
   * Wires business authority and bounded external verification.
   *
   * @param reservations transactional use cases
   * @param admission pinned issuer/verifier
   */
  public SignedHoldCreation(ReservationService reservations, PermitAdmission admission) {
    this(
        reservations,
        admission,
        io.github.gbalazsfalvi.slotkeeper.permit.AdmissionTelemetry.none());
  }

  /**
   * Wires receipt-first orchestration with numeric work observations.
   *
   * @param reservations transactional authority
   * @param admission fixed verifier
   * @param telemetry numeric work observations
   */
  public SignedHoldCreation(
      ReservationService reservations,
      PermitAdmission admission,
      io.github.gbalazsfalvi.slotkeeper.permit.AdmissionTelemetry telemetry) {
    this.telemetry = java.util.Objects.requireNonNull(telemetry);
    this.reservations = reservations;
    this.admission = admission;
  }

  @Override
  public ReservationView create(
      io.github.gbalazsfalvi.slotkeeper.core.identity.Actor actor,
      UUID workspace,
      UUID room,
      Instant start,
      String key) {
    var replay = reservations.findHoldReplay(actor, workspace, room, start, key);
    if (replay.isPresent()) return replay.get();
    try {
      var permit = admission.admit(HoldIntent.of(actor, workspace, room, start, key));
      return telemetry.measure(
          io.github.gbalazsfalvi.slotkeeper.permit.AdmissionTelemetry.Stage.BOOKING,
          () -> reservations.createHold(actor, workspace, room, start, key, permit));
    } catch (RuntimeException failure) {
      // Another receiver may have committed while this attempt lost its issuer response.
      var committed = reservations.findHoldReplay(actor, workspace, room, start, key);
      if (committed.isPresent()) return committed.get();
      throw failure;
    }
  }
}
