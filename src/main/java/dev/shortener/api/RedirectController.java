package dev.shortener.api;

import dev.shortener.domain.Link;
import dev.shortener.service.RedirectService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET} and {@code HEAD /r/{shortCode}} (FR-02). HEAD is mapped explicitly rather than left
 * to Spring's implicit GET fallback, so MVP 3 can count GET only (D-20).
 */
@RestController
public class RedirectController {

  private final RedirectService redirectService;

  public RedirectController(RedirectService redirectService) {
    this.redirectService = redirectService;
  }

  @RequestMapping(
      path = "/r/{shortCode}",
      method = {RequestMethod.GET, RequestMethod.HEAD})
  public ResponseEntity<Void> redirect(@PathVariable String shortCode) {
    Link link = redirectService.resolve(shortCode);
    // HttpHeaders#setLocation writes URI#toASCIIString(): ASCII-safe (AC-02.1, D-19).
    return ResponseEntity.status(HttpStatus.FOUND)
        .location(link.redirectUri())
        .cacheControl(CacheControl.noStore())
        .build();
  }
}
