package io.github.gbalazsfalvi.slotkeeper.intelligence;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BookingContractTest {
  private final BookingContract contract = new BookingContract();
  private static final String WORKSPACE = "0164532d-98a5-43b0-8d1c-081b2670b330";
  private static final String MEMBER = "000000000000000000000123";
  static final String EVENT =
      """
  {"schemaVersion":2,"source":"slotkeeper","eventId":"7a59a226-f069-4dc1-9ae2-65c23003ecc1",
   "eventType":"HOLD_CREATED","occurredAt":"2026-01-02T10:00:00Z",
   "correlationId":"ca8cf50f-a8fc-49e7-9e45-8937ed1489db",
   "workspaceId":"0164532d-98a5-43b0-8d1c-081b2670b330","workspace":"Harbor Works",
   "memberReference":"000000000000000000000123",
   "roomId":"2c20c190-2267-4e8e-a6cd-11f8d95655b8","room":"Maple",
   "startAt":"2026-01-03T11:00:00Z","endAt":"2026-01-03T11:30:00Z","status":"HELD"}
  """;

  @Test
  void putsTheTransitionAndRoomFirstInTheLivePreviewRegardlessOfJsonbOrder() {
    var event = contract.decode(EVENT.getBytes(UTF_8));
    assertTrue(event.json().startsWith("{\"eventType\":\"HOLD_CREATED\",\"room\":\"Maple\","));
    assertEquals(BookingContract.JSON.readTree(EVENT), BookingContract.JSON.readTree(event.json()));
  }

  @Test
  void acceptsAllBookingTransitionsAndValidatesTheKey() {
    for (var pair :
        java.util.Map.of(
                "HOLD_CREATED",
                "HELD",
                "CONFIRMED",
                "CONFIRMED",
                "CANCELLED",
                "CANCELLED",
                "EXPIRED",
                "EXPIRED")
            .entrySet()) {
      var bytes =
          EVENT
              .replace("HOLD_CREATED", pair.getKey())
              .replace("HELD", pair.getValue())
              .getBytes(UTF_8);
      assertEquals(WORKSPACE + ":" + MEMBER, contract.decode(bytes).key());
    }
  }

  @Test
  void rejectsInvalidSchemaAndAmbiguousOrUnboundedJson() {
    for (String invalid :
        java.util.List.of(
            EVENT + "{}",
            EVENT.replace("HELD", "CANCELLED"),
            EVENT.replace("11:30", "11:31"),
            EVENT.replace("Maple", ""),
            EVENT.replace("Maple", "a".repeat(81)),
            EVENT.replace("2,", "3,"),
            EVENT.replace("2,", "\"2\","),
            EVENT.replace("2,", "2,\"schemaVersion\":2,"),
            EVENT.replace("2,", "2,\"unlisted\":true,"),
            EVENT.replace(MEMBER, "alex"),
            EVENT.replace("2026-01-02", "not-a-date"),
            "{}",
            "x".repeat(9000))) {
      assertThrows(BookingContract.Invalid.class, () -> contract.decode(invalid.getBytes(UTF_8)));
    }
    assertThrows(BookingContract.Invalid.class, () -> contract.decode(null));
  }
}
