package io.github.gbalazsfalvi.slotkeeper.intelligence;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

/** One closed, flat JSON Schema. Reject unsupported schema constructs on startup. */
final class BookingContract {
  static final String TOPIC = "slotkeeper.booking-events.v2";
  static final String SUBJECT = TOPIC + "-value";
  static final String SCHEMA_HEADER = "slotkeeper-schema-id";
  static final JsonMapper JSON =
      JsonMapper.builder()
          .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
          .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
          .build();
  final String schema;
  private final Map<String, Field> fields = new LinkedHashMap<>();

  record Event(UUID id, String key, String json) {}

  static final class Invalid extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;

    Invalid() {
      super("Invalid booking envelope");
    }
  }

  BookingContract() {
    try (var stream = BookingContract.class.getResourceAsStream("/events/booking-v2.json")) {
      schema = new String(Objects.requireNonNull(stream).readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException ex) {
      throw new UncheckedIOException(ex);
    }
    var root = JSON.readTree(schema);
    var required = new HashSet<String>();
    root.path("required").forEach(n -> required.add(n.asString()));
    root.path("properties")
        .properties()
        .forEach(e -> fields.put(e.getKey(), new Field(e.getValue())));
    if (!required.equals(fields.keySet())
        || !"object".equals(root.path("type").asString())
        || !root.path("additionalProperties").isBoolean()
        || root.path("additionalProperties").asBoolean()
        || !Set.of("$schema", "title", "type", "additionalProperties", "required", "properties")
            .containsAll(root.propertyNames()))
      throw new IllegalStateException("Unsupported booking contract");
  }

  private static final class Field {
    final JsonNode definition;
    final Pattern pattern;

    Field(JsonNode rule) {
      definition = rule;
      if (!Set.of("type", "enum", "pattern", "format", "minLength", "maxLength")
              .containsAll(rule.propertyNames())
          || !Set.of("integer", "string").contains(rule.path("type").asString())
          || (rule.has("format") && !"date-time".equals(rule.path("format").asString())))
        throw new IllegalStateException("Unknown field constraint");
      pattern = rule.has("pattern") ? Pattern.compile(rule.path("pattern").asString()) : null;
    }

    void check(JsonNode value) {
      if ("integer".equals(definition.path("type").asString())) {
        if (!value.isIntegralNumber()) throw new Invalid();
      } else {
        if (!value.isString()) throw new Invalid();
        String s = value.asString();
        int length = s.codePointCount(0, s.length());
        if (length < definition.path("minLength").asInt(0)
            || length > definition.path("maxLength").asInt(8192)
            || (pattern != null && !pattern.matcher(s).matches())) throw new Invalid();
        if (definition.has("format")) Instant.parse(s);
      }
      if (definition.has("enum")) {
        for (var allowed : definition.path("enum")) if (allowed.equals(value)) return;
        throw new Invalid();
      }
    }
  }

  Event decode(byte[] bytes) {
    if (bytes == null || bytes.length == 0 || bytes.length > 8192) throw new Invalid();
    try {
      var node = JSON.readTree(bytes);
      if (!node.isObject() || node.size() != fields.size()) throw new Invalid();
      fields.forEach((key, rule) -> rule.check(node.path(key)));
      String type = node.path("eventType").asString();
      String status = "HOLD_CREATED".equals(type) ? "HELD" : type;
      if (!status.equals(node.path("status").asString())
          || !Instant.parse(node.path("startAt").asString())
              .plusSeconds(1800)
              .equals(Instant.parse(node.path("endAt").asString()))) throw new Invalid();
      // JSONB does not preserve key order. Lead with the transition in narrow Kafka previews.
      var ordered = JSON.createObjectNode();
      for (String key :
          List.of(
              "eventType", "room", "memberReference", "startAt", "endAt", "status", "workspace"))
        ordered.set(key, node.get(key));
      fields.keySet().forEach(key -> ordered.set(key, node.get(key)));
      return new Event(
          UUID.fromString(node.path("eventId").asString()),
          node.path("workspaceId").asString() + ":" + node.path("memberReference").asString(),
          JSON.writeValueAsString(ordered));
    } catch (RuntimeException malformed) {
      throw new Invalid();
    }
  }
}
