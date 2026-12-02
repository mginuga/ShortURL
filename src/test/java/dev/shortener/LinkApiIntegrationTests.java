package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.transaction.CannotCreateTransactionException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * MVP 2 end to end over HTTP against real PostgreSQL: create (FR-01, FR-07), redirect (FR-02),
 * uniqueness and collisions (FR-03), validation (FR-05), repeated destinations (FR-09) and error
 * mapping (FR-10).
 */
class LinkApiIntegrationTests extends IntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final String EXPECTED_CREATED_AT = "2026-12-02T10:15:30.123456Z";

  // --- AC-01.1 / AC-07.1: create --------------------------------------------------------------

  @Test
  void createReturns201WithRelativeLocationAndConfiguredShortUrl() throws Exception {
    String url = "HTTPS://Example.COM:8443/a/b?q=1&r=two#frag";

    HttpResponse<String> response = postJson(body(url));

    assertThat(response.statusCode()).isEqualTo(201);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/json");
    JsonNode json = JSON.readTree(response.body());
    String code = json.get("shortCode").asString();
    assertThat(code).matches("[0-9A-Za-z]{7}");
    assertThat(response.headers().firstValue("Location")).hasValue("/api/v1/urls/" + code);
    assertThat(json.get("shortUrl").asString()).isEqualTo(BASE_URL + "/r/" + code);
    assertThat(json.get("originalUrl").asString()).isEqualTo(url);
    assertThat(json.get("createdAt").asString()).isEqualTo(EXPECTED_CREATED_AT);
  }

  @Test
  void createPersistsUrlExactlyAsSubmittedWithUtcMicrosecondTimestamp() throws Exception {
    String url = "https://example.com/Mixed/Case?x=%20y";
    String code = createAndGetCode(url);

    assertThat(storedUrl(code)).isEqualTo(url);
    OffsetDateTime createdAt =
        jdbc.sql("SELECT created_at FROM short_link WHERE short_code = :c")
            .param("c", code)
            .query(OffsetDateTime.class)
            .single();
    assertThat(createdAt.toInstant().toString()).isEqualTo(EXPECTED_CREATED_AT);
  }

  // --- AC-01.2: base URL from configuration only -----------------------------------------------

  @Test
  void spoofedHostAndForwardedHeadersNeverChangeShortUrlOrLocation() throws Exception {
    String payload = body("https://example.com/spoof");
    String response =
        rawRequest(
            "POST /api/v1/urls HTTP/1.1\r\n"
                + "Host: evil.example\r\n"
                + "X-Forwarded-Host: evil-forwarded.example\r\n"
                + "X-Forwarded-Proto: http\r\n"
                + "X-Forwarded-Port: 666\r\n"
                + "X-Forwarded-Prefix: /evil\r\n"
                + "Forwarded: for=1.2.3.4;host=evil-rfc7239.example;proto=http\r\n"
                + "Content-Type: application/json\r\n"
                + "Content-Length: "
                + payload.getBytes(StandardCharsets.UTF_8).length
                + "\r\n"
                + "Connection: close\r\n\r\n"
                + payload);

    assertThat(response).startsWith("HTTP/1.1 201");
    assertThat(response).containsPattern("(?m)^Location: /api/v1/urls/[0-9A-Za-z]{7}$");
    assertThat(response).contains("\"shortUrl\":\"" + BASE_URL + "/r/");
    assertThat(response).doesNotContain("evil");
  }

  // --- AC-02.1 / AC-02.2: redirect --------------------------------------------------------------

  @Test
  void redirectReturns302WithStoredLocationAndNoStore() throws Exception {
    String url = "https://example.com/landing?utm=1#section";
    String code = createAndGetCode(url);

    HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/r/" + code)).GET());

    assertThat(response.statusCode()).isEqualTo(302);
    assertThat(response.headers().firstValue("Location")).hasValue(url);
    assertThat(response.headers().firstValue("Cache-Control")).hasValue("no-store");
    assertThat(response.body()).isEmpty();
  }

  @Test
  void headIsHandledExplicitlyWithSameStatusAndHeadersAsGet() throws Exception {
    String code = createAndGetCode("https://example.com/head");

    HttpResponse<String> get = send(HttpRequest.newBuilder(uri("/r/" + code)).GET());
    HttpResponse<String> head = send(HttpRequest.newBuilder(uri("/r/" + code)).HEAD());

    assertThat(head.statusCode()).isEqualTo(302).isEqualTo(get.statusCode());
    assertThat(head.headers().firstValue("Location"))
        .isEqualTo(get.headers().firstValue("Location"));
    assertThat(head.headers().firstValue("Cache-Control")).hasValue("no-store");
    assertThat(head.body()).isEmpty();
    assertThat(send(HttpRequest.newBuilder(uri("/r/Zz9Zz9Z")).HEAD()).statusCode()).isEqualTo(404);
  }

  @Test
  void nonAsciiDestinationRedirectsWithAsciiSafeLocationButIsStoredUnchanged() throws Exception {
    String url = "https://example.com/café/日本?q=ü";
    String code = createAndGetCode(url);

    HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/r/" + code)).GET());

    String location = response.headers().firstValue("Location").orElseThrow();
    assertThat(location)
        .isEqualTo("https://example.com/caf%C3%A9/%E6%97%A5%E6%9C%AC?q=%C3%BC")
        .isEqualTo(new URI(url).toASCIIString());
    assertThat(location.chars().allMatch(c -> c < 128)).isTrue();
    assertThat(storedUrl(code)).isEqualTo(url);
  }

  @Test
  void unknownCodeReturns404ProblemAfterOneLookup() throws Exception {
    HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/r/Zz9Zz9Z")).GET());

    assertProblem(response, 404);
    verify(linkRepository, times(1)).findByShortCode("Zz9Zz9Z");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"abc", "abcdef", "abcdefgh", "abc-efg", "abc_efg", "abc%20fg", "%C3%A9bcdefg"})
  void malformedCodeReturns404WithoutDatabaseLookup(String code) throws Exception {
    HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/r/" + code)).GET());

    assertProblem(response, 404);
    verify(linkRepository, never()).findByShortCode(anyString());
  }

  // --- AC-09.1: repeated destinations -----------------------------------------------------------

  @Test
  void repeatedDestinationCreatesIndependentLinks() throws Exception {
    String url = "https://example.com/same";
    String first = createAndGetCode(url);
    String second = createAndGetCode(url);

    assertThat(first).isNotEqualTo(second);
    assertThat(
            jdbc.sql("SELECT count(*) FROM short_link WHERE original_url = :u")
                .param("u", url)
                .query(Integer.class)
                .single())
        .isEqualTo(2);
    for (String code : new String[] {first, second}) {
      assertThat(
              send(HttpRequest.newBuilder(uri("/r/" + code)).GET())
                  .headers()
                  .firstValue("Location"))
          .hasValue(url);
    }
  }

  // --- AC-03.2 / AC-03.3: collisions ------------------------------------------------------------

  @Test
  void collisionRetriesWithNewCodeAndLeavesExistingRowUnchanged() throws Exception {
    codes.script("Taken01");
    createAndGetCode("https://example.com/original");
    Map<String, Object> before = rowFor("Taken01");

    codes.script("Taken01", "Fresh02");
    HttpResponse<String> response = postJson(body("https://example.com/second"));

    assertThat(response.statusCode()).isEqualTo(201);
    assertThat(JSON.readTree(response.body()).get("shortCode").asString()).isEqualTo("Fresh02");
    assertThat(rowFor("Taken01")).isEqualTo(before);
    assertThat(storedUrl("Fresh02")).isEqualTo("https://example.com/second");
  }

  @Test
  void threeCollisionsReturn503AndPersistNothing() throws Exception {
    codes.script("Taken01");
    createAndGetCode("https://example.com/original");
    Map<String, Object> before = rowFor("Taken01");

    codes.script("Taken01", "Taken01", "Taken01");
    HttpResponse<String> response = postJson(body("https://example.com/never-stored"));

    assertProblem(response, 503);
    verify(linkRepository, times(1 + 3)).insertIfCodeFree(anyString(), anyString(), any(), any());
    assertThat(jdbc.sql("SELECT count(*) FROM short_link").query(Integer.class).single())
        .isEqualTo(1);
    assertThat(rowFor("Taken01")).isEqualTo(before);
  }

  @Test
  void shortCodesAreCaseSensitiveEndToEnd() throws Exception {
    codes.script("abcDEF1", "ABCdef1");
    String lower = createAndGetCode("https://example.com/lower");
    String upper = createAndGetCode("https://example.com/upper");

    assertThat(lower).isEqualTo("abcDEF1");
    assertThat(upper).isEqualTo("ABCdef1");
    assertThat(
            send(HttpRequest.newBuilder(uri("/r/abcDEF1")).GET()).headers().firstValue("Location"))
        .hasValue("https://example.com/lower");
    assertThat(
            send(HttpRequest.newBuilder(uri("/r/ABCdef1")).GET()).headers().firstValue("Location"))
        .hasValue("https://example.com/upper");
  }

  // --- AC-05.x: validation over HTTP ------------------------------------------------------------

  static Stream<Arguments> invalidBodies() {
    return Stream.of(
        Arguments.of("{}"),
        Arguments.of("{\"originalUrl\":null}"),
        Arguments.of(body("")),
        Arguments.of(body("   ")),
        Arguments.of(body(" https://example.com/lead")),
        Arguments.of(body("https://example.com/trail ")),
        Arguments.of(body("https://example.com/a\r\nSet-Cookie: injected=1")),
        Arguments.of(body("/relative/path")),
        Arguments.of(body("javascript:alert(1)")),
        Arguments.of(body("ftp://files.example/secret-file")),
        Arguments.of(body("https://user:secret-password@example.com/")),
        Arguments.of(body("https://bücher.example/")),
        Arguments.of(body("https:///no-host")));
  }

  @ParameterizedTest
  @MethodSource("invalidBodies")
  void invalidUrlReturns400ProblemWithoutEchoingInput(String requestBody) throws Exception {
    HttpResponse<String> response = postJson(requestBody);

    assertProblem(response, 400);
    assertThat(response.body())
        .doesNotContain("secret")
        .doesNotContain("injected")
        .doesNotContain("bücher")
        .doesNotContain("alert")
        .doesNotContain("example.com");
    verify(linkRepository, never()).insertIfCodeFree(anyString(), anyString(), any(), any());
  }

  @Test
  void lengthBoundaryWithNonAsciiAccepts2048AndRejects2049() throws Exception {
    String prefix = "https://example.com/";
    String at2048 = prefix + "é".repeat(2048 - prefix.length());
    String at2049 = at2048 + "é";
    assertThat(at2048).hasSize(2048);

    HttpResponse<String> accepted = postJson(body(at2048));
    assertThat(accepted.statusCode()).isEqualTo(201);
    String code = JSON.readTree(accepted.body()).get("shortCode").asString();
    assertThat(storedUrl(code)).isEqualTo(at2048);
    assertThat(
            jdbc.sql("SELECT char_length(original_url) FROM short_link WHERE short_code = :c")
                .param("c", code)
                .query(Integer.class)
                .single())
        .isEqualTo(2048);
    HttpResponse<String> redirect = send(HttpRequest.newBuilder(uri("/r/" + code)).GET());
    assertThat(redirect.statusCode()).as(redirect.body()).isEqualTo(302);
    assertThat(redirect.headers().firstValue("Location")).hasValue(new URI(at2048).toASCIIString());

    assertProblem(postJson(body(at2049)), 400);
  }

  @Test
  void worstCaseLocationHeaderForAMaximumLengthUrlStillRedirects() throws Exception {
    // 3-byte UTF-8 characters expand 9x when percent-encoded: the largest possible Location.
    String prefix = "https://example.com/";
    String url = prefix + "日".repeat(2048 - prefix.length());
    String code = createAndGetCode(url);

    HttpResponse<String> redirect = send(HttpRequest.newBuilder(uri("/r/" + code)).GET());

    assertThat(redirect.statusCode()).as(redirect.body()).isEqualTo(302);
    String location = redirect.headers().firstValue("Location").orElseThrow();
    assertThat(location).isEqualTo(new URI(url).toASCIIString()).hasSizeGreaterThan(18_000);
  }

  // --- AC-10.x: framework-native and mapped errors ----------------------------------------------

  @ParameterizedTest
  @ValueSource(strings = {"{", "not json", "{\"originalUrl\": \"https://example.com/secret-path\""})
  void malformedJsonReturns400WithoutParserDetails(String requestBody) throws Exception {
    HttpResponse<String> response = postJson(requestBody);

    assertProblem(response, 400);
    assertThat(response.body())
        .doesNotContain("secret-path")
        .doesNotContain("Unexpected")
        .doesNotContain("jackson")
        .doesNotContain("line:");
  }

  @Test
  void nonJsonContentTypeReturns415() throws Exception {
    HttpResponse<String> response =
        send(
            HttpRequest.newBuilder(uri("/api/v1/urls"))
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("https://example.com/")));

    assertProblem(response, 415);
  }

  @Test
  void unsupportedMethodsReturn405() throws Exception {
    assertProblem(
        send(
            HttpRequest.newBuilder(uri("/api/v1/urls"))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body("https://example.com/")))),
        405);
    assertProblem(
        send(HttpRequest.newBuilder(uri("/r/abcdefg")).POST(HttpRequest.BodyPublishers.noBody())),
        405);
    assertProblem(send(HttpRequest.newBuilder(uri("/r/abcdefg")).DELETE()), 405);
  }

  static Stream<Arguments> databaseUnavailableExceptions() {
    String internal = "Connection to db-host:5432 refused; secret-internal-detail";
    return Stream.of(
        Arguments.of(new CannotGetJdbcConnectionException(internal)),
        Arguments.of(new CannotCreateTransactionException(internal)),
        Arguments.of(new DataAccessResourceFailureException(internal)),
        Arguments.of(new QueryTimeoutException(internal)));
  }

  @ParameterizedTest
  @MethodSource("databaseUnavailableExceptions")
  void approvedDatabaseAvailabilityExceptionsReturn503(RuntimeException failure) throws Exception {
    doThrow(failure).when(linkRepository).findByShortCode(anyString());

    HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/r/abcdefg")).GET());

    assertProblem(response, 503);
    assertSanitized(response);
  }

  @Test
  void databaseUnavailableDuringCreateReturns503() throws Exception {
    doThrow(new CannotGetJdbcConnectionException("secret-internal-detail"))
        .when(linkRepository)
        .insertIfCodeFree(anyString(), anyString(), any(), any());

    HttpResponse<String> response = postJson(body("https://example.com/secret-path"));

    assertProblem(response, 503);
    assertSanitized(response);
  }

  static Stream<Arguments> unexpectedExceptions() {
    return Stream.of(
        Arguments.of(
            new IllegalStateException("boom secret-internal-detail https://example.com/x")),
        // Not an approved availability exception, so the narrow mapping gives 500, not 503.
        Arguments.of(new DataIntegrityViolationException("secret-internal-detail SQL [INSERT …]")));
  }

  @ParameterizedTest
  @MethodSource("unexpectedExceptions")
  void unexpectedErrorsReturnSanitized500(RuntimeException failure) throws Exception {
    doThrow(failure).when(linkRepository).findByShortCode(anyString());

    HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/r/abcdefg")).GET());

    assertProblem(response, 500);
    assertSanitized(response);
  }

  // --- helpers -----------------------------------------------------------------------------------

  static String body(String originalUrl) {
    return JSON.writeValueAsString(Map.of("originalUrl", originalUrl));
  }

  private String createAndGetCode(String url) throws Exception {
    HttpResponse<String> response = postJson(body(url));
    assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
    return JSON.readTree(response.body()).get("shortCode").asString();
  }

  private String storedUrl(String code) {
    return jdbc.sql("SELECT original_url FROM short_link WHERE short_code = :c")
        .param("c", code)
        .query(String.class)
        .single();
  }

  private Map<String, Object> rowFor(String code) {
    return jdbc.sql("SELECT * FROM short_link WHERE short_code = :c")
        .param("c", code)
        .query()
        .singleRow();
  }

  /** AC-10.1: application/problem+json with type, title, status and a detail. */
  private static void assertProblem(HttpResponse<String> response, int status) throws Exception {
    assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    JsonNode problem = JSON.readTree(response.body());
    assertThat(problem.has("type")).as(response.body()).isTrue();
    assertThat(problem.get("type").asString()).isEqualTo("about:blank");
    assertThat(problem.get("title").asString()).isNotBlank();
    assertThat(problem.get("status").asInt()).isEqualTo(status);
    assertThat(problem.get("detail").asString()).isNotBlank();
  }

  /** AC-10.3: no internal detail, class names, stack traces or URLs leak into the response. */
  private static void assertSanitized(HttpResponse<String> response) {
    assertThat(response.body())
        .doesNotContain("secret")
        .doesNotContain("db-host")
        .doesNotContain("Exception")
        .doesNotContain("SQL")
        .doesNotContain("\tat ")
        .doesNotContain("trace")
        .doesNotContain("example.com");
  }
}
