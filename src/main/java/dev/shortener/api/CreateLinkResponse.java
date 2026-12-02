package dev.shortener.api;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Body of a {@code 201} create response (AC-01.1). Timestamps are ISO-8601 UTC; {@code expiresAt}
 * is null when the link never expires (FR-08).
 */
public record CreateLinkResponse(
    String shortCode,
    String shortUrl,
    String originalUrl,
    Instant createdAt,
    @Nullable Instant expiresAt) {}
