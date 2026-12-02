package dev.shortener.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A stored short link. {@code originalUrl} is exactly the submitted value (D-19).
 *
 * @param createdAt UTC instant truncated to microseconds (D-07)
 * @param expiresAt UTC instant truncated to microseconds, or null: never expires (FR-08)
 */
public record Link(
    long id, String shortCode, String originalUrl, Instant createdAt, @Nullable Instant expiresAt) {

  /**
   * The redirect target in ASCII-safe form: non-ASCII characters are percent-encoded as UTF-8, and
   * an all-ASCII URL is returned unchanged (AC-02.1). Stored URLs were validated with the same
   * parser, so parsing cannot fail for data written by this application.
   */
  public URI redirectUri() {
    try {
      return URI.create(new URI(originalUrl).toASCIIString());
    } catch (URISyntaxException e) {
      throw new IllegalStateException("Stored URL is not a valid URI for link " + shortCode, e);
    }
  }
}
