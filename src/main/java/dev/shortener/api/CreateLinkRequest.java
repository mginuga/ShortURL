package dev.shortener.api;

/** Body of {@code POST /api/v1/urls}. Validation happens in the service layer (FR-05). */
public record CreateLinkRequest(String originalUrl) {}
