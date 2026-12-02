package dev.shortener.domain;

/** The short link exists but has expired (FR-08, AC-08.3). Mapped to 410 Gone. */
public class LinkExpiredException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public LinkExpiredException() {
    super("Short link has expired");
  }
}
