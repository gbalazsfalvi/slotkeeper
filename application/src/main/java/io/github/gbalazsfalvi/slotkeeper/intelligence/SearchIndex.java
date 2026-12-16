package io.github.gbalazsfalvi.slotkeeper.intelligence;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/** Strict, rebuildable projection of safe event fields. */
final class SearchIndex {
  static final String BASE = "http://elasticsearch:9200/";
  static final String ALIAS = "booking-events";
  private final JdbcTemplate db;
  private final Remote remote;
  private boolean ready;
  private long nextCheck;

  SearchIndex(JdbcTemplate db, Remote remote) {
    this.db = db;
    this.remote = remote;
  }

  private static final String MAPPING =
      """
 {"settings":{"number_of_shards":1,"number_of_replicas":0},"mappings":{"dynamic":"strict","properties":{
 "workspace":{"type":"keyword"},"member":{"type":"keyword"},"room":{"type":"keyword"},
 "kind":{"type":"keyword"},"id":{"type":"keyword"},"outcome":{"type":"keyword"},
 "amount":{"type":"integer"},"happened":{"type":"date"},"delayMs":{"type":"long"}
 }}}
 """;

  synchronized void rebuild() {
    String next = "booking-events-v1-" + UUID.randomUUID();
    remote.call("PUT", BASE + next, MAPPING);
    // The current alias stays readable until all retained documents have been acknowledged.
    UUID after = new UUID(0, 0);
    while (true) {
      var rows = rows(true, after);
      if (rows.isEmpty()) break;
      write(rows, next, true);
      after = (UUID) rows.getLast().get("id");
    }
    remote.call("POST", BASE + next + "/_refresh", null);
    var actions = new ArrayList<Object>();
    if (remote.call("HEAD", BASE + "_alias/" + ALIAS, null) != null) {
      var aliases = remote.call("GET", BASE + "_alias/" + ALIAS, null);
      for (String old : aliases.propertyNames()) {
        if (!old.matches("booking-events-v1-[0-9a-f-]{36}"))
          throw new IllegalStateException("Unexpected alias");
        actions.add(Map.of("remove_index", Map.of("index", old)));
      }
    }
    actions.add(Map.of("add", Map.of("index", next, "alias", ALIAS)));
    var result = remote.call("POST", BASE + "_aliases", Map.of("actions", actions));
    if (!result.path("acknowledged").asBoolean() || result.path("errors").asBoolean(false))
      throw new IllegalStateException("Alias swap incomplete");
    ready = true;
  }

  private List<Map<String, Object>> rows(boolean all, UUID after) {
    return db.queryForList(
        """
 SELECT id,workspace,member,room,kind,happened,amount,
 CASE WHEN reservation IS NULL THEN 'REJECTED' ELSE 'APPLIED' END AS outcome,
 greatest(0,extract(epoch from received-enqueued)*1000)::bigint AS "delayMs"
 FROM analytics_events WHERE received IS NOT NULL AND happened>=now()-interval '30 days'
 AND id>? AND (? OR (indexed IS NULL AND NOT failed))
 ORDER BY id LIMIT 128
 """,
        after,
        all);
  }

  synchronized void sync() {
    try {
      if (!ready || System.nanoTime() - nextCheck >= 0) {
        nextCheck = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        if (remote.call("HEAD", BASE + "_alias/" + ALIAS, null) == null) rebuild();
        ready = true;
      }
      var pending = rows(false, new UUID(0, 0));
      if (!pending.isEmpty()) write(pending, ALIAS, false);
    } catch (RuntimeException failure) {
      ready = false;
      throw failure;
    }
  }

  private void write(List<Map<String, Object>> rows, String target, boolean rebuilding) {
    var body = new StringBuilder();
    for (var row : rows) {
      var doc = new LinkedHashMap<>(row);
      doc.put("happened", ((java.sql.Timestamp) row.get("happened")).toInstant().toString());
      body.append(remote.json.writeValueAsString(Map.of("index", Map.of("_id", row.get("id")))))
          .append('\n');
      body.append(remote.json.writeValueAsString(doc)).append('\n');
    }
    var items =
        remote
            .call(
                "POST",
                BASE + target + "/_bulk" + (rebuilding ? "" : "?require_alias=true"),
                body.toString())
            .path("items");
    if (items.size() != rows.size()) throw new IllegalStateException("Incomplete bulk");
    for (int i = 0; i < items.size(); i++) {
      var row = rows.get(i);
      int status = items.get(i).path("index").path("status").asInt();
      if (status / 100 == 2) {
        if (!rebuilding)
          db.update(
              "UPDATE analytics_events SET indexed=clock_timestamp() WHERE id=? AND amount=? AND received IS NOT NULL",
              row.get("id"),
              row.get("amount"));
      } else if (status == 400 && !rebuilding) {
        db.update(
            "UPDATE analytics_events SET attempts=attempts+1,failed=attempts>=2 WHERE id=?",
            row.get("id"));
      } else throw new IllegalStateException("Index write failed");
    }
  }

  JsonNode search(UUID workspace, List<Object> filters, int page, boolean summary) {
    filters.add(Map.of("term", Map.of("workspace", workspace)));
    var body = new LinkedHashMap<String, Object>();
    body.put("query", Map.of("bool", Map.of("filter", filters)));
    body.put("sort", List.of(Map.of("happened", "desc"), Map.of("id", "asc")));
    body.put("from", page * 25);
    body.put("size", summary ? 0 : 26);
    if (summary) {
      var total = Map.of("sum", Map.of("field", "amount"));
      body.put(
          "aggs",
          Map.of(
              "kinds",
              Map.of("terms", Map.of("field", "kind"), "aggs", Map.of("amount", total)),
              "rooms",
              Map.of("terms", Map.of("field", "room", "size", 5)),
              "trend",
              Map.of(
                  "date_histogram",
                  Map.of("field", "happened", "fixed_interval", "1h", "min_doc_count", 0),
                  "aggs",
                  Map.of("amount", total))));
    }
    var result =
        remote.call("POST", BASE + ALIAS + "/_search?allow_partial_search_results=false", body);
    if (result.path("timed_out").asBoolean()) throw new IllegalStateException("Search timed out");
    return result;
  }

  void prune() {
    remote.call(
        "POST",
        BASE + ALIAS + "/_delete_by_query?conflicts=proceed",
        Map.of("query", Map.of("range", Map.of("happened", Map.of("lt", "now-30d")))));
  }
}
