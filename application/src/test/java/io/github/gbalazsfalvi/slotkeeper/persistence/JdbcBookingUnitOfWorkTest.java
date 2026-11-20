package io.github.gbalazsfalvi.slotkeeper.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.zaxxer.hikari.HikariDataSource;
import java.lang.reflect.*;
import java.sql.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Real database checks for bounded transaction setup and connection-local timeout ownership. */
@Tag("docker")
class JdbcBookingUnitOfWorkTest {
  private static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer(
              org.testcontainers.utility.DockerImageName.parse(
                      "postgres:18.7@sha256:2ea8630df176ad090ec92136dee850397c5af8781e4bcf2e4162593691c61bbc")
                  .asCompatibleSubstituteFor("postgres"))
          .withCreateContainerCmdModifier(
              command ->
                  command
                      .getHostConfig()
                      .withPortBindings(
                          new com.github.dockerjava.api.model.PortBinding(
                              com.github.dockerjava.api.model.Ports.Binding.bindIpAndPort(
                                  "127.0.0.1", 0),
                              new com.github.dockerjava.api.model.ExposedPort(5432))))
          .withDatabaseName("slotkeeper_transaction_setup");
  private static DriverManagerDataSource runtime;

  @BeforeAll
  static void database() {
    POSTGRES.start();
    var owner =
        new DriverManagerDataSource(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    new JdbcTemplate(owner).execute("CREATE ROLE slotkeeper_app LOGIN PASSWORD 'local-test-only'");
    runtime =
        new DriverManagerDataSource(POSTGRES.getJdbcUrl(), "slotkeeper_app", "local-test-only");
  }

  @AfterAll
  static void stop() {
    POSTGRES.stop();
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void transactionTimeoutsUseOneExecutionAndDoNotLeak(boolean rollback) {
    try (var pool = new HikariDataSource();
        var clock = new DatabaseTime(runtime)) {
      pool.setJdbcUrl(runtime.getUrl());
      pool.setUsername(runtime.getUsername());
      pool.setPassword(runtime.getPassword());
      pool.setMaximumPoolSize(1);
      pool.setMinimumIdle(0);
      pool.setConnectionTimeout(4000);
      pool.setPoolName("slotkeeper-transaction-timeouts");
      // Distinct session defaults make leaking a transaction-local override observable.
      pool.setConnectionInitSql(
          "SELECT set_config('lock_timeout','3s',false), "
              + "set_config('statement_timeout','7s',false)");
      var source = new CountingStatements(pool);
      var queries = new JdbcTemplate(source);
      String settings =
          "SELECT pg_backend_pid() AS backend, current_setting('lock_timeout') AS lock_limit, "
              + "current_setting('statement_timeout') AS statement_limit";
      var before = queries.queryForMap(settings);
      assertEquals("3s", before.get("lock_limit"));
      assertEquals("7s", before.get("statement_limit"));
      source.executions.set(0);
      var setupExecutions = new AtomicInteger();
      var expectedRollback = new IllegalStateException("Deliberate transaction rollback.");
      try (var unit = new JdbcBookingUnitOfWork(source, clock)) {
        Executable operation =
            () ->
                unit.execute(
                    transaction -> {
                      setupExecutions.set(source.executions.get());
                      var active = queries.queryForMap(settings);
                      assertEquals(before.get("backend"), active.get("backend"));
                      assertEquals("5s", active.get("lock_limit"));
                      assertEquals("10s", active.get("statement_limit"));
                      if (rollback) throw expectedRollback;
                      return "committed";
                    });
        if (rollback)
          assertSame(expectedRollback, assertThrows(IllegalStateException.class, operation));
        else assertDoesNotThrow(operation);
      }
      assertEquals(
          before,
          queries.queryForMap(settings),
          "Local overrides must not leak to the next pool borrower.");
      assertEquals(
          1, setupExecutions.get(), "Prepare both local timeouts with one JDBC execution.");
    }
  }

  /** Transparently counts actual application statement executions against the real database. */
  private static final class CountingStatements extends DelegatingDataSource {
    private final AtomicInteger executions = new AtomicInteger();

    private CountingStatements(DataSource source) {
      super(source);
    }

    @Override
    public Connection getConnection() throws SQLException {
      return observe(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
      return observe(super.getConnection(username, password));
    }

    private Connection observe(Connection connection) {
      return (Connection)
          Proxy.newProxyInstance(
              Connection.class.getClassLoader(),
              new Class<?>[] {Connection.class},
              (proxy, method, arguments) -> {
                Object value = invoke(connection, method, arguments);
                return value instanceof Statement statement ? observe(statement) : value;
              });
    }

    private Statement observe(Statement statement) {
      Class<?> type =
          statement instanceof CallableStatement
              ? CallableStatement.class
              : statement instanceof PreparedStatement ? PreparedStatement.class : Statement.class;
      return (Statement)
          Proxy.newProxyInstance(
              Statement.class.getClassLoader(),
              new Class<?>[] {type},
              (proxy, method, arguments) -> {
                if (method.getName().startsWith("execute")) executions.incrementAndGet();
                return invoke(statement, method, arguments);
              });
    }

    private static Object invoke(Object target, Method method, Object[] arguments)
        throws Throwable {
      try {
        return method.invoke(target, arguments);
      } catch (InvocationTargetException failure) {
        throw failure.getCause();
      }
    }
  }
}
