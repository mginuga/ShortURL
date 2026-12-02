package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.shortener.service.RedirectService;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/**
 * MVP 3 analytics over HTTP against real PostgreSQL: FR-06 (AC-06.1 to AC-06.4), FR-07 (AC-07.2,
 * AC-07.3), FR-14 (AC-14.1 to AC-14.4), AC-03.4 and the details/analytics endpoints.
 */
class AnalyticsIntegrationTests extends IntegrationTest {

  /** Bounded waits (B07): each task is also bounded by the HTTP request timeout. */
  private static final Duration TASK_TIMEOUT = Duration.ofSeconds(60);

  private static final Duration READER_STOP_TIMEOUT = Duration.ofSeconds(30);

  @Autowired MeterRegistry meterRegistry;

  // --- details and analytics endpoints -----------------------------------------------------------

  @Test
  void newLinkHasZeroCountsNullLastAccessedAndActiveStatus() throws Exception {
    String code = createLink("https://example.com/new");

    JsonNode details = getJson("/api/v1/urls/" + code);
    assertThat(details.get("shortCode").asString()).isEqualTo(code);
    assertThat(details.get("shortUrl").asString()).isEqualTo(BASE_URL + "/r/" + code);
    assertThat(details.get("originalUrl").asString()).isEqualTo("https://example.com/new");
    assertThat(details.get("createdAt").asString()).isEqualTo("2026-12-02T10:15:30.123456Z");
    assertThat(details.has("lastAccessedAt")).isTrue();
    assertThat(details.get("lastAccessedAt").isNull()).isTrue();
    assertThat(details.get("totalRedirects").asLong()).isZero();
    assertThat(details.get("status").asString()).isEqualTo("ACTIVE");

    JsonNode analytics = getJson("/api/v1/urls/" + code + "/analytics");
    assertThat(analytics.get("shortCode").asString()).isEqualTo(code);
    assertThat(analytics.get("status").asString()).isEqualTo("ACTIVE");
    assertThat(analytics.get("totalRedirects").asLong()).isZero();
    assertThat(analytics.get("daily").isArray()).isTrue();
    assertThat(analytics.get("daily").size()).isZero();
  }

  @ParameterizedTest
  @ValueSource(strings = {"/api/v1/urls/Zz9Zz9Z", "/api/v1/urls/Zz9Zz9Z/analytics"})
  void unknownCodeDetailsAndAnalyticsReturn404Problem(String path) throws Exception {
    HttpResponse<String> response = httpGet(path);
    assertThat(response.statusCode()).isEqualTo(404);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/api/v1/urls/abc",
        "/api/v1/urls/abcdefgh",
        "/api/v1/urls/abc-efg/analytics",
        "/api/v1/urls/abc%20fg/analytics"
      })
  void malformedCodeDetailsAndAnalyticsReturn404WithoutLookup(String path) throws Exception {
    HttpResponse<String> response = httpGet(path);
    assertThat(response.statusCode()).isEqualTo(404);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    verify(linkRepository, never()).findDetails(anyString());
    verify(linkRepository, never()).findAnalytics(anyString());
  }

  // --- AC-06.2, AC-07.2, AC-14.1: counting
  // ----------------------------------------------------------

  @Test
  void eachGetRedirectIncrementsTotalDailyAndLastAccessed() throws Exception {
    String code = createLink("https://example.com/count");

    for (int i = 0; i < 3; i++) {
      assertThat(httpGet("/r/" + code).statusCode()).isEqualTo(302);
    }

    JsonNode details = getJson("/api/v1/urls/" + code);
    assertThat(details.get("totalRedirects").asLong()).isEqualTo(3);
    assertThat(details.get("lastAccessedAt").asString()).isEqualTo("2026-12-02T10:15:30.123456Z");
    JsonNode analytics = getJson("/api/v1/urls/" + code + "/analytics");
    assertThat(analytics.get("totalRedirects").asLong()).isEqualTo(3);
    assertThat(analytics.get("daily").size()).isEqualTo(1);
    assertThat(analytics.get("daily").get(0).get("date").asString()).isEqualTo("2026-12-02");
    assertThat(analytics.get("daily").get(0).get("count").asLong()).isEqualTo(3);
  }

  // --- AC-06.3: not counted
  // ---------------------------------------------------------------------------

  @Test
  void headUnknownAndMalformedRequestsAreNeverCounted() throws Exception {
    String code = createLink("https://example.com/not-counted");

    assertThat(send(HttpRequest.newBuilder(uri("/r/" + code)).HEAD()).statusCode()).isEqualTo(302);
    assertThat(send(HttpRequest.newBuilder(uri("/r/" + code)).HEAD()).statusCode()).isEqualTo(302);
    assertThat(httpGet("/r/Zz9Zz9Z").statusCode()).isEqualTo(404);
    assertThat(httpGet("/r/bad").statusCode()).isEqualTo(404);
    assertThat(send(HttpRequest.newBuilder(uri("/r/Zz9Zz9Z")).HEAD()).statusCode()).isEqualTo(404);

    JsonNode details = getJson("/api/v1/urls/" + code);
    assertThat(details.get("totalRedirects").asLong()).isZero();
    assertThat(details.get("lastAccessedAt").isNull()).isTrue();
    assertThat(dailyRowCount()).isZero();
    assertThat(
            jdbc.sql("SELECT coalesce(sum(total_redirects), 0) FROM short_link")
                .query(Long.class)
                .single())
        .isZero();
  }

  // --- AC-07.3: monotonic lastAccessedAt
  // -------------------------------------------------------------

  @Test
  void lastAccessedAtNeverMovesBackwards() throws Exception {
    String code = createLink("https://example.com/monotonic");

    clock.set(Instant.parse("2026-12-02T12:00:00.000002Z"));
    httpGet("/r/" + code);
    clock.set(Instant.parse("2026-12-02T12:00:00.000001Z")); // an earlier, late-arriving write
    httpGet("/r/" + code);

    JsonNode details = getJson("/api/v1/urls/" + code);
    assertThat(details.get("lastAccessedAt").asString()).isEqualTo("2026-12-02T12:00:00.000002Z");
    assertThat(details.get("totalRedirects").asLong()).isEqualTo(2);
  }

  // --- AC-14.2: UTC day boundary
  // -------------------------------------------------------------------

  @Test
  void utcMidnightSplitsDailyCountsAndDaysAreAscending() throws Exception {
    String code = createLink("https://example.com/midnight");

    clock.set(Instant.parse("2026-12-03T00:00:00.000Z"));
    httpGet("/r/" + code);
    clock.set(Instant.parse("2026-12-02T23:59:59.999Z"));
    httpGet("/r/" + code);
    httpGet("/r/" + code);

    JsonNode analytics = getJson("/api/v1/urls/" + code + "/analytics");
    JsonNode daily = analytics.get("daily");
    assertThat(daily.size()).isEqualTo(2);
    assertThat(daily.get(0).get("date").asString()).isEqualTo("2026-12-02");
    assertThat(daily.get(0).get("count").asLong()).isEqualTo(2);
    assertThat(daily.get(1).get("date").asString()).isEqualTo("2026-12-03");
    assertThat(daily.get(1).get("count").asLong()).isEqualTo(1);
    assertThat(analytics.get("totalRedirects").asLong()).isEqualTo(3).isEqualTo(sum(daily));
  }

  // --- AC-03.4: concurrent creation
  // --------------------------------------------------------------------

  @Test
  void hundredConcurrentCreatesGiveHundredDistinctCodesAndRows() throws Exception {
    int n = 100;
    List<String> codes = runConcurrently(n, i -> createLink("https://example.com/concurrent/" + i));

    assertThat(new HashSet<>(codes)).hasSize(n);
    assertThat(jdbc.sql("SELECT count(*) FROM short_link").query(Integer.class).single())
        .isEqualTo(n);
    for (int i = 0; i < n; i++) {
      assertThat(
              jdbc.sql("SELECT original_url FROM short_link WHERE short_code = :c")
                  .param("c", codes.get(i))
                  .query(String.class)
                  .single())
          .isEqualTo("https://example.com/concurrent/" + i);
    }
  }

  // --- AC-06.4, AC-14.3, AC-14.4: concurrent redirects with a concurrent reader
  // ------------------------

  @Test
  void hundredConcurrentRedirectsAreAllCountedWithConsistentReadsAndNoFailures() throws Exception {
    String code = createLink("https://example.com/hot");
    double failuresBefore = analyticsFailures();
    AtomicBoolean redirecting = new AtomicBoolean(true);
    AtomicInteger consistentReads = new AtomicInteger();
    List<String> inconsistencies = new ArrayList<>();

    Thread reader =
        Thread.ofVirtual()
            .start(() -> {
              while (redirecting.get()) {
                try {
                  JsonNode a = getJson("/api/v1/urls/" + code + "/analytics");
                  long total = a.get("totalRedirects").asLong();
                  long daily = sum(a.get("daily"));
                  if (total == daily) {
                    consistentReads.incrementAndGet();
                  } else {
                    synchronized (inconsistencies) {
                      inconsistencies.add(total + " != " + daily);
                    }
                  }
                } catch (Exception e) {
                  synchronized (inconsistencies) {
                    inconsistencies.add("read failed: " + e.getClass().getSimpleName());
                  }
                }
              }
            });

    List<Integer> statuses;
    try {
      statuses = runConcurrently(100, i -> httpGet("/r/" + code).statusCode());
    } finally {
      // B07: the reader always stops, even if the redirects fail or time out.
      redirecting.set(false);
      if (!reader.join(READER_STOP_TIMEOUT)) {
        reader.interrupt();
      }
    }

    assertThat(reader.isAlive()).as("reader thread terminated").isFalse();
    assertThat(statuses).hasSize(100).containsOnly(302);
    JsonNode analytics = getJson("/api/v1/urls/" + code + "/analytics");
    assertThat(analytics.get("totalRedirects").asLong()).isEqualTo(100);
    assertThat(analytics.get("daily").size()).isEqualTo(1);
    assertThat(analytics.get("daily").get(0).get("count").asLong()).isEqualTo(100);
    assertThat(inconsistencies).isEmpty();
    assertThat(consistentReads.get()).isPositive();
    assertThat(analyticsFailures() - failuresBefore).isZero();
  }

  // --- helpers
  // -----------------------------------------------------------------------------------------

  @FunctionalInterface
  interface Task<T> {
    T run(int index) throws Exception;
  }

  /**
   * Starts {@code n} virtual threads behind one gate so the requests overlap as much as possible.
   */
  static <T> List<T> runConcurrently(int n, Task<T> task) throws Exception {
    CountDownLatch gate = new CountDownLatch(1);
    try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
      List<Future<T>> futures = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        int index = i;
        futures.add(
            pool.submit(() -> {
              gate.await();
              return task.run(index);
            }));
      }
      gate.countDown();
      List<T> results = new ArrayList<>();
      for (Future<T> future : futures) {
        results.add(future.get(TASK_TIMEOUT.toSeconds(), TimeUnit.SECONDS)); // bounded (B07)
      }
      return results;
    }
  }

  private double analyticsFailures() {
    return meterRegistry.get(RedirectService.ANALYTICS_FAILURES_METRIC).counter().count();
  }

  private int dailyRowCount() {
    return jdbc.sql("SELECT count(*) FROM link_daily_stat").query(Integer.class).single();
  }

  private static long sum(JsonNode daily) {
    long total = 0;
    for (JsonNode day : daily) {
      total += day.get("count").asLong();
    }
    return total;
  }
}
