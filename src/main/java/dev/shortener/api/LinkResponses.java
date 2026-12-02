package dev.shortener.api;

import dev.shortener.domain.LinkStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Response bodies for the details and analytics endpoints (architecture §3). */
public final class LinkResponses {

  private LinkResponses() {}

  /**
   * {@code GET /api/v1/urls/{shortCode}}. {@code expiresAt} is null when the link never expires;
   * {@code lastAccessedAt} is null until a counted redirect.
   */
  public record Details(
      String shortCode,
      String shortUrl,
      String originalUrl,
      Instant createdAt,
      @Nullable Instant expiresAt,
      @Nullable Instant lastAccessedAt,
      long totalRedirects,
      LinkStatus status) {}

  /** {@code GET /api/v1/urls/{shortCode}/analytics}. {@code daily} is ascending by UTC date. */
  public record Analytics(
      String shortCode, LinkStatus status, long totalRedirects, List<Day> daily) {

    public Analytics {
      daily = List.copyOf(daily);
    }
  }

  /** Recorded redirects on one UTC date. */
  public record Day(LocalDate date, long count) {}
}
