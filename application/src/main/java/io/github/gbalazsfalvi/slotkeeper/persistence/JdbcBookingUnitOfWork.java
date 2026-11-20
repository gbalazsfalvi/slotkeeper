package io.github.gbalazsfalvi.slotkeeper.persistence;

import io.github.gbalazsfalvi.slotkeeper.core.reservation.*;
import java.util.Objects;
import java.util.function.Function;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A real database transaction owns every lock, event and retry receipt for one business decision.
 */
public final class JdbcBookingUnitOfWork implements BookingUnitOfWork, AutoCloseable {
  private final JdbcTemplate sql;
  private final DatabaseTime clock;
  private final boolean ownsClock;
  private final TransactionTemplate transactions;

  /**
   * Uses one transaction manager and owns an independent clock; close this standalone adapter.
   *
   * @param source runtime-role connections
   */
  public JdbcBookingUnitOfWork(DataSource source) {
    this(source, new DatabaseTime(source), true);
  }

  /**
   * Shares the runtime clock budget while business work retains its own transaction.
   *
   * @param source primary runtime-role connections
   * @param clock independent durable time observations
   */
  public JdbcBookingUnitOfWork(DataSource source, DatabaseTime clock) {
    this(source, clock, false);
  }

  private JdbcBookingUnitOfWork(DataSource source, DatabaseTime clock, boolean ownsClock) {
    this.clock = Objects.requireNonNull(clock);
    this.ownsClock = ownsClock;
    sql = new JdbcTemplate(source);
    transactions = new TransactionTemplate(new JdbcTransactionManager(source));
    transactions.setTimeout(15);
  }

  @Override
  public <T> T execute(Function<BookingTransaction, T> work) {
    return transactions.execute(
        status -> {
          // One statement sets both transaction-local limits; commit/rollback restores the session.
          sql.execute(
              "SELECT set_config('lock_timeout','5s',true), "
                  + "set_config('statement_timeout','10s',true)");
          return Objects.requireNonNull(work.apply(new JdbcBookingTransaction(sql, clock)));
        });
  }

  /** Closes an owned clock; a supplied shared clock remains the caller's responsibility. */
  @Override
  public void close() {
    if (ownsClock) clock.close();
  }
}
