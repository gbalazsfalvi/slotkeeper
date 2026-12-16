package io.github.gbalazsfalvi.slotkeeper.intelligence;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.security.ActorResolver;
import java.time.*;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

/** No client DSL, supplied actor or caller-selected index crosses this boundary. */
@RestController
@RequestMapping("/api/workspaces/{workspace}")
final class IntelligenceController {
  private final ActorResolver actors;
  private final TransactionTemplate tx;
  private final JdbcTemplate db;
  private final ObjectProvider<Pipeline> pipeline;

  IntelligenceController(
      ActorResolver actors,
      DataSource source,
      TransactionTemplate tx,
      ObjectProvider<Pipeline> pipeline) {
    this.actors = actors;
    this.tx = tx;
    this.db = new JdbcTemplate(source);
    this.pipeline = pipeline;
  }

  private UUID admin(Authentication auth, UUID workspace) {
    var actor = actors.require(auth).userId();
    var role =
        db.queryForList(
            "SELECT role FROM workspace_memberships WHERE workspace_id=? AND user_id=? AND active",
            String.class,
            workspace,
            actor);
    if (role.isEmpty()) throw new RuleViolation(ProblemCode.NOT_FOUND);
    if (!role.getFirst().equals("WORKSPACE_ADMIN")) throw new RuleViolation(ProblemCode.FORBIDDEN);
    return actor;
  }

  private Pipeline enabled() {
    var worker = pipeline.getIfAvailable();
    if (worker == null) throw new RuleViolation(ProblemCode.NOT_FOUND);
    return worker;
  }

  @GetMapping("/analytics")
  Object overview(Authentication auth, @PathVariable UUID workspace) {
    admin(auth, workspace);
    var worker = pipeline.getIfAvailable();
    if (worker == null) return Map.of("enabled", false);
    var info = new LinkedHashMap<String, Object>();
    info.put("enabled", true);
    info.put("unavailable", worker.unavailable());
    info.put(
        "pipeline",
        db.queryForMap(
            """
 SELECT count(*) FILTER(WHERE indexed IS NULL) AS pending,
 count(*) FILTER(WHERE failed) AS failed,max(indexed) AS latest
 FROM analytics_events WHERE workspace=?
 """,
            workspace));
    info.put(
        "open",
        db.queryForObject(
            "SELECT count(*) FROM analytics_assessments WHERE workspace=? AND state IN ('OPEN','IN_REVIEW')",
            Long.class,
            workspace));
    try {
      info.put(
          "summary",
          worker
              .index
              .search(
                  workspace,
                  new ArrayList<>(
                      List.of(
                          Map.of(
                              "range",
                              Map.of("happened", Map.of("gte", "now-24h", "lte", "now"))))),
                  0,
                  true)
              .path("aggregations"));
    } catch (RuntimeException down) {
      info.put("stale", true);
    }
    return info;
  }

  @GetMapping("/analytics/rankings")
  Object rankings(
      Authentication auth,
      @PathVariable UUID workspace,
      @RequestParam(required = false) LocalDate date,
      @RequestParam(defaultValue = "20") int budget) {
    admin(auth, workspace);
    enabled();
    if (!List.of(5, 10, 20, 50).contains(budget))
      throw new RuleViolation(ProblemCode.VALIDATION_ERROR);
    var zone =
        ZoneId.of(
            db.queryForObject(
                "SELECT time_zone FROM workspaces WHERE id=?", String.class, workspace));
    var asOf = Instant.now();
    var today = asOf.atZone(zone).toLocalDate();
    var day = date == null ? today : date;
    if (day.isAfter(today) || day.isBefore(today.minusDays(29)))
      throw new RuleViolation(ProblemCode.VALIDATION_ERROR);
    // Pick the latest row before checking eligibility. Falling back to an older
    // enriched row would compare models at different observation times.
    var input =
        db.query(
            """
 SELECT DISTINCT ON (member) member,observed,(evidence->>'rules')::float8,
 (evidence->'fuzzy'->>'score')::float8,
 CASE WHEN forest->>'version'='if-v2-seed-721' THEN (forest->>'score')::float8 END
 FROM analytics_assessments
 WHERE workspace=? AND observed>=? AND observed<? AND observed<=?
 ORDER BY member,observed DESC,id LIMIT 50001
 """,
            (r, n) ->
                new Ranking.Input(
                    r.getString(1),
                    r.getTimestamp(2).toInstant(),
                    r.getDouble(3),
                    r.getDouble(4),
                    r.getObject(5, Double.class)),
            workspace,
            java.sql.Timestamp.from(day.atStartOfDay(zone).toInstant()),
            java.sql.Timestamp.from(day.plusDays(1).atStartOfDay(zone).toInstant()),
            java.sql.Timestamp.from(asOf));
    if (input.size() > 50000) throw new RuleViolation(ProblemCode.SERVICE_UNAVAILABLE);
    return Map.of(
        "snapshot",
        asOf,
        "date",
        day,
        "today",
        today,
        "zone",
        zone.getId(),
        "budget",
        budget,
        "comparison",
        Ranking.compare(input, budget));
  }

  @GetMapping("/events")
  Object events(
      Authentication auth,
      @PathVariable UUID workspace,
      @RequestParam(required = false) UUID room,
      @RequestParam(required = false) String member,
      @RequestParam(required = false) String kind,
      @RequestParam(required = false) String outcome,
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to,
      @RequestParam(defaultValue = "0") int page) {
    admin(auth, workspace);
    var worker = enabled();
    if (page < 0
        || page > 398
        || member != null && !member.matches("[a-f0-9]{24}")
        || kind != null
            && !Set.of(
                    "HOLD_CREATED",
                    "CONFIRMED",
                    "EXPIRED",
                    "CANCELLED",
                    "ADMISSION_LIMITED",
                    "RATE_LIMITED",
                    "SLOT_UNAVAILABLE",
                    "QUOTA_EXCEEDED")
                .contains(kind)
        || outcome != null && !Set.of("REJECTED", "APPLIED").contains(outcome))
      throw new RuleViolation(ProblemCode.VALIDATION_ERROR);
    var now = Instant.now();
    Instant start = from == null ? now.minus(Duration.ofDays(30)) : from;
    Instant end = to == null ? now : to;
    if (!start.isBefore(end) || start.isBefore(now.minus(Duration.ofDays(30))))
      throw new RuleViolation(ProblemCode.VALIDATION_ERROR);
    List<Object> filters = new ArrayList<>();
    if (room != null) filters.add(Map.of("term", Map.of("room", room)));
    if (member != null) filters.add(Map.of("term", Map.of("member", member)));
    if (kind != null) filters.add(Map.of("term", Map.of("kind", kind)));
    if (outcome != null) filters.add(Map.of("term", Map.of("outcome", outcome)));
    filters.add(
        Map.of(
            "range", Map.of("happened", Map.of("gte", start.toString(), "lte", end.toString()))));
    try {
      var hits = worker.index.search(workspace, filters, page, false).path("hits").path("hits");
      var rows = new ArrayList<Object>();
      for (var hit : hits) {
        if (rows.size() == 25) break;
        rows.add(hit.path("_source"));
      }
      return Map.of("items", rows, "hasMore", hits.size() > 25 && page < 398);
    } catch (RuntimeException down) {
      throw new RuleViolation(ProblemCode.SERVICE_UNAVAILABLE);
    }
  }

  @GetMapping("/investigations")
  Object cases(
      Authentication auth,
      @PathVariable UUID workspace,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "false") boolean observations) {
    admin(auth, workspace);
    var worker = enabled();
    if (page < 0 || page > 1000) throw new RuleViolation(ProblemCode.VALIDATION_ERROR);
    var rows =
        db.queryForList(
            """
 SELECT id,member,observed,state,version,disposition,evidence,forest FROM analytics_assessments
 WHERE workspace=? AND (state='OBSERVED')=? AND observed>=now()-interval '30 days'
 ORDER BY (state='CLOSED'),observed DESC,id LIMIT 21 OFFSET ?
 """,
            workspace,
            observations,
            page * 20);
    for (var row : rows) {
      for (var key : List.of("evidence", "forest"))
        if (row.get(key) != null)
          row.put(key, worker.remote.json.readTree(row.get(key).toString()));
    }
    return Map.of("items", rows.subList(0, Math.min(20, rows.size())), "hasMore", rows.size() > 20);
  }

  @PostMapping("/investigations/{id}/decisions")
  Object decide(
      Authentication auth,
      @PathVariable UUID workspace,
      @PathVariable UUID id,
      @RequestBody Decision request) {
    return tx.execute(
        status -> {
          var reviewer = admin(auth, workspace);
          enabled();
          String state = request.target();
          int changed =
              db.update(
                  """
 UPDATE analytics_assessments SET state=?,version=version+1,disposition=?
 WHERE workspace=? AND id=? AND version=? AND state=? AND observed>=now()-interval '30 days'
 """,
                  state,
                  state.equals("CLOSED") ? request.action() : null,
                  workspace,
                  id,
                  request.version(),
                  request.version() == 0 ? "OPEN" : "IN_REVIEW");
          if (changed == 0) {
            boolean present =
                Boolean.TRUE.equals(
                    db.queryForObject(
                        "SELECT EXISTS(SELECT 1 FROM analytics_assessments WHERE workspace=? AND id=? AND state<>'OBSERVED')",
                        Boolean.class,
                        workspace,
                        id));
            throw new RuleViolation(present ? ProblemCode.INVALID_STATE : ProblemCode.NOT_FOUND);
          }
          db.update(
              "INSERT INTO analytics_reviews(workspace,assessment,version,reviewer,decision) VALUES(?,?,?,?,?)",
              workspace,
              id,
              request.version() + 1,
              reviewer,
              request.action());
          return Map.of("state", state, "version", request.version() + 1);
        });
  }
}
