package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;

/**
 * NFR-04 sentinel test (architecture §7): synthetic destination host, path and query values flow
 * through success and failure paths, and must never appear in the application logs or in any error
 * response. Success responses (create, details) legitimately return {@code originalUrl}.
 */
@ExtendWith(OutputCaptureExtension.class)
class PrivacyIntegrationTests extends IntegrationTest {

  private static final String HOST = "sentinel-host-q7x4.example";
  private static final String PATH = "sentinel-path-k2p9";
  private static final String QUERY = "sentinel-query-z8m3";
  private static final String URL = "https://" + HOST + "/" + PATH + "?token=" + QUERY;
  private static final List<String> SENTINELS = List.of(HOST, PATH, QUERY);

  @Test
  void sentinelDestinationNeverAppearsInLogsOrErrorResponses(CapturedOutput output)
      throws Exception {
    List<String> errorBodies = new ArrayList<>();

    // Success paths: create, counted GET, HEAD, details, analytics.
    String code = createLink(URL);
    assertThat(httpGet("/r/" + code).statusCode()).isEqualTo(302);
    assertThat(send(HttpRequest.newBuilder(uri("/r/" + code)).HEAD()).statusCode()).isEqualTo(302);
    getJson("/api/v1/urls/" + code);
    getJson("/api/v1/urls/" + code + "/analytics");

    // Analytics failure whose exception message carries the sentinels: still 302, logged safely.
    doThrow(new QueryTimeoutException("timeout while updating " + URL))
        .when(linkRepository)
        .recordRedirect(anyLong(), any(), any());
    assertThat(httpGet("/r/" + code).statusCode()).isEqualTo(302);

    // Invalid inputs that contain the sentinels.
    errorBodies.add(expectStatus(postJson(body(URL + " trailing-space")), 400));
    errorBodies.add(expectStatus(postJson(body("ftp://" + HOST + "/" + PATH)), 400));
    errorBodies.add(expectStatus(postJson(body("https://user:" + QUERY + "@" + HOST + "/")), 400));
    errorBodies.add(expectStatus(postJson("{\"originalUrl\": \"" + URL + "\""), 400));
    // Malformed code carrying a sentinel: checked in the logs only. Its 404 body's RFC 9457
    // "instance" echoes the request path, which is the caller's own input, not a stored
    // destination.
    expectStatus(httpGet("/r/" + PATH), 404);

    // Database-unavailable and unexpected failures whose messages carry the sentinels.
    doThrow(new DataAccessResourceFailureException("I/O error for " + URL))
        .when(linkRepository)
        .findByShortCode(anyString());
    errorBodies.add(expectStatus(httpGet("/r/" + code), 503));
    doThrow(new IllegalStateException("unexpected " + URL))
        .when(linkRepository)
        .findDetails(anyString());
    errorBodies.add(expectStatus(httpGet("/api/v1/urls/" + code), 500));

    String logs = output.getAll();
    assertThat(logs).contains("event=link_created").contains("event=analytics_failed");
    for (String sentinel : SENTINELS) {
      assertThat(logs).as("logs must not contain %s", sentinel).doesNotContain(sentinel);
      for (String body : errorBodies) {
        assertThat(body).as("error body must not contain %s", sentinel).doesNotContain(sentinel);
      }
    }
  }

  private static String body(String originalUrl) {
    return JSON.writeValueAsString(java.util.Map.of("originalUrl", originalUrl));
  }

  private static String expectStatus(HttpResponse<String> response, int status) {
    assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
    return response.body();
  }
}
