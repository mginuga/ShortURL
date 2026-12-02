package dev.shortener.domain;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Link status: computed from the expiry and a decision instant, never stored (ADR-5, H-06). */
public enum LinkStatus {
  ACTIVE,
  EXPIRED;

  /**
   * The single expiry rule (B04): a link is expired when the decision instant is equal to or later
   * than its expiry instant. A link without an expiry never expires (AC-08.6).
   */
  public static LinkStatus at(@Nullable Instant expiresAt, Instant decisionInstant) {
    return expiresAt != null && !decisionInstant.isBefore(expiresAt) ? EXPIRED : ACTIVE;
  }
}
