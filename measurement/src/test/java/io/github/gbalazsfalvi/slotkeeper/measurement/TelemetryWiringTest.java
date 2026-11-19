package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import io.github.gbalazsfalvi.slotkeeper.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.issuer.*;
import io.github.gbalazsfalvi.slotkeeper.permit.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Optional observation preserves real signing, verification and exceptional decision semantics. */
class TelemetryWiringTest {
  @Test
  void signedAuthorityPassesThroughAllRequiredMeasuredStagesWithoutChangingItsBinding()
      throws Exception {
    UUID workspace = UUID.randomUUID(), other = UUID.randomUUID();
    var primitive = new MlDsa65Signatures();
    var keys = primitive.generateKeyPair();
    var intent =
        HoldIntent.of(
            new Actor(UUID.randomUUID()),
            workspace,
            UUID.randomUUID(),
            Instant.parse("2026-12-01T09:00:00Z"),
            "measured-intent");
    var permit =
        new HoldPermit(
            "fixture-issuer",
            "fixture-key",
            Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[16]),
            intent,
            10,
            40);
    var codec = new PermitCodec(primitive, "fixture-issuer", "fixture-audience");
    var recorder = new StageRecorder();
    var issuer =
        new GrantIssuer(
            (request, keyId) -> permit,
            codec,
            "fixture-key",
            keys.getPrivate(),
            new WorkspaceCapacity(Set.of(workspace, other)),
            recorder);
    var admission =
        new PermitAdmission(
            request -> issuer.issue(new GrantRequest(request, true)),
            codec,
            Map.of("fixture-key", keys.getPublic()),
            new WorkspaceCapacity(Set.of(workspace, other)),
            recorder);
    assertEquals(permit, admission.admit(intent));
    for (String stage : List.of("LEDGER", "SIGN", "ISSUER_CALL", "VERIFY"))
      assertEquals(1, recorder.snapshot().get(stage).calls());
    assertEquals(1, recorder.sizes().envelopes());
    assertTrue(recorder.sizes().encodedBytes() > 3309);
  }
}
