package io.github.gbalazsfalvi.slotkeeper.intelligence;

import java.util.Map;

/**
 * Resolve the exact bundled contract once per connection, never trust an arbitrary latest version.
 */
final class BookingRegistry {
  private static final String BASE = "http://schema-registry:8081/";
  private static final String SUBJECT = BookingContract.SUBJECT;
  private final Remote remote = new Remote(BookingContract.JSON);
  private final Map<String, String> definition;

  BookingRegistry(BookingContract contract) {
    definition = Map.of("schemaType", "JSON", "schema", contract.schema);
  }

  int register() {
    remote.call("PUT", BASE + "config/" + SUBJECT, Map.of("compatibility", "FULL_TRANSITIVE"));
    int registered =
        remote
            .call("POST", BASE + "subjects/" + SUBJECT + "/versions", definition)
            .path("id")
            .asInt();
    if (registered != lookup()) throw new IllegalStateException("Registry contract mismatch");
    return registered;
  }

  int lookup() {
    var found = remote.call("POST", BASE + "subjects/" + SUBJECT, definition);
    int id = found.path("id").asInt();
    if (id <= 0
        || !"JSON".equals(found.path("schemaType").asString())
        || !BookingContract.JSON
            .readTree(found.path("schema").asString())
            .equals(BookingContract.JSON.readTree(definition.get("schema"))))
      throw new IllegalStateException("Unexpected registered schema");
    return id;
  }
}
