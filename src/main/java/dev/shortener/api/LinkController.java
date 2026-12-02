package dev.shortener.api;

import dev.shortener.AppProperties;
import dev.shortener.domain.Link;
import dev.shortener.domain.LinkAnalytics;
import dev.shortener.domain.LinkDetails;
import dev.shortener.service.LinkService;
import dev.shortener.service.WithStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Create, details and analytics endpoints (FR-01, FR-06, FR-07, FR-14). */
@RestController
@RequestMapping("/api/v1/urls")
@Tag(name = "Short links")
@ApiResponse(
    responseCode = "503",
    description = "Database unavailable (or, on create, no free code after 3 attempts)",
    content =
        @Content(
            mediaType = "application/problem+json",
            schema = @Schema(implementation = ProblemDetail.class)))
public class LinkController {

  private final LinkService linkService;
  private final AppProperties properties;

  public LinkController(LinkService linkService, AppProperties properties) {
    this.linkService = linkService;
    this.properties = properties;
  }

  @Operation(
      summary = "Create a short link",
      description =
          "Validates and stores originalUrl exactly as submitted (absolute http/https, at most"
              + " 2,048 characters, ASCII or punycode host, no user info, whitespace or control"
              + " characters). Every call creates an independent link, even for a repeated"
              + " destination. shortUrl is built from the configured base URL, never from"
              + " request headers. Optional expiresAt sets an absolute expiry. IP-literal, localhost"
              + " and self-referencing destinations are rejected. Rate-limited per client address.")
  @ApiResponse(
      responseCode = "201",
      description = "Created",
      headers = @Header(name = "Location", description = "/api/v1/urls/{shortCode} (relative)"))
  @ApiResponse(
      responseCode = "400",
      description =
          "Invalid URL, invalid expiresAt (malformed, no offset, or not later than creation) or malformed JSON",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "429",
      description =
          "Too many creation attempts from this client address (default 10 per 60 s, per instance)",
      headers = @Header(name = "Retry-After", description = "Seconds until a retry can succeed"),
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "415",
      description = "Content-Type is not application/json",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<CreateLinkResponse> create(@RequestBody CreateLinkRequest request) {
    Link link = linkService.create(request.originalUrl(), request.expiresAt());
    // Relative resource URI: never derived from the request Host or forwarded headers (D-08).
    URI location = URI.create("/api/v1/urls/" + link.shortCode());
    return ResponseEntity.created(location)
        .body(
            new CreateLinkResponse(
                link.shortCode(),
                properties.shortUrl(link.shortCode()),
                link.originalUrl(),
                link.createdAt(),
                link.expiresAt()));
  }

  @Operation(
      summary = "Get link details",
      description =
          "totalRedirects counts recorded GET redirects (not HEAD, not confirmed visits, not"
              + " unique visitors). lastAccessedAt is null until the first counted redirect. status is"
              + " EXPIRED once the current time is at or after expiresAt; expired links stay readable"
              + " with their history.")
  @ApiResponse(responseCode = "200", description = "OK")
  @ApiResponse(
      responseCode = "404",
      description = "Unknown or malformed short code",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping(path = "/{shortCode}", produces = MediaType.APPLICATION_JSON_VALUE)
  public LinkResponses.Details details(
      @Parameter(description = "7 case-sensitive Base62 characters") @PathVariable
          String shortCode) {
    WithStatus<LinkDetails> result = linkService.details(shortCode);
    LinkDetails link = result.value();
    return new LinkResponses.Details(
        link.shortCode(),
        properties.shortUrl(link.shortCode()),
        link.originalUrl(),
        link.createdAt(),
        link.expiresAt(),
        link.lastAccessedAt(),
        link.totalRedirects(),
        result.status());
  }

  @Operation(
      summary = "Get link analytics",
      description =
          "Total and per-UTC-day counts read in one statement, so totalRedirects always equals"
              + " the sum of daily counts. Dates are ascending; only days with recorded redirects"
              + " appear; there is no range filter.")
  @ApiResponse(responseCode = "200", description = "OK")
  @ApiResponse(
      responseCode = "404",
      description = "Unknown or malformed short code",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping(path = "/{shortCode}/analytics", produces = MediaType.APPLICATION_JSON_VALUE)
  public LinkResponses.Analytics analytics(
      @Parameter(description = "7 case-sensitive Base62 characters") @PathVariable
          String shortCode) {
    WithStatus<LinkAnalytics> result = linkService.analytics(shortCode);
    LinkAnalytics analytics = result.value();
    return new LinkResponses.Analytics(
        analytics.shortCode(),
        result.status(),
        analytics.totalRedirects(),
        analytics.daily().stream()
            .map(day -> new LinkResponses.Day(day.date(), day.count()))
            .toList());
  }
}
