package dev.shortener;

import dev.shortener.domain.SecureRandomShortCodeGenerator;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Deterministic time and code generation for integration tests. */
@TestConfiguration(proxyBeanMethods = false)
public class IntegrationTestBeans {

  /** Sub-microsecond precision and a non-UTC zone, to prove UTC output truncated to µs (D-07). */
  static final Instant NOW = Instant.parse("2026-12-02T10:15:30.123456789Z");

  @Bean
  @Primary
  Clock fixedClock() {
    return Clock.fixed(NOW, ZoneId.of("America/Chicago"));
  }

  @Bean
  @Primary
  ScriptedShortCodeGenerator scriptedShortCodeGenerator(SecureRandomShortCodeGenerator real) {
    return new ScriptedShortCodeGenerator(real);
  }
}
