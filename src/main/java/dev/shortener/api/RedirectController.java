package dev.shortener.api;

import dev.shortener.domain.Link;
import dev.shortener.service.RedirectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET} and {@code HEAD /r/{shortCode}} (FR-02). HEAD is mapped explicitly so that only GET
 * is counted (D-20, AC-06.3).
 */
@RestController
@Tag(name = "Redirect")
public class RedirectController {

  private final RedirectService redirectService;

  public RedirectController(RedirectService redirectService) {
    this.redirectService = redirectService;
  }

  @Operation(
      summary = "Redirect to the stored destination",
      description =
          "GET is counted as one recorded redirect decision (not a confirmed visit or a unique"
              + " visitor). HEAD returns the same status and headers and is never counted. If"
              + " recording analytics fails, the redirect is still returned. An expired link returns 410"
              + " and is not counted.")
  @ApiResponse(
      responseCode = "302",
      description = "Found",
      headers = {
        @Header(name = "Location", description = "ASCII-safe form of the stored destination URL"),
        @Header(name = "Cache-Control", description = "no-store")
      })
  @ApiResponse(
      responseCode = "404",
      description = "Unknown or malformed short code",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "410",
      description = "The link has expired (GET and HEAD; never counted)",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "503",
      description = "Database unavailable",
      content =
          @Content(
              mediaType = "application/problem+json",
              schema = @Schema(implementation = ProblemDetail.class)))
  @RequestMapping(
      path = "/r/{shortCode}",
      method = {RequestMethod.GET, RequestMethod.HEAD})
  public ResponseEntity<Void> redirect(
      @Parameter(description = "7 case-sensitive Base62 characters") @PathVariable String shortCode,
      HttpMethod method) {
    Link link = redirectService.redirect(shortCode, HttpMethod.GET.equals(method));
    // HttpHeaders#setLocation writes URI#toASCIIString(): ASCII-safe (AC-02.1, D-19).
    return ResponseEntity.status(HttpStatus.FOUND)
        .location(link.redirectUri())
        .cacheControl(CacheControl.noStore())
        .build();
  }
}
