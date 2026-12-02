package dev.shortener;

import dev.shortener.persistence.LinkRepository;
import dev.shortener.service.CreationRateLimiter;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Shared base for real-PostgreSQL integration tests. Every subclass uses the identical
 * configuration, so they share one Spring context and one Testcontainers database.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "app.base-url=" + IntegrationTest.BASE_URL,
      // Functional tests share one client address (127.0.0.1), so they run with a generous creation
      // limit. The limiter is still active and is reset before each test. The production default
      // (10 per 60 s) is verified in RateLimitIntegrationTests, which has its own context.
      "app.abuse.create-limit=" + IntegrationTest.FUNCTIONAL_TEST_CREATE_LIMIT
    })
@Import({TestcontainersConfiguration.class, IntegrationTestBeans.class})
abstract class IntegrationTest {

  /** Deliberately different from any request host, to prove shortUrl comes from config. */
  static final String BASE_URL = "https://short.example";

  static final int FUNCTIONAL_TEST_CREATE_LIMIT = 100_000;

  /** Never follows redirects (default policy is NEVER), so 302 responses can be inspected. */
  static final HttpClient HTTP =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

  /**
   * Upper bound for any single test request (B07), so a hung server fails the test instead of
   * hanging the build. Generous: the slowest legitimate request (paused database) takes about 5 s.
   */
  static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

  /** Real repository wrapped in a spy: verifies calls and injects database failures. */
  @MockitoSpyBean LinkRepository linkRepository;

  @Autowired ScriptedShortCodeGenerator codes;
  @Autowired MutableClock clock;
  @Autowired CreationRateLimiter rateLimiter;
  @Autowired JdbcClient jdbc;
  @Autowired Environment environment;

  @BeforeEach
  void resetSharedState() {
    codes.clear();
    clock.set(IntegrationTestBeans.NOW);
    rateLimiter.clear();
    jdbc.sql("DELETE FROM link_daily_stat").update();
    jdbc.sql("DELETE FROM short_link").update();
  }

  int port() {
    return Integer.parseInt(environment.getRequiredProperty("local.server.port"));
  }

  URI uri(String path) {
    return URI.create("http://localhost:" + port() + path);
  }

  HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
    return HTTP.send(
        request.timeout(REQUEST_TIMEOUT).build(), HttpResponse.BodyHandlers.ofString());
  }

  HttpResponse<String> postJson(String body) throws Exception {
    return send(
        HttpRequest.newBuilder(uri("/api/v1/urls"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)));
  }

  HttpResponse<String> httpGet(String path) throws Exception {
    return send(HttpRequest.newBuilder(uri(path)).GET());
  }

  JsonNode getJson(String path) throws Exception {
    HttpResponse<String> response = httpGet(path);
    if (response.statusCode() != 200) {
      throw new AssertionError(
          "GET " + path + " -> " + response.statusCode() + " " + response.body());
    }
    return JSON.readTree(response.body());
  }

  /** Creates a link through the API and returns its short code. */
  String createLink(String originalUrl) throws Exception {
    HttpResponse<String> response =
        postJson(JSON.writeValueAsString(java.util.Map.of("originalUrl", originalUrl)));
    if (response.statusCode() != 201) {
      throw new AssertionError("create -> " + response.statusCode() + " " + response.body());
    }
    return JSON.readTree(response.body()).get("shortCode").asString();
  }

  static final JsonMapper JSON = JsonMapper.builder().build();

  /**
   * Sends a raw HTTP/1.1 request over a socket. Needed for headers that {@link HttpClient} refuses
   * to set, such as {@code Host}.
   */
  String rawRequest(String request) throws Exception {
    try (Socket socket = new Socket("localhost", port())) {
      socket.setSoTimeout(10_000);
      OutputStream out = socket.getOutputStream();
      out.write(request.getBytes(StandardCharsets.UTF_8));
      out.flush();
      InputStream in = socket.getInputStream();
      ByteArrayOutputStream response = new ByteArrayOutputStream();
      in.transferTo(response);
      return response.toString(StandardCharsets.UTF_8);
    }
  }
}
