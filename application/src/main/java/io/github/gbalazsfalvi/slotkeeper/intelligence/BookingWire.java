package io.github.gbalazsfalvi.slotkeeper.intelligence;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;

/** Plain UTF-8 JSON with a decimal Registry ID header, not Confluent binary framing. */
final class BookingWire {
  private static final String ATTEMPT = "delivery-attempt";
  private static final String ORIGIN = "source-position";
  private static final String READY = "retry-after-ms";
  private final int schema;
  private final BookingContract contract;

  record Delivery(BookingContract.Event event, int attempt, String origin, long due) {}

  BookingWire(BookingContract contract, int schema) {
    this.contract = contract;
    this.schema = schema;
  }

  ProducerRecord<byte[], byte[]> message(String topic, BookingContract.Event event) {
    var record =
        new ProducerRecord<>(topic, event.key().getBytes(US_ASCII), event.json().getBytes(UTF_8));
    record
        .headers()
        .add(BookingContract.SCHEMA_HEADER, Integer.toString(schema).getBytes(US_ASCII));
    return record;
  }

  ProducerRecord<byte[], byte[]> retry(DeliveryPlan plan, Delivery d, long now) {
    int next = d.attempt() + 1;
    var record = message(plan.retry(), d.event());
    record.headers().add(ORIGIN, d.origin().getBytes(US_ASCII));
    record.headers().add(ATTEMPT, Integer.toString(next).getBytes(US_ASCII));
    record.headers().add(READY, Long.toString(now + DeliveryPlan.delay(next)).getBytes(US_ASCII));
    return record;
  }

  Delivery read(ConsumerRecord<byte[], byte[]> record, DeliveryPlan plan, long now) {
    if (!Integer.toString(schema).equals(header(record, BookingContract.SCHEMA_HEADER)))
      throw new BookingContract.Invalid();
    var event = contract.decode(record.value());
    if (!Arrays.equals(record.key(), event.key().getBytes(US_ASCII)))
      throw new BookingContract.Invalid();
    if (record.topic().equals(BookingContract.TOPIC))
      return new Delivery(event, 0, position(record), 0);
    if (!record.topic().equals(plan.retry())) throw new BookingContract.Invalid();
    String origin = header(record, ORIGIN);
    String number = header(record, ATTEMPT);
    String timestamp = header(record, READY);
    if (!origin.matches("[0-2]:[0-9]{1,19}")
        || !number.matches("[1-3]")
        || !timestamp.matches("[0-9]{1,15}")) throw new BookingContract.Invalid();
    long due = Long.parseLong(timestamp);
    if (due > now + 10000) throw new BookingContract.Invalid();
    return new Delivery(event, Integer.parseInt(number), origin, due);
  }

  // Never copy untrusted headers, input bytes, exception messages or member identifiers to a DLT.
  ProducerRecord<byte[], byte[]> dead(
      DeliveryPlan plan, ConsumerRecord<byte[], byte[]> input, Delivery delivery, String reason) {
    var body = new LinkedHashMap<String, Object>();
    String origin = delivery == null ? position(input) : delivery.origin();
    body.put("sourceTopic", delivery == null ? input.topic() : BookingContract.TOPIC);
    body.put("sourcePosition", origin);
    body.put("consumerGroup", plan.group());
    body.put("reason", reason);
    body.put("attempts", delivery == null ? 1 : delivery.attempt() + 1);
    if (delivery != null) body.put("eventId", delivery.event().id());
    String key = body.get("sourceTopic") + ":" + origin;
    return new ProducerRecord<>(
        plan.dead(), key.getBytes(US_ASCII), BookingContract.JSON.writeValueAsBytes(body));
  }

  private static String position(ConsumerRecord<byte[], byte[]> record) {
    return record.partition() + ":" + record.offset();
  }

  private static String header(ConsumerRecord<byte[], byte[]> record, String name) {
    var values = record.headers().headers(name).iterator();
    if (!values.hasNext()) throw new BookingContract.Invalid();
    var bytes = values.next().value();
    if (bytes == null || bytes.length > 32 || values.hasNext()) throw new BookingContract.Invalid();
    return new String(bytes, US_ASCII);
  }
}
