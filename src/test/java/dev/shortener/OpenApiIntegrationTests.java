package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** FR-11, AC-11.1: the OpenAPI document and Swagger UI list every endpoint. */
class OpenApiIntegrationTests extends IntegrationTest {

  @Test
  void apiDocsListEveryEndpointWithItsMethods() throws Exception {
    JsonNode paths = getJson("/v3/api-docs").get("paths");

    assertThat(paths.get("/api/v1/urls").has("post")).isTrue();
    assertThat(paths.get("/api/v1/urls/{shortCode}").has("get")).isTrue();
    assertThat(paths.get("/api/v1/urls/{shortCode}/analytics").has("get")).isTrue();
    assertThat(paths.get("/r/{shortCode}").has("get")).isTrue();
    assertThat(paths.get("/r/{shortCode}").has("head")).isTrue();
    assertThat(paths.get("/r/{shortCode}").get("get").get("responses").has("302")).isTrue();
    // Only the documented API: Actuator stays out of the public docs.
    assertThat(paths.propertyNames()).noneMatch(path -> path.startsWith("/actuator"));
  }

  @Test
  void swaggerUiIsServed() throws Exception {
    HttpResponse<String> response = httpGet("/swagger-ui/index.html");
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body()).contains("swagger-ui");
  }
}
