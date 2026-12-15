package io.github.gbalazsfalvi.slotkeeper.http;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.alert.SlotAlertPolicy;
import io.github.gbalazsfalvi.slotkeeper.persistence.SlotAlertStore;
import io.github.gbalazsfalvi.slotkeeper.security.ActorResolver;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Member-only slot watches. The normal session, CSRF and mutation controls apply. */
@RestController
@RequestMapping("/api/workspaces/{workspace}/slot-alerts")
final class SlotAlertController {
  private final SlotAlertStore store;
  private final ActorResolver actors;
  private final boolean enabled;

  SlotAlertController(
      SlotAlertStore store,
      ActorResolver actors,
      @Value("${slotkeeper.alerts.bootstrap:}") String bootstrap) {
    this.store = store;
    this.actors = actors;
    enabled = !bootstrap.isBlank();
  }

  record Inbox(boolean enabled, int limit, List<SlotAlertStore.Item> items) {}

  record Selection(UUID roomId, Instant startAt) {}

  record Watch(UUID id) {}

  record Dismissal() {}

  @GetMapping
  Inbox inbox(Authentication auth, @PathVariable UUID workspace) {
    var items = store.inbox(actors.require(auth), workspace);
    return new Inbox(enabled, SlotAlertPolicy.LIMIT, enabled ? items : List.of());
  }

  @PostMapping(consumes = "application/json")
  Watch watch(Authentication auth, @PathVariable UUID workspace, @RequestBody Selection selection) {
    if (!enabled) throw new RuleViolation(ProblemCode.SERVICE_UNAVAILABLE);
    if (selection.roomId() == null || selection.startAt() == null)
      throw new RuleViolation(ProblemCode.VALIDATION_ERROR);
    return new Watch(
        store.watch(actors.require(auth), workspace, selection.roomId(), selection.startAt()));
  }

  @PostMapping(path = "/{id}/dismiss", consumes = "application/json")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void dismiss(
      Authentication auth,
      @PathVariable UUID workspace,
      @PathVariable UUID id,
      @RequestBody Dismissal body) {
    if (!enabled) throw new RuleViolation(ProblemCode.SERVICE_UNAVAILABLE);
    store.dismiss(actors.require(auth), workspace, id);
  }
}
