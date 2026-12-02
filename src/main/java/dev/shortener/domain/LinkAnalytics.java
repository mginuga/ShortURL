package dev.shortener.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Totals and per-UTC-day counts read in one statement, so {@code totalRedirects} always equals the
 * sum of {@code daily} (AC-14.3). Days are ascending; only days with redirects appear (D-23).
 */
public record LinkAnalytics(
    String shortCode, @Nullable Instant expiresAt, long totalRedirects, List<DailyCount> daily) {

  public LinkAnalytics {
    daily = List.copyOf(daily);
  }

  /** Redirects recorded on one UTC date. */
  public record DailyCount(LocalDate date, long count) {}
}
