package io.github.gbalazsfalvi.slotkeeper.intelligence;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;

class BookingWireTest {
  private final BookingContract contract = new BookingContract();
  private final BookingContract.Event event =
      contract.decode(BookingContractTest.EVENT.getBytes(UTF_8));
  private final BookingWire wire = new BookingWire(contract, 31);
  private final DeliveryPlan plan = DeliveryPlan.RISK;

  private ConsumerRecord<byte[], byte[]> record(ProducerRecord<byte[], byte[]> input) {
    var r = new ConsumerRecord<>(input.topic(), 1, 42, input.key(), input.value());
    input.headers().forEach(r.headers()::add);
    return r;
  }

  @Test
  void plainJsonAndSourcePositionSurviveAllRetryHops() {
    var raw = wire.message(BookingContract.TOPIC, event);
    assertEquals('{', raw.value()[0]);
    var initial = record(raw);
    var d = wire.read(initial, plan, 5000);
    for (int i = 1; i <= 3; i++) {
      var next = wire.retry(plan, d, 5000);
      assertArrayEquals(raw.key(), next.key());
      assertArrayEquals(raw.value(), next.value());
      d = wire.read(record(next), plan, 5000);
      assertEquals("1:42", d.origin());
      assertEquals(5000 + DeliveryPlan.delay(i), d.due());
      assertEquals(i, d.attempt());
    }
    var dead =
        BookingContract.JSON.readTree(wire.dead(plan, initial, d, "HANDOFF_EXHAUSTED").value());
    assertEquals(4, dead.get("attempts").asInt());
    assertFalse(dead.has("memberReference"));
  }

  @Test
  void rejectsDuplicateUnknownAndMissingSchemaIdsAndForeignKeys() {
    var r = record(wire.message(BookingContract.TOPIC, event));
    assertThrows(
        BookingContract.Invalid.class, () -> new BookingWire(contract, 42).read(r, plan, 0));
    r.headers().add(BookingContract.SCHEMA_HEADER, "31".getBytes(UTF_8));
    assertThrows(BookingContract.Invalid.class, () -> wire.read(r, plan, 0));
    r.headers().remove(BookingContract.SCHEMA_HEADER);
    assertThrows(BookingContract.Invalid.class, () -> wire.read(r, plan, 0));
    var other = record(wire.message(BookingContract.TOPIC, event));
    other.key()[0] = '9';
    assertThrows(BookingContract.Invalid.class, () -> wire.read(other, plan, 0));
  }

  @Test
  void rejectsUnboundedDelaysAndForeignRoutes() {
    var d = wire.read(record(wire.message(BookingContract.TOPIC, event)), plan, 5000);
    var r = record(wire.retry(plan, d, 10000000));
    assertThrows(BookingContract.Invalid.class, () -> wire.read(r, plan, 0));
    assertThrows(BookingContract.Invalid.class, () -> wire.read(r, DeliveryPlan.SEARCH, 10000000));
  }
}
