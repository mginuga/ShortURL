package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.OffsetDateTime;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * MVP 1 walking skeleton: context, real PostgreSQL, Flyway V1, schema constraints, timeouts and
 * health exposure (NFR-03, NFR-09, NFR-11, NFR-12; D-22, D-26, D-28, D-30).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class WalkingSkeletonIntegrationTests {

  private static final HttpClient HTTP = HttpClient.newHttpClient();

  @Autowired JdbcClient jdbc;
  @Autowired DataSource dataSource;
  @Autowired Environment environment;

  @BeforeEach
  void cleanTables() {
    jdbc.sql("DELETE FROM link_daily_stat").update();
    jdbc.sql("DELETE FROM short_link").update();
  }

  // --- database, migration, configuration ---------------------------------------------------

  @Test
  void databaseIsReachableAndIsPostgres18() {
    String version = jdbc.sql("SHOW server_version").query(String.class).single();
    assertThat(version).startsWith("18.");
  }

  @Test
  void flywayAppliedV1Successfully() {
    List<String> applied =
        jdbc.sql("SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank")
            .query(String.class)
            .list();
    assertThat(applied).containsExactly("1");
  }

  @Test
  void bothV1TablesExistAndExpiryIsNotYetPresent() {
    List<String> tables =
        jdbc.sql(
                "SELECT table_name FROM information_schema.tables "
                    + "WHERE table_schema = 'public' AND table_name IN ('short_link','link_daily_stat') "
                    + "ORDER BY table_name")
            .query(String.class)
            .list();
    assertThat(tables).containsExactly("link_daily_stat", "short_link");

    Integer expiresAt =
        jdbc.sql(
                "SELECT count(*) FROM information_schema.columns "
                    + "WHERE table_name = 'short_link' AND column_name = 'expires_at'")
            .query(Integer.class)
            .single();
    assertThat(expiresAt).isZero(); // FR-08 arrives with Flyway V2 in brownfield (H-03)
  }

  @Test
  void statementTimeoutIsActiveOnApplicationConnections() {
    String timeout = jdbc.sql("SHOW statement_timeout").query(String.class).single();
    assertThat(timeout).isEqualTo("2s"); // D-28 starting value
  }

  @Test
  void statementTimeoutCancelsLongStatement() {
    assertThatThrownBy(() -> jdbc.sql("SELECT pg_sleep(3)").query().singleRow())
        .hasMessageContaining("statement timeout");
  }

  @Test
  void hikariPoolUsesApprovedStartingValues() {
    HikariDataSource hikari = (HikariDataSource) dataSource;
    assertThat(hikari.getMaximumPoolSize()).isEqualTo(10);
    assertThat(hikari.getConnectionTimeout()).isEqualTo(2000L);
    assertThat(hikari.getDataSourceProperties())
        .containsEntry("connectTimeout", "2")
        .containsEntry("socketTimeout", "5");
  }

  // --- schema constraints (V1) ---------------------------------------------------------------

  @Test
  void validLinkRowIsAcceptedWithDefaults() {
    insertLink("Ab3dE9z");
    Long total =
        jdbc.sql("SELECT total_redirects FROM short_link WHERE short_code = 'Ab3dE9z'")
            .query(Long.class)
            .single();
    assertThat(total).isZero();
  }

  @Test
  void duplicateShortCodeIsRejected() {
    insertLink("Ab3dE9z");
    assertThatThrownBy(() -> insertLink("Ab3dE9z"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void shortCodesAreCaseSensitive() {
    insertLink("abcdefg");
    insertLink("ABCDEFG");
    assertThat(jdbc.sql("SELECT count(*) FROM short_link").query(Integer.class).single())
        .isEqualTo(2);
  }

  @ParameterizedTest
  @ValueSource(strings = {"abc", "abcdef", "abcdefgh", "abc-efg", "abc efg", "ab_defg"})
  void nonBase62OrWrongLengthShortCodeIsRejected(String code) {
    assertThatThrownBy(() -> insertLink(code)).isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void negativeTotalRedirectsIsRejected() {
    insertLink("Ab3dE9z");
    assertThatThrownBy(() ->
            jdbc.sql("UPDATE short_link SET total_redirects = -1 WHERE short_code = 'Ab3dE9z'")
                .update())
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void dailyStatRequiresExistingLinkAndNonNegativeCount() {
    assertThatThrownBy(() ->
            jdbc.sql(
                    "INSERT INTO link_daily_stat (link_id, stat_date, redirect_count) "
                        + "VALUES (999999, DATE '2026-12-02', 1)")
                .update())
        .isInstanceOf(DataIntegrityViolationException.class);

    long id = insertLink("Ab3dE9z");
    assertThatThrownBy(() ->
            jdbc.sql(
                    "INSERT INTO link_daily_stat (link_id, stat_date, redirect_count) "
                        + "VALUES (:id, DATE '2026-12-02', -1)")
                .param("id", id)
                .update())
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  // --- HTTP exposure -------------------------------------------------------------------------

  @Test
  void healthIsUpAndHidesDetails() throws Exception {
    HttpResponse<String> response = get("/actuator/health");
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body())
        .contains("\"status\":\"UP\"")
        .doesNotContain("components")
        .doesNotContain("details");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/actuator",
        "/actuator/env",
        "/actuator/beans",
        "/actuator/metrics",
        "/actuator/info"
      })
  void otherActuatorEndpointsAreNotExposed(String path) throws Exception {
    assertThat(get(path).statusCode()).isEqualTo(404);
  }

  // --- helpers -------------------------------------------------------------------------------

  private long insertLink(String code) {
    return jdbc.sql(
            "INSERT INTO short_link (short_code, original_url, created_at) "
                + "VALUES (:code, 'https://example.com/a', :createdAt) RETURNING id")
        .param("code", code)
        .param("createdAt", OffsetDateTime.parse("2026-12-02T00:00:00Z"))
        .query(Long.class)
        .single();
  }

  private HttpResponse<String> get(String path) throws Exception {
    String port = environment.getRequiredProperty("local.server.port");
    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
    return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
  }
}
