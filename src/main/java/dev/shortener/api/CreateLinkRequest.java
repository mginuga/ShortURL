package dev.shortener.api;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

/** Body of {@code POST /api/v1/urls}. Validation happens in the service layer (FR-05, FR-08). */
public record CreateLinkRequest(
    @Schema(
            description = "Absolute http or https URL, at most 2,048 characters",
            requiredMode = Schema.RequiredMode.REQUIRED)
        String originalUrl,
    @Schema(
            description =
                "Optional absolute expiry: ISO-8601 with an offset, later than the creation time."
                    + " Omitted or null means the link never expires. No TTL, no maximum horizon.",
            example = "2026-12-31T00:00:00+01:00",
            nullable = true)
        @Nullable String expiresAt) {}
