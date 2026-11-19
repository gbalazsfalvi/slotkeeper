package io.github.gbalazsfalvi.slotkeeper.support;

import com.zaxxer.hikari.HikariDataSource;

/** Bounded test-owner connections support one held fixture query plus one nested setup query. */
public final class FixtureOwners {
  private FixtureOwners() {}

  /**
   * Creates an owned lazy pool without changing product pools or retrying failed assertions.
   *
   * @param jdbcUrl owned disposable PostgreSQL address and schema
   * @param username fixture owner identity
   * @param password synthetic fixture credential
   * @return a two-connection owner pool; close it before stopping its database container
   */
  public static HikariDataSource open(String jdbcUrl, String username, String password) {
    var source = new HikariDataSource();
    source.setJdbcUrl(jdbcUrl);
    source.setUsername(username);
    source.setPassword(password);
    source.setMaximumPoolSize(2);
    source.setMinimumIdle(0);
    source.setConnectionTimeout(3000);
    source.setValidationTimeout(1000);
    source.setInitializationFailTimeout(-1);
    source.setAutoCommit(true);
    source.addDataSourceProperty("connectTimeout", "3");
    source.addDataSourceProperty("socketTimeout", "10");
    source.addDataSourceProperty("ApplicationName", "slotkeeper-fixture-owner");
    return source;
  }
}
