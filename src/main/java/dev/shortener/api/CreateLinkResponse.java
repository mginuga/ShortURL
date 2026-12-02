package dev.shortener.api;

import java.time.Instant;

/** Body of a {@code 201} create response (AC-01.1). {@code createdAt} is ISO-8601 UTC. */
public record CreateLinkResponse(
    String shortCode, String shortUrl, String originalUrl, Instant createdAt) {}
