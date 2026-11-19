package io.github.gbalazsfalvi.slotkeeper.issuer;

import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Fixed batch/time limits retain live authority while avoiding an indefinite grant history. */
@Component
@ConditionalOnProperty(
    name = "slotkeeper.issuer-maintenance-enabled",
    havingValue = "true",
    matchIfMissing = true)
public final class GrantMaintenance {
  private static final org.slf4j.Logger LOG =
      org.slf4j.LoggerFactory.getLogger(GrantMaintenance.class);
  private final JdbcTemplate sql;

  /**
   * Installs only issuer-role cleanup capabilities.
   *
   * @param source bounded issuer connections
   */
  public GrantMaintenance(DataSource source) {
    sql = new JdbcTemplate(source);
  }

  /** Removes at most 200 grants older than 24 decision hours; busy rows are skipped. */
  @Scheduled(fixedDelay = 60000, initialDelay = 60000)
  public void sweep() {
    try {
      sql.queryForObject("SELECT slotkeeper.observe_admission_time()", java.sql.Timestamp.class);
      sql.queryForObject("SELECT slotkeeper.purge_admission_grants()", Integer.class);
    } catch (org.springframework.dao.DataAccessException unavailable) {
      LOG.warn("Grant retention deferred: database temporarily unavailable.");
    }
  }
}
