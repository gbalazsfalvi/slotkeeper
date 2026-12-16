package io.github.gbalazsfalvi.slotkeeper.intelligence;

import com.zaxxer.hikari.*;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/** Non-web composition root. The container receives only its own database credential. */
public final class Worker {
  private Worker() {}

  enum Role {
    WORKER,
    PUBLISHER
  }

  static Role role(String name) {
    return Role.valueOf(name.toUpperCase(Locale.ROOT));
  }

  /**
   * Start a dedicated analytics process without product routes or signing material.
   *
   * @param args process role or one-shot rebuild
   * @throws InterruptedException on process termination
   */
  public static void main(String[] args) throws InterruptedException {
    boolean audit = args.length == 1 && "audit".equals(args[0]);
    boolean rebuild = args.length == 1 && "rebuild".equals(args[0]);
    var role = role(rebuild || audit ? "worker" : args[0]);
    String name = role.name().toLowerCase(Locale.ROOT);
    var config = new HikariConfig();
    config.setJdbcUrl(
        "jdbc:postgresql://database:5432/slotkeeper?currentSchema=slotkeeper&connectTimeout=3&socketTimeout=30");
    config.setUsername("analytics_" + name);
    config.setPassword(System.getenv("ANALYTICS_PASSWORD"));
    config.setMaximumPoolSize(role == Role.WORKER ? 5 : 2);
    config.setMinimumIdle(1);
    config.setConnectionTimeout(4000);
    config.setConnectionInitSql("SET statement_timeout='15s'");
    var source = new HikariDataSource(config);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(source));
    var pipeline =
        new Pipeline(
            source, tx, JsonMapper.builder().build(), new Rejections(source), "kafka:9092", name);
    if (audit) {
      try (source) {
        System.out.println("Verified documents " + pipeline.index.audit());
      }
      return;
    }
    if (rebuild) {
      try (source) {
        pipeline.index.requestRebuild();
      }
      return;
    }
    var telemetry = new Telemetry(source);
    telemetry.observe(pipeline, role == Role.WORKER);
    if ("v2".equals(System.getenv("BOOKING_CONTRACT")))
      pipeline.connectBookings(telemetry, role == Role.WORKER);
    UUID id = UUID.randomUUID();
    Runtime.getRuntime()
        .addShutdownHook(
            new Thread(
                () -> {
                  telemetry.close();
                  pipeline.close();
                  source.close();
                }));
    if (role == Role.WORKER) {
      pipeline.schedule("broker", pipeline.relay::consume, 1200);
      pipeline.schedule("search", pipeline.index::sync, 150);
      pipeline.schedule("scoring", pipeline.scores::update, 40);
      pipeline.schedule("forest", pipeline.scores::enrich, 350);
      pipeline.schedule("retention", pipeline::prune, 3600000);
      pipeline.schedule("metrics", pipeline::metrics, 15000);
    } else {
      pipeline.schedule("publisher", pipeline::publish, 1200);
    }
    pipeline.schedule(
        "heartbeat",
        () -> {
          pipeline.db.update(
              """
        INSERT INTO analytics_nodes(id,role,heartbeat,healthy,lag,active,idle)
        VALUES(?,?,now(),?,?,?,?) ON CONFLICT(id) DO UPDATE SET heartbeat=now(),
        healthy=excluded.healthy,lag=excluded.lag,active=excluded.active,idle=excluded.idle
        """,
              id,
              name,
              pipeline.healthy() && (role == Role.PUBLISHER || pipeline.relay.lag.get() >= 0),
              pipeline.relay.lag.get(),
              source.getHikariPoolMXBean().getActiveConnections(),
              source.getHikariPoolMXBean().getIdleConnections());
          pipeline.db.update("DELETE FROM analytics_nodes WHERE heartbeat<now()-interval '1 day'");
        },
        3000);
    new CountDownLatch(1).await();
  }
}
