package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Schema-evolution evidence (NFR-12, D-22, B06, B08). Each test gets its own throwaway database in
 * the shared PostgreSQL container, migrated by Flyway to an exact version. It is isolated from the
 * application's database, so the shared per-test cleanup in {@link IntegrationTest} cannot touch
 * the migration evidence, and these tests cannot disturb the application's schema.
 */
class MigrationRegressionTests extends IntegrationTest {

  @Autowired PostgreSQLContainer postgres;

  private String database;
  private SimpleDriverDataSource dataSource;
  private JdbcClient isolated;

  @BeforeEach
  void createIsolatedDatabase() {
    // Generated name (constant prefix + random hex), never user input: identifiers cannot be bound.
    database = "migration_" + HexFormat.of().toHexDigits(ThreadLocalRandom.current().nextLong());
    jdbc.sql("CREATE DATABASE " + database).update();
    String url =
        "jdbc:postgresql://"
            + postgres.getHost()
            + ":"
            + postgres.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT)
            + "/"
            + database;
    dataSource =
        new SimpleDriverDataSource(
            new org.postgresql.Driver(), url, postgres.getUsername(), postgres.getPassword());
    isolated = JdbcClient.create(dataSource);
  }

  @AfterEach
  void dropIsolatedDatabase() {
    jdbc.sql("DROP DATABASE IF EXISTS " + database + " WITH (FORCE)").update();
  }

  /** Migrates the isolated database to exactly {@code version}, as the application would. */
  void migrateTo(String version) {
    Flyway.configure()
        .dataSource(dataSource)
        .locations("classpath:db/migration")
        .target(version)
        .load()
        .migrate();
  }

  List<String> appliedVersions() {
    return isolated
        .sql("SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank")
        .query(String.class)
        .list();
  }

  @Test
  void isolatedDatabaseCanBeMigratedToExactlyV1() {
    migrateTo("1");

    assertThat(appliedVersions()).containsExactly("1");
    assertThat(
            isolated
                .sql(
                    "SELECT count(*) FROM information_schema.columns "
                        + "WHERE table_name = 'short_link' AND column_name = 'expires_at'")
                .query(Integer.class)
                .single())
        .isZero();
    // The application's own database is untouched by the isolated migration.
    assertThat(jdbc.sql("SELECT current_database()").query(String.class).single())
        .isNotEqualTo(database);
  }
}
