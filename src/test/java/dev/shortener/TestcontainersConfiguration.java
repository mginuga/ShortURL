package dev.shortener;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Real PostgreSQL for integration tests; same image as compose.yaml (D-13). */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

  /** Pinned by digest (D-13); keep identical to compose.yaml. */
  static final String POSTGRES_IMAGE =
      "postgres:18-alpine@sha256:0115267ab5a509022df9319c77be365cef335adb71556c75f60f5360ee247e71";

  @Bean
  @ServiceConnection
  PostgreSQLContainer postgresContainer() {
    // Testcontainers treats "name:tag@digest" as a different repository; it is the official image.
    return new PostgreSQLContainer(
        DockerImageName.parse(POSTGRES_IMAGE).asCompatibleSubstituteFor("postgres"));
  }
}
