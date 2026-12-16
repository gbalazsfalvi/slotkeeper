package io.github.gbalazsfalvi.slotkeeper.intelligence;

import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.gbalazsfalvi.slotkeeper.alerts.AlertKafkaClients;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.springframework.jdbc.core.JdbcTemplate;

/** Outbox lease survives a JVM exit. An acknowledgement can be replayed after a crash. */
final class BookingPublisher {
  private final JdbcTemplate db;
  private final BookingContract contract;

  BookingPublisher(JdbcTemplate db, BookingContract contract) {
    this.db = db;
    this.contract = contract;
  }

  void run(Runnable online) throws Exception {
    var clients =
        new AlertKafkaClients("kafka:9092", BookingContract.TOPIC, "slotkeeper.publisher.v2");
    clients.ensureTopic();
    var wire = new BookingWire(contract, new BookingRegistry(contract).register());
    try (var producer = clients.producer()) {
      while (!Thread.currentThread().isInterrupted()) {
        var batch =
            db.query(
                """
           UPDATE analytics_events SET due=now()+interval '30 seconds'
           WHERE id IN (SELECT id FROM analytics_events WHERE envelope IS NOT NULL AND published IS NULL
             AND due<=now() ORDER BY due,id LIMIT 512 FOR UPDATE SKIP LOCKED)
           RETURNING envelope::text
           """,
                (rs, n) -> contract.decode(rs.getString(1).getBytes(UTF_8)));
        var pending =
            batch.stream().map(e -> producer.send(wire.message(BookingContract.TOPIC, e))).toList();
        for (var result : pending) result.get(10, TimeUnit.SECONDS);
        if (!batch.isEmpty())
          db.batchUpdate(
              "UPDATE analytics_events SET published=clock_timestamp() WHERE id=? AND published IS NULL",
              batch.stream().map(e -> new Object[] {e.id()}).toList());
        online.run();
        if (batch.isEmpty()) Thread.sleep(150);
      }
    }
  }
}
