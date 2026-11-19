package io.github.gbalazsfalvi.slotkeeper.admission;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.core.reservation.*;
import io.github.gbalazsfalvi.slotkeeper.permit.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Receipt-first recovery preserves the browser contract during issuance outages and races. */
class SignedHoldCreationTest {
  @Test
  void committedReceiptSkipsIssuerAndACommitDuringFailureIsRecovered() {
    var service = mock(ReservationService.class);
    var actor = new Actor(UUID.randomUUID());
    UUID workspace = UUID.randomUUID(), room = UUID.randomUUID();
    Instant start = Instant.parse("2026-11-20T10:00:00Z");
    var existing =
        ReservationView.of(
            Reservation.hold(
                UUID.randomUUID(),
                workspace,
                room,
                actor.userId(),
                start,
                start.minusSeconds(60),
                java.time.Duration.ofSeconds(120)),
            start,
            true);
    when(service.findHoldReplay(actor, workspace, room, start, "lost-response"))
        .thenReturn(Optional.of(existing));
    var primitive = new MlDsa65Signatures();
    var admission =
        new PermitAdmission(
            intent -> {
              throw new RuleViolation(ProblemCode.SERVICE_UNAVAILABLE);
            },
            new PermitCodec(primitive, "urn:issuer:test", "urn:booking:test"),
            Map.of(),
            new WorkspaceCapacity(Set.of(workspace, UUID.randomUUID())));
    var useCase = new SignedHoldCreation(service, admission);
    assertSame(existing, useCase.create(actor, workspace, room, start, "lost-response"));
    when(service.findHoldReplay(actor, workspace, room, start, "lost-response"))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(existing));
    assertSame(existing, useCase.create(actor, workspace, room, start, "lost-response"));
    verify(service, never()).createHold(any(), any(), any(), any(), any(), any());
    assertEquals(0, admission.activeJobs());
  }
}
