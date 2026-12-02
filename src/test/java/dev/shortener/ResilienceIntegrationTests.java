package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.shortener.service.RedirectService;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.QueryTimeoutException;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;

/**
 * Failure isolation (H-04, D-06, X-02) and database unavailability (AC-10.4, D-29) against the real
 * PostgreSQL container. Timings are recorded as evidence; they are not guaranteed deadlines.
 */
class ResilienceIntegrationTests extends IntegrationTest {

  @Autowired MeterRegistry meterRegistry;
  @Autowired PostgreSQLContainer postgres;

  /**
   * A second session holds the link's row lock, so the analytics UPDATE must wait until the 2 s
   * {@code statement_timeout} cancels it (X-02). The redirect is still served and nothing is
   * counted.
   */
  @Test
  void analyticsTimeoutStillRedirectsLeavesCountsUnchangedAndIncrementsFailureMetric()
      throws Exception {
    String code = createLink("https://example.com/locked");
    long id =
        jdbc.sql("SELECT id FROM short_link WHERE short_code = :c")
            .param("c", code)
            .query(Long.class)
            .single();
    double failuresBefore = analyticsFailures();

    HttpResponse<String> response;
    Duration elapsed;
    try (Connection locker = lockRow(id)) {
      long start = System.nanoTime();
      response = httpGet("/r/" + code);
      elapsed = Duration.ofNanos(System.nanoTime() - start);
      locker.rollback();
    }
    System.out.println(
        "EVIDENCE lock-timeout redirect: status="
            + response.statusCode()
            + " elapsedMs="
            + elapsed.toMillis());

    assertThat(response.statusCode()).isEqualTo(302);
    assertThat(response.headers().firstValue("Location")).hasValue("https://example.com/locked");
    // It waited for the lock (proving the write was attempted) and was cut off by the timeout.
    assertThat(elapsed).isBetween(Duration.ofMillis(1_500), Duration.ofMillis(4_500));
    assertThat(analyticsFailures() - failuresBefore).isEqualTo(1.0);
    JsonNode analytics = getJson("/api/v1/urls/" + code + "/analytics");
    assertThat(analytics.get("totalRedirects").asLong()).isZero();
    assertThat(analytics.get("daily").size()).isZero();
    assertThat(getJson("/api/v1/urls/" + code).get("lastAccessedAt").isNull()).isTrue();

    // Once the lock is gone, counting resumes.
    assertThat(httpGet("/r/" + code).statusCode()).isEqualTo(302);
    assertThat(getJson("/api/v1/urls/" + code).get("totalRedirects").asLong()).isEqualTo(1);
  }

  /**
   * B11 / FV-04: the real translation, not a mock. When PostgreSQL cancels the analytics statement
   * (SQLSTATE 57014, {@code statement_timeout}), Spring raises {@link QueryTimeoutException}. The
   * redirect path therefore logs the sanitized category {@code timeout}, and the same exception on
   * a read path maps to 503 (D-29).
   */
  @Test
  @ExtendWith(OutputCaptureExtension.class)
  void realStatementTimeoutTranslatesToQueryTimeoutExceptionAndTimeoutCategory(
      CapturedOutput output) throws Exception {
    String code = createLink("https://example.com/timeout-translation");
    long id =
        jdbc.sql("SELECT id FROM short_link WHERE short_code = :c")
            .param("c", code)
            .query(Long.class)
            .single();

    Throwable thrown;
    try (Connection locker = lockRow(id)) {
      thrown =
          catchThrowable(
              () -> linkRepository.recordRedirect(id, Instant.EPOCH, LocalDate.of(2026, 12, 2)));
      assertThat(httpGet("/r/" + code).statusCode()).isEqualTo(302);
      locker.rollback();
    }

    System.out.println(
        "EVIDENCE timeout translation: "
            + thrown.getClass().getName()
            + " sqlState="
            + (thrown.getCause() instanceof SQLException sql ? sql.getSQLState() : "n/a"));
    assertThat(thrown).isInstanceOf(QueryTimeoutException.class);
    assertThat(thrown.getCause()).isInstanceOf(SQLException.class);
    assertThat(((SQLException) thrown.getCause()).getSQLState()).isEqualTo("57014");
    assertThat(output.getAll())
        .contains("event=analytics_failed shortCode=" + code + " category=timeout");
  }

  /** Holds {@code SELECT … FOR UPDATE} on the link row in a second session until rollback. */
  private Connection lockRow(long id) throws SQLException {
    Connection locker =
        DriverManager.getConnection(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    locker.setAutoCommit(false);
    try (PreparedStatement lock =
        locker.prepareStatement("SELECT id FROM short_link WHERE id = ? FOR UPDATE")) {
      lock.setLong(1, id);
      lock.executeQuery();
    }
    return locker;
  }

  /**
   * Real unavailability: the database container is paused (connections hang rather than being
   * refused, the slower case). Redirect, create and health must answer 503 within the configured
   * bounds, and the app must recover once the database is back.
   */
  @Test
  void pausedDatabaseGives503ThenRecovers() throws Exception {
    String code = createLink("https://example.com/outage");
    var docker = postgres.getDockerClient();
    String containerId = postgres.getContainerId();

    docker.pauseContainerCmd(containerId).exec();
    try {
      Timed redirect = timed(HttpRequest.newBuilder(uri("/r/" + code)).GET());
      Timed create =
          timed(
              HttpRequest.newBuilder(uri("/api/v1/urls"))
                  .header("Content-Type", "application/json")
                  .POST(
                      HttpRequest.BodyPublishers.ofString(
                          "{\"originalUrl\":\"https://example.com/during-outage\"}")));
      Timed health = timed(HttpRequest.newBuilder(uri("/actuator/health")).GET());
      System.out.println(
          "EVIDENCE paused-db redirect: status="
              + redirect.status()
              + " elapsedMs="
              + redirect.millis());
      System.out.println(
          "EVIDENCE paused-db create: status=" + create.status() + " elapsedMs=" + create.millis());
      System.out.println(
          "EVIDENCE paused-db health: status="
              + health.status()
              + " elapsedMs="
              + health.millis()
              + " body="
              + health.body());

      assertThat(redirect.status()).isEqualTo(503);
      assertThat(redirect.contentType()).isEqualTo("application/problem+json");
      assertThat(create.status()).isEqualTo(503);
      assertThat(health.status()).isEqualTo(503);
      assertThat(health.body()).contains("\"status\":\"DOWN\"");
      // Sanity bound only (pgJDBC socketTimeout 5 s + Hikari acquisition 2 s + margin);
      // the measured values above are the evidence.
      assertThat(redirect.millis()).isLessThan(10_000);
      assertThat(create.millis()).isLessThan(10_000);
    } finally {
      docker.unpauseContainerCmd(containerId).exec();
    }

    long recoveryStart = System.nanoTime();
    int status = 0;
    while (System.nanoTime() - recoveryStart < Duration.ofSeconds(30).toNanos()) {
      status = timed(HttpRequest.newBuilder(uri("/r/" + code)).GET()).status();
      if (status == 302) {
        break;
      }
      Thread.sleep(250);
    }
    System.out.println(
        "EVIDENCE recovery: firstStatus302AfterMs="
            + Duration.ofNanos(System.nanoTime() - recoveryStart).toMillis());
    assertThat(status).isEqualTo(302);
    assertThat(httpGet("/actuator/health").body()).contains("\"status\":\"UP\"");
  }

  private record Timed(int status, long millis, String contentType, String body) {}

  private Timed timed(HttpRequest.Builder request) throws Exception {
    long start = System.nanoTime();
    HttpResponse<String> response = send(request);
    return new Timed(
        response.statusCode(),
        Duration.ofNanos(System.nanoTime() - start).toMillis(),
        response.headers().firstValue("Content-Type").orElse(""),
        response.body());
  }

  private double analyticsFailures() {
    return meterRegistry.get(RedirectService.ANALYTICS_FAILURES_METRIC).counter().count();
  }
}
