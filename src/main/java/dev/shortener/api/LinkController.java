package dev.shortener.api;

import dev.shortener.AppProperties;
import dev.shortener.domain.Link;
import dev.shortener.service.LinkService;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code POST /api/v1/urls} (FR-01). The link-details endpoint arrives in MVP 3. */
@RestController
@RequestMapping("/api/v1/urls")
public class LinkController {

  private final LinkService linkService;
  private final AppProperties properties;

  public LinkController(LinkService linkService, AppProperties properties) {
    this.linkService = linkService;
    this.properties = properties;
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<CreateLinkResponse> create(@RequestBody CreateLinkRequest request) {
    Link link = linkService.create(request.originalUrl());
    // Relative resource URI: never derived from the request Host or forwarded headers (D-08).
    URI location = URI.create("/api/v1/urls/" + link.shortCode());
    return ResponseEntity.created(location)
        .body(
            new CreateLinkResponse(
                link.shortCode(),
                properties.shortUrl(link.shortCode()),
                link.originalUrl(),
                link.createdAt()));
  }
}
