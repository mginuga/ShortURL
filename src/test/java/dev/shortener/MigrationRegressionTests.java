package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.shortener.domain.Link;
import dev.shortener.persistence.LinkRepository;
import dev.shortener.service.RedirectService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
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

  /**
   * NFR-12, AC-08.6: links and analytics written under V1 survive V2 unchanged, never expire, still
   * redirect and keep counting. The constraint added by V2 is enforced, and new links work.
   */
  @Test
  void v1DataSurvivesV2UnchangedAndStillRedirects() {
    migrateTo("1");
    // Representative V1-era data: an unvisited link, and a visited non-ASCII link with history
    // over two UTC days and µs timestamps.
    isolated
        .sql(
            """
            INSERT INTO short_link (short_code, original_url, created_at)
            VALUES ('Old0001', 'https://example.com/never-visited', '2026-11-01 08:00:00.000001+00')
            """)
        .update();
    isolated
        .sql(
            """
            INSERT INTO short_link
              (short_code, original_url, created_at, last_accessed_at, total_redirects)
            VALUES ('Old0002', 'https://example.com/café?q=日本', '2026-11-02 09:30:00.123456+00',
                    '2026-11-04 23:59:59.999999+00', 5)
            """)
        .update();
    isolated
        .sql(
            """
            INSERT INTO link_daily_stat (link_id, stat_date, redirect_count)
            SELECT id, d, c FROM short_link,
                   (VALUES (DATE '2026-11-03', 2), (DATE '2026-11-04', 3)) AS v(d, c)
            WHERE short_code = 'Old0002'
            """)
        .update();
    List<Map<String, Object>> linksBefore = links();
    List<Map<String, Object>> statsBefore = stats();

    migrateTo("2");

    assertThat(appliedVersions()).containsExactly("1", "2");
    assertThat(links()).isEqualTo(linksBefore); // codes, URLs, timestamps, totals unchanged
    assertThat(stats()).isEqualTo(statsBefore); // daily counts unchanged
    assertThat(
            isolated
                .sql("SELECT count(*) FROM short_link WHERE expires_at IS NULL")
                .query(Integer.class)
                .single())
        .isEqualTo(2); // no backfill: migrated links never expire

    // A migrated link still redirects and records analytics through the real service and SQL.
    RedirectService service =
        new RedirectService(
            new LinkRepository(isolated),
            Clock.fixed(Instant.parse("2027-06-01T12:00:00Z"), ZoneOffset.UTC),
            new SimpleMeterRegistry());
    Link link = service.redirect("Old0002", true);
    assertThat(link.redirectUri().toString())
        .isEqualTo("https://example.com/caf%C3%A9?q=%E6%97%A5%E6%9C%AC");
    assertThat(link.expiresAt()).isNull();
    assertThat(
            isolated
                .sql(
                    "SELECT total_redirects || ' ' || (last_accessed_at = TIMESTAMPTZ '2027-06-01 12:00:00+00')"
                        + " FROM short_link"
                        + " WHERE short_code = 'Old0002'")
                .query(String.class)
                .single())
        .isEqualTo("6 true"); // instant comparison: independent of the session time zone
    assertThat(
            isolated
                .sql(
                    "SELECT sum(redirect_count) FROM link_daily_stat d JOIN short_link l"
                        + " ON l.id = d.link_id WHERE l.short_code = 'Old0002'")
                .query(Long.class)
                .single())
        .isEqualTo(6); // total = Σ daily still holds

    // V2's constraint is enforced by the database itself.
    assertThatThrownBy(() ->
            isolated
                .sql(
                    "UPDATE short_link SET expires_at = created_at"
                        + " WHERE short_code = 'Old0001'")
                .update())
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("ck_short_link_expires_after_created");
    assertThatThrownBy(() ->
            isolated
                .sql(
                    "UPDATE short_link SET expires_at = created_at - INTERVAL '1 second'"
                        + " WHERE short_code = 'Old0001'")
                .update())
        .isInstanceOf(DataIntegrityViolationException.class);

    // New links work with and without expiry on the migrated schema.
    LinkRepository repository = new LinkRepository(isolated);
    Instant created = Instant.parse("2027-06-01T12:00:00Z");
    assertThat(repository.insertIfCodeFree("New0001", "https://example.com/n", created, null))
        .isPresent();
    assertThat(
            repository.insertIfCodeFree(
                "New0002", "https://example.com/e", created, created.plusSeconds(60)))
        .isPresent();
    assertThat(repository.findByShortCode("New0002").orElseThrow().expiresAt())
        .isEqualTo(created.plusSeconds(60));
  }

  private List<Map<String, Object>> links() {
    return isolated
        .sql(
            "SELECT id, short_code, original_url, created_at::text AS created_at,"
                + " last_accessed_at::text AS last_accessed_at, total_redirects"
                + " FROM short_link ORDER BY id")
        .query()
        .listOfRows();
  }

  private List<Map<String, Object>> stats() {
    return isolated
        .sql(
            "SELECT link_id, stat_date::text AS stat_date, redirect_count FROM link_daily_stat"
                + " ORDER BY link_id, stat_date")
        .query()
        .listOfRows();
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
