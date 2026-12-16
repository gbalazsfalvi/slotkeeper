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

  private void rebuild() {
    String next = "booking-events-v1-" + UUID.randomUUID();
    remote.call("PUT", BASE + next, MAPPING);
    // The current alias stays readable until all retained documents have been acknowledged.
    UUID after = new UUID(0, 0);
    long expected = 0;
    while (true) {
      var rows = rows(true, after);
      if (rows.isEmpty()) break;
      write(rows, next, true);
      expected += rows.size();
      after = (UUID) rows.getLast().get("id");
    }
    remote.call("POST", BASE + next + "/_refresh", null);
    var count = remote.call("GET", BASE + next + "/_count", null);
    if (count.path("count").asLong(-1) != expected
        || count.path("_shards").path("failed").asInt(-1) != 0)
      throw new IllegalStateException("Projection mismatch");
    var actions = new ArrayList<Object>();
    if (remote.call("HEAD", BASE + "_alias/" + ALIAS, null) != null) {
      var aliases = remote.call("GET", BASE + "_alias/" + ALIAS, null);
      for (String old : aliases.propertyNames()) {
        if (!old.matches("booking-events-v1-[0-9a-f-]{36}"))
          throw new IllegalStateException("Unexpected alias");
        actions.add(Map.of("remove", Map.of("index", old, "alias", ALIAS, "must_exist", true)));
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
 AND id>?
 """
            + (all ? "" : " AND indexed IS NULL AND NOT failed ")
            + " ORDER BY id LIMIT 1024",
        after);
  }

  void sync() {
    guard(false);
  }

  void requestRebuild() {
    guard(true);
  }

  // Serialize all projection writers across JVMs. Receipts continue during the
  // scan and remain unindexed until a writer sees the replacement alias.
  private void guard(boolean force) {
    var tx =
        new org.springframework.transaction.support.TransactionTemplate(
            new org.springframework.jdbc.datasource.DataSourceTransactionManager(
                db.getDataSource()));
    // The global writer lock protects the alias. READ COMMITTED permits concurrent
    // assessment updates on the same row. The amount predicate fences changed buckets.
    tx.executeWithoutResult(
        status -> {
          if (!Boolean.TRUE.equals(
              db.queryForObject("SELECT pg_try_advisory_xact_lock(73501419)", Boolean.class))) {
            if (force) throw new IllegalStateException("Projection busy");
            return;
          }
          if (force) rebuild();
          else applyPending();
        });
  }

  private void applyPending() {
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

  final Telemetry.Samples bulk = new Telemetry.Samples(1024);

  private void write(List<Map<String, Object>> rows, String target, boolean rebuilding) {
    var body = new StringBuilder();
    for (var row : rows) {
      var doc = document(row);
      body.append(remote.json.writeValueAsString(Map.of("index", Map.of("_id", row.get("id")))))
          .append('\n');
      body.append(remote.json.writeValueAsString(doc)).append('\n');
    }
    long start = System.nanoTime();
    var items =
        remote
            .call(
                "POST",
                BASE + target + "/_bulk" + (rebuilding ? "" : "?require_alias=true"),
                body.toString())
            .path("items");
    bulk.record((System.nanoTime() - start) / 1e6);
    if (items.size() != rows.size()) throw new IllegalStateException("Incomplete bulk");
    var updates = new ArrayList<Object[]>();
    for (int i = 0; i < items.size(); i++) {
      var row = rows.get(i);
      int status = items.get(i).path("index").path("status").asInt();
      if (outcome(
          row.get("id").toString(),
          items.get(i).path("index").path("_id").asString(),
          status,
          rebuilding)) {
        if (!rebuilding) updates.add(new Object[] {row.get("id"), row.get("amount")});
      } else {
        db.update(
            "UPDATE analytics_events SET attempts=attempts+1,failed=attempts>=2 WHERE id=?",
            row.get("id"));
      }
    }
    if (!updates.isEmpty())
      db.batchUpdate(
          "UPDATE analytics_events SET indexed=clock_timestamp() WHERE id=? AND amount=? AND received IS NOT NULL",
          updates);
  }

  static boolean outcome(String expected, String actual, int status, boolean rebuilding) {
    if (!expected.equals(actual)) throw new IllegalStateException("Mismatched acknowledgement");
    if (status / 100 == 2) return true;
    if (status == 400 && !rebuilding) return false;
    throw new IllegalStateException("Index write failed");
  }

  // Test fixture only. Keyset paging bounds memory and compares every
  // allowlisted field, including tenant ownership, rather than only counts.
  long audit() {
    remote.call("POST", BASE + ALIAS + "/_refresh", null);
    UUID after = new UUID(0, 0);
    long compared = 0;
    while (true) {
      var query = new LinkedHashMap<String, Object>();
      query.put("sort", List.of(Map.of("id", "asc")));
      query.put("size", 1024);
      if (compared > 0) query.put("search_after", List.of(after));
      var response =
          remote.call("POST", BASE + ALIAS + "/_search?allow_partial_search_results=false", query);
      if (response.path("timed_out").asBoolean())
        throw new IllegalStateException("Audit timed out");
      var hits = response.path("hits").path("hits");
      var expected = rows(true, after);
      if (hits.size() != expected.size())
        throw new IllegalStateException("Projection size mismatch");
      if (expected.isEmpty()) return compared;
      for (int i = 0; i < hits.size(); i++) {
        var row = expected.get(i);
        var hit = hits.get(i);
        var encoded = remote.json.readTree(remote.json.writeValueAsString(document(row)));
        if (!row.get("id").toString().equals(hit.path("_id").asString())
            || !encoded.equals(hit.path("_source")))
          throw new IllegalStateException("Projection content mismatch");
        after = (UUID) row.get("id");
        compared++;
      }
    }
  }

  private static Map<String, Object> document(Map<String, Object> row) {
    var doc = new LinkedHashMap<>(row);
    doc.put("happened", ((java.sql.Timestamp) row.get("happened")).toInstant().toString());
    return doc;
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
