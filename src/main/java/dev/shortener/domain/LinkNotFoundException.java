package dev.shortener.domain;

/** No link exists for the code, or the code is malformed (AC-02.2). Mapped to 404. */
public class LinkNotFoundException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public LinkNotFoundException() {
    super("Short link not found");
  }
}
