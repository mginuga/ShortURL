package dev.shortener.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/** The single expiry rule (B04, FR-08 AC-08.3): expired when decisionInstant >= expiresAt. */
class LinkStatusTests {

  private static final Instant EXPIRY = Instant.parse("2026-12-31T00:00:00Z");

  @Test
  void noExpiryIsAlwaysActive() {
    assertThat(LinkStatus.at(null, Instant.MAX)).isEqualTo(LinkStatus.ACTIVE);
  }

  @Test
  void oneMicrosecondBeforeExpiryIsActive() {
    assertThat(LinkStatus.at(EXPIRY, EXPIRY.minusNanos(1_000))).isEqualTo(LinkStatus.ACTIVE);
  }

  @Test
  void exactlyAtExpiryIsExpired() {
    assertThat(LinkStatus.at(EXPIRY, EXPIRY)).isEqualTo(LinkStatus.EXPIRED);
  }

  @Test
  void afterExpiryIsExpired() {
    assertThat(LinkStatus.at(EXPIRY, EXPIRY.plusNanos(1_000))).isEqualTo(LinkStatus.EXPIRED);
  }
}
