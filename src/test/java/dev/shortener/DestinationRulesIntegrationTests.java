package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** Scenario C destination rules over HTTP (Q4, Q5): new links only, stored links unaffected. */
class DestinationRulesIntegrationTests extends IntegrationTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "http://127.0.0.1/admin",
        "http://2130706433/",
        "http://0x7f.0.0.1/",
        "http://0177.0.0.1/",
        "http://127.1/",
        "https://[::1]/",
        "https://8.8.8.8/",
        "http://localhost:8080/",
        "http://api.localhost/",
        "https://short.example/r/Abc1234", // the configured shortener host
        "https://SHORT.Example/"
      })
  void forbiddenDestinationsAreSanitized400sAndNotStored(String url) throws Exception {
    HttpResponse<String> response = postJson(JSON.writeValueAsString(Map.of("originalUrl", url)));

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
    JsonNode problem = JSON.readTree(response.body());
    assertThat(problem.get("detail").asString())
        .isIn(
            "originalUrl must use a domain name, not an IP address",
            "originalUrl must not point to localhost",
            "originalUrl must not point to this URL shortener");
    assertThat(response.body()).doesNotContain(url);
    assertThat(jdbc.sql("SELECT count(*) FROM short_link").query(Integer.class).single()).isZero();
  }

  @Test
  void ordinaryPublicHostnameIsStillAccepted() throws Exception {
    String code = createLink("https://www.example.org/path?q=1");
    assertThat(httpGet("/r/" + code).statusCode()).isEqualTo(302);
  }

  /** Q-scope: the rules apply at creation only; stored links are never revalidated. */
  @Test
  void previouslyStoredIpLiteralLinkKeepsItsRedirectBehaviour() throws Exception {
    jdbc.sql(
            "INSERT INTO short_link (short_code, original_url, created_at)"
                + " VALUES ('Legacy1', 'http://192.0.2.10/old', :created)")
        .param("created", OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC))
        .update();

    HttpResponse<String> response = httpGet("/r/Legacy1");

    assertThat(response.statusCode()).isEqualTo(302);
    assertThat(response.headers().firstValue("Location")).hasValue("http://192.0.2.10/old");
    assertThat(
            jdbc.sql("SELECT original_url FROM short_link WHERE short_code = 'Legacy1'")
                .query(String.class)
                .single())
        .isEqualTo("http://192.0.2.10/old");
  }
}
