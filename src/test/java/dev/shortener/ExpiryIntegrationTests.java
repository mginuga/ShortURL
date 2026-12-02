package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.JsonNode;

/**
 * Scenario B, FR-08 over HTTP against real PostgreSQL with Flyway V2: AC-08.1 to AC-08.5, AC-06.3
 * (410 not counted), AC-10.2 (410), AC-11.3, B02, B03 and B10. Boundaries use the injected clock,
 * never sleeps. Clock: {@code 2026-12-02T10:15:30.123456789Z}, so createdAt is {@code
 * 2026-12-02T10:15:30.123456Z}.
 */
class ExpiryIntegrationTests extends IntegrationTest {

  private static final String CREATED_AT = "2026-12-02T10:15:30.123456Z";
  private static final String URL = "https://example.com/expiring";

  // --- AC-08.1: optional, absolute, with an offset ---------------------------------------------

  @Test
  void omittedAndNullExpiryKeepTheGreenfieldBehaviour() throws Exception {
    JsonNode omitted = created(postJson("{\"originalUrl\":\"" + URL + "\"}"));
    JsonNode explicitNull =
        created(postJson("{\"originalUrl\":\"" + URL + "\",\"expiresAt\":null}"));

    for (JsonNode body : new JsonNode[] {omitted, explicitNull}) {
      assertThat(body.has("expiresAt")).isTrue();
      assertThat(body.get("expiresAt").isNull()).isTrue();
      String code = body.get("shortCode").asString();
      clock.set(Instant.parse("9999-12-31T23:59:59Z")); // never expires (AC-08.6 semantics)
      assertThat(httpGet("/r/" + code).statusCode()).isEqualTo(302);
      JsonNode details = getJson("/api/v1/urls/" + code);
      assertThat(details.get("expiresAt").isNull()).isTrue();
      assertThat(details.get("status").asString()).isEqualTo("ACTIVE");
      clock.set(IntegrationTestBeans.NOW);
    }
    assertThat(
            jdbc.sql("SELECT count(*) FROM short_link WHERE expires_at IS NULL")
                .query(Integer.class)
                .single())
        .isEqualTo(2);
  }

  @Test
  void nonUtcOffsetIsNormalizedToUtcInTheResponseAndTheDatabase() throws Exception {
    JsonNode body = created(postJson(body(URL, "2026-12-03T05:30:00+05:30")));

    assertThat(body.get("expiresAt").asString()).isEqualTo("2026-12-03T00:00:00Z");
    assertThat(
            getJson("/api/v1/urls/" + body.get("shortCode").asString()).get("expiresAt").asString())
        .isEqualTo("2026-12-03T00:00:00Z");
    assertThat(
            jdbc.sql(
                    "SELECT expires_at = TIMESTAMPTZ '2026-12-03 00:00:00+00' FROM short_link"
                        + " WHERE short_code = :c")
                .param("c", body.get("shortCode").asString())
                .query(Boolean.class)
                .single())
        .isTrue();
  }

  @Test
  void oneMicrosecondAfterCreationIsAccepted() throws Exception {
    JsonNode body = created(postJson(body(URL, "2026-12-02T10:15:30.123457Z")));
    assertThat(body.get("createdAt").asString()).isEqualTo(CREATED_AT);
    assertThat(body.get("expiresAt").asString()).isEqualTo("2026-12-02T10:15:30.123457Z");
  }

  // --- AC-08.1 / AC-08.2 / B02: rejected with a sanitized 400, nothing stored ------------------

  @ParameterizedTest
  @ValueSource(
      strings = {
        "2026-12-31T00:00:00", // no offset
        "tomorrow-q9z", // garbage
        "", // empty is not "no expiry"
        "P30D", // TTL input is not supported
        "2026-12-01T00:00:00Z", // in the past
        CREATED_AT, // equal to creation (AC-08.2)
        "2026-12-02T04:15:30.123456-06:00", // equal to creation, other offset
        "2026-12-02T10:15:30.1234569Z", // equal after µs truncation (B02)
        "+294277-01-01T00:00:00Z" // not storable by PostgreSQL
      })
  void invalidExpiryIsA400ProblemAndNothingIsStored(String expiresAt) throws Exception {
    HttpResponse<String> response = postJson(body(URL, expiresAt));

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    JsonNode problem = JSON.readTree(response.body());
    assertThat(problem.get("type").asString()).isEqualTo("about:blank");
    assertThat(problem.get("detail").asString()).contains("expiresAt");
    if (!expiresAt.isEmpty()) {
      assertThat(response.body()).doesNotContain(expiresAt);
    }
    assertThat(response.body()).doesNotContain("expiring");
    verify(linkRepository, never()).insertIfCodeFree(anyString(), anyString(), any(), any());
    assertThat(jdbc.sql("SELECT count(*) FROM short_link").query(Integer.class).single()).isZero();
  }

  /**
   * BR-01 (ChatGPT review): extreme but storable expiries round-trip exactly through pgJDBC and
   * real PostgreSQL, including 5- and 6-digit years up to the documented {@code timestamptz}
   * maximum. They stay ACTIVE and redirect. No business horizon applies.
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "9999-12-31T23:59:59.999999Z",
        "+10000-01-01T00:00:00Z",
        "+294276-12-31T23:59:59.999999Z" // PostgreSQL's largest timestamptz
      })
  void extremeStorableExpiryRoundTripsThroughPostgres(String expiresAt) throws Exception {
    JsonNode body = created(postJson(body(URL, expiresAt)));
    String code = body.get("shortCode").asString();

    assertThat(body.get("expiresAt").asString()).isEqualTo(expiresAt);
    assertThat(getJson("/api/v1/urls/" + code).get("expiresAt").asString()).isEqualTo(expiresAt);
    String stored =
        jdbc.sql(
                "SELECT to_char(expires_at AT TIME ZONE 'UTC', 'YYYY-MM-DD\"T\"HH24:MI:SS.US')"
                    + " FROM short_link WHERE short_code = :c")
            .param("c", code)
            .query(String.class)
            .single();
    System.out.println("EVIDENCE BR-01 stored=" + stored + " submitted=" + expiresAt);
    assertThat(Instant.parse(stored.replaceFirst("^(\\d{5,})", "+$1") + "Z"))
        .isEqualTo(Instant.parse(expiresAt));
    assertThat(httpGet("/r/" + code).statusCode()).isEqualTo(302);
    assertThat(getJson("/api/v1/urls/" + code).get("status").asString()).isEqualTo("ACTIVE");
  }

  /** BR-01: one microsecond past the storable maximum, and the JDK maximum, are sanitized 400s. */
  @ParameterizedTest
  @ValueSource(strings = {"+294277-01-01T00:00:00Z", "+999999999-12-31T23:59:59Z"})
  void unstorableExpiryIsASanitized400(String expiresAt) throws Exception {
    HttpResponse<String> response = postJson(body(URL, expiresAt));
    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    assertThat(response.body()).doesNotContain(expiresAt).contains("supported timestamp range");
    assertThat(jdbc.sql("SELECT count(*) FROM short_link").query(Integer.class).single()).isZero();
  }

  /** BR-01: the bound in ExpiryParser is the real PostgreSQL limit, verified in the database. */
  @Test
  void postgresRejectsTheFirstInstantPastTheParserBound() {
    assertThat(
            jdbc.sql("SELECT TIMESTAMPTZ '294276-12-31 23:59:59.999999+00' IS NOT NULL")
                .query(Boolean.class)
                .single())
        .isTrue();
    org.assertj.core.api.Assertions.assertThatThrownBy(() ->
            jdbc.sql("SELECT TIMESTAMPTZ '294277-01-01 00:00:00+00'").query(String.class).single())
        .hasMessageContaining("out of range");
  }

  @Test
  void nonStringExpiryIsA400Problem() throws Exception {
    HttpResponse<String> response =
        postJson("{\"originalUrl\":\"" + URL + "\",\"expiresAt\":1798675200}");
    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    assertThat(jdbc.sql("SELECT count(*) FROM short_link").query(Integer.class).single()).isZero();
  }

  // --- B03: an unexpected constraint violation stays a 500, never disguised as a 400 -----------

  @Test
  void unexpectedConstraintViolationIsASanitized500() throws Exception {
    doThrow(new DataIntegrityViolationException("violates check constraint for " + URL))
        .when(linkRepository)
        .insertIfCodeFree(anyString(), anyString(), any(), any());

    HttpResponse<String> response = postJson(body(URL, "2026-12-31T00:00:00Z"));

    assertThat(response.statusCode()).isEqualTo(500);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    assertThat(response.body()).doesNotContain("expiring").doesNotContain("constraint");
  }

  // --- AC-08.3 / AC-08.4 / AC-08.5 / B10: the boundary over HTTP
  // ----------------------------------

  @Test
  void boundaryCountsOnlyActiveGetsAndKeepsHistoryAfterExpiry() throws Exception {
    Instant expiry = Instant.parse("2026-12-03T00:00:00Z");
    String code = created(postJson(body(URL, "2026-12-03T00:00:00Z"))).get("shortCode").asString();

    // Active: GET counted, HEAD not counted.
    assertThat(httpGet("/r/" + code).statusCode()).isEqualTo(302); // at creation time
    clock.set(expiry.minusNanos(1_000)); // one microsecond before expiry
    HttpResponse<String> lastActive = httpGet("/r/" + code);
    assertThat(lastActive.statusCode()).isEqualTo(302);
    assertThat(lastActive.headers().firstValue("Cache-Control")).hasValue("no-store");
    assertThat(head(code)).isEqualTo(302);
    assertThat(status(code)).isEqualTo("ACTIVE");
    assertThat(analyticsStatus(code)).isEqualTo("ACTIVE");

    // Exactly at expiry and after: GET and HEAD are 410, nothing is counted.
    for (Instant now : new Instant[] {expiry, expiry.plusSeconds(86_400)}) {
      clock.set(now);
      HttpResponse<String> gone = httpGet("/r/" + code);
      assertThat(gone.statusCode()).isEqualTo(410);
      assertThat(gone.headers().firstValue("Content-Type")).hasValue("application/problem+json");
      assertThat(gone.headers().firstValue("Location")).isEmpty();
      JsonNode problem = JSON.readTree(gone.body());
      assertThat(problem.get("type").asString()).isEqualTo("about:blank");
      assertThat(problem.get("status").asInt()).isEqualTo(410);
      assertThat(gone.body()).doesNotContain("example.com");
      assertThat(head(code)).isEqualTo(410);
    }

    // History is kept and readable; details and analytics agree on the status (AC-08.5).
    JsonNode details = getJson("/api/v1/urls/" + code);
    assertThat(details.get("status").asString()).isEqualTo("EXPIRED");
    assertThat(details.get("expiresAt").asString()).isEqualTo("2026-12-03T00:00:00Z");
    assertThat(details.get("totalRedirects").asLong()).isEqualTo(2);
    assertThat(details.get("lastAccessedAt").asString()).isEqualTo("2026-12-02T23:59:59.999999Z");
    JsonNode analytics = getJson("/api/v1/urls/" + code + "/analytics");
    assertThat(analytics.get("status").asString()).isEqualTo("EXPIRED");
    assertThat(analytics.get("totalRedirects").asLong()).isEqualTo(2);
    assertThat(analytics.get("daily").size()).isEqualTo(1);
    assertThat(analytics.get("daily").get(0).get("date").asString()).isEqualTo("2026-12-02");
    assertThat(analytics.get("daily").get(0).get("count").asLong()).isEqualTo(2);
  }

  @Test
  void unknownAndMalformedCodesStay404() throws Exception {
    assertThat(httpGet("/r/Zz9Zz9Z").statusCode()).isEqualTo(404);
    assertThat(httpGet("/r/bad").statusCode()).isEqualTo(404);
    assertThat(send(HttpRequest.newBuilder(uri("/r/Zz9Zz9Z")).HEAD()).statusCode()).isEqualTo(404);
  }

  // --- AC-11.3: the API docs cover expiresAt, 410 and EXPIRED
  // -------------------------------------

  @Test
  void openApiDocumentsExpiry() throws Exception {
    JsonNode docs = getJson("/v3/api-docs");
    JsonNode redirect = docs.get("paths").get("/r/{shortCode}");
    assertThat(redirect.get("get").get("responses").has("410")).isTrue();
    assertThat(redirect.get("head").get("responses").has("410")).isTrue();
    assertThat(
            docs.get("components")
                .get("schemas")
                .get("CreateLinkRequest")
                .get("properties")
                .has("expiresAt"))
        .isTrue();
    assertThat(docs.toString()).contains("\"EXPIRED\"");
  }

  // --- helpers -----------------------------------------------------------------------------------

  private static String body(String originalUrl, String expiresAt) {
    return JSON.writeValueAsString(Map.of("originalUrl", originalUrl, "expiresAt", expiresAt));
  }

  private static JsonNode created(HttpResponse<String> response) {
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    return JSON.readTree(response.body());
  }

  private int head(String code) throws Exception {
    return send(HttpRequest.newBuilder(uri("/r/" + code)).HEAD()).statusCode();
  }

  private String status(String code) throws Exception {
    return getJson("/api/v1/urls/" + code).get("status").asString();
  }

  private String analyticsStatus(String code) throws Exception {
    return getJson("/api/v1/urls/" + code + "/analytics").get("status").asString();
  }
}
