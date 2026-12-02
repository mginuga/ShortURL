package dev.shortener.service;

/** Creation refused by {@link CreationRateLimiter} (Q1): mapped to 429 with Retry-After. */
public class RateLimitExceededException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final long retryAfterSeconds;

  public RateLimitExceededException(long retryAfterSeconds) {
    super("Rate limit exceeded");
    this.retryAfterSeconds = retryAfterSeconds;
  }

  public long retryAfterSeconds() {
    return retryAfterSeconds;
  }
}
