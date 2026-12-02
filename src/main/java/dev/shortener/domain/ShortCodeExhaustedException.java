package dev.shortener.domain;

/** Every allocation attempt collided with an existing code (AC-03.3, H-05). Mapped to 503. */
public class ShortCodeExhaustedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public ShortCodeExhaustedException(int attempts) {
    super("No free short code after " + attempts + " attempts");
  }
}
