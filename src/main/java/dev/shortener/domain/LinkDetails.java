package dev.shortener.domain;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A link with its analytics totals (FR-06, FR-07).
 *
 * @param expiresAt null: never expires (FR-08)
 * @param lastAccessedAt null until the first counted redirect (AC-07.2)
 */
public record LinkDetails(
    String shortCode,
    String originalUrl,
    Instant createdAt,
    @Nullable Instant expiresAt,
    @Nullable Instant lastAccessedAt,
    long totalRedirects) {}
