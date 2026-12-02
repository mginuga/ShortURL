package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

import dev.shortener.service.CreationRateLimiter;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;

/**
 * Scenario C creation rate limit over HTTP with the production default of 10 per 60 s (Q1–Q3, Q6,
 * D-24). Its own context, so the shared functional-test limit does not apply. The window is driven
 * by the injected clock, never by sleeps.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"app.base-url=" + IntegrationTest.BASE_URL, "app.abuse.create-limit=10"})
@ExtendWith(OutputCaptureExtension.class)
class RateLimitIntegrationTests extends IntegrationTest {

  private static final int LIMIT = 10;
  private static final String VALID = "{\"originalUrl\":\"https://example.com/rl\"}";

  @Autowired MeterRegistry meters;
  @MockitoSpyBean CreationRateLimiter spiedLimiter;

  @Test
  void exactlyTenAttemptsAreAdmittedThenA429WithRetryAfterAndNoRow() throws Exception {
    for (int i = 0; i < LIMIT; i++) {
      assertThat(postJson(VALID).statusCode()).as("attempt %d", i + 1).isEqualTo(201);
    }
    double before = rejections("quota");

    HttpResponse<String> refused = postJson(VALID);

    assertThat(refused.statusCode()).isEqualTo(429);
    assertThat(refused.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    assertThat(refused.headers().firstValue("Retry-After")).hasValue("60");
    JsonNode problem = JSON.readTree(refused.body());
    assertThat(problem.get("type").asString()).isEqualTo("about:blank");
    assertThat(problem.get("status").asInt()).isEqualTo(429);
    assertThat(rows()).isEqualTo(LIMIT);
    assertThat(rejections("quota") - before).isEqualTo(1.0);
  }

  @Test
  void invalidAttemptsConsumeTheQuota() throws Exception {
    assertThat(postJson("{\"originalUrl\":\"ftp://example.com/\"}").statusCode()).isEqualTo(400);
    assertThat(postJson("{\"originalUrl\":\"http://127.0.0.1/\"}").statusCode()).isEqualTo(400);
    assertThat(postJson("{not json").statusCode()).isEqualTo(400);
    for (int i = 3; i < LIMIT; i++) {
      assertThat(postJson(VALID).statusCode()).isEqualTo(201);
    }
    assertThat(postJson(VALID).statusCode()).isEqualTo(429);
    assertThat(rows()).isEqualTo(LIMIT - 3);
  }

  @Test
  void windowResetIsDeterministic() throws Exception {
    for (int i = 0; i < LIMIT; i++) {
      postJson(VALID);
    }
    clock.set(IntegrationTestBeans.NOW.plusSeconds(59));
    HttpResponse<String> refused = postJson(VALID);
    assertThat(refused.statusCode()).isEqualTo(429);
    assertThat(refused.headers().firstValue("Retry-After")).hasValue("1");
    clock.set(IntegrationTestBeans.NOW.plusSeconds(60));
    assertThat(postJson(VALID).statusCode()).isEqualTo(201);
  }

  @Test
  void spoofedForwardedHeadersCannotBypassTheLimit() throws Exception {
    for (int i = 0; i < LIMIT + 5; i++) {
      HttpResponse<String> response =
          send(
              HttpRequest.newBuilder(uri("/api/v1/urls"))
                  .header("Content-Type", "application/json")
                  .header("X-Forwarded-For", "198.51.100." + i)
                  .header("X-Real-IP", "198.51.100." + i)
                  .header("Forwarded", "for=198.51.100." + i)
                  .POST(HttpRequest.BodyPublishers.ofString(VALID)));
      assertThat(response.statusCode()).as("attempt %d", i + 1).isEqualTo(i < LIMIT ? 201 : 429);
    }
    assertThat(rows()).isEqualTo(LIMIT);
  }

  @Test
  void concurrentAttemptsAdmitExactlyTheQuota() throws Exception {
    List<Integer> statuses =
        AnalyticsIntegrationTests.runConcurrently(100, i -> postJson(VALID).statusCode());
    assertThat(statuses.stream().filter(s -> s == 201).count()).isEqualTo(LIMIT);
    assertThat(statuses.stream().filter(s -> s == 429).count()).isEqualTo(100 - LIMIT);
    assertThat(rows()).isEqualTo(LIMIT);
  }

  @Test
  void otherEndpointsAreNotRateLimited() throws Exception {
    String code = createLink("https://example.com/unaffected");
    for (int i = 1; i < LIMIT; i++) {
      postJson(VALID);
    }
    assertThat(postJson(VALID).statusCode()).isEqualTo(429);

    for (int i = 0; i < 3 * LIMIT; i++) {
      assertThat(httpGet("/r/" + code).statusCode()).isEqualTo(302);
    }
    assertThat(send(HttpRequest.newBuilder(uri("/r/" + code)).HEAD()).statusCode()).isEqualTo(302);
    assertThat(httpGet("/api/v1/urls/" + code).statusCode()).isEqualTo(200);
    assertThat(httpGet("/api/v1/urls/" + code + "/analytics").statusCode()).isEqualTo(200);
    assertThat(httpGet("/actuator/health").statusCode()).isEqualTo(200);
    assertThat(httpGet("/v3/api-docs").statusCode()).isEqualTo(200);
    assertThat(getJson("/api/v1/urls/" + code).get("totalRedirects").asLong())
        .isEqualTo(3L * LIMIT);
  }

  @Test
  void noClientAddressInLogsBodiesOrMetricLabels(CapturedOutput output) throws Exception {
    String body = "";
    for (int i = 0; i <= LIMIT; i++) {
      body = postJson(VALID).body();
    }
    for (String address : List.of("127.0.0.1", "0:0:0:0:0:0:0:1", "::1", "4:127")) {
      assertThat(body).doesNotContain(address);
      assertThat(output.getAll()).doesNotContain(address);
    }
    for (Meter meter : meters.getMeters()) {
      assertThat(meter.getId().toString()).doesNotContain("127.0.0.1").doesNotContain("4:127");
    }
  }

  @Test
  void limiterFailureFailsClosedWithoutCreating() throws Exception {
    doThrow(new IllegalStateException("limiter broken")).when(spiedLimiter).tryAcquire(anyString());

    HttpResponse<String> response = postJson(VALID);

    assertThat(response.statusCode()).isEqualTo(500);
    assertThat(response.body()).doesNotContain("limiter broken");
    assertThat(rows()).isZero();
  }

  private int rows() {
    return jdbc.sql("SELECT count(*) FROM short_link").query(Integer.class).single();
  }

  private double rejections(String reason) {
    return meters
        .get(CreationRateLimiter.REJECTIONS_METRIC)
        .tag("reason", reason)
        .counter()
        .count();
  }
}
