package dev.shortener.validation;

/** {@code expiresAt} was rejected (FR-08). Mapped to 400 with a fixed, safe detail (NFR-04). */
public class InvalidExpiryException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Why the expiry was rejected. The detail never echoes the submitted value. */
  public enum Reason {
    MALFORMED("expiresAt must be an ISO-8601 date-time with an offset (Z or ±hh:mm)."),
    OUT_OF_RANGE("expiresAt is outside the supported timestamp range."),
    NOT_AFTER_CREATION("expiresAt must be later than the creation time.");

    private final String detail;

    Reason(String detail) {
      this.detail = detail;
    }

    public String detail() {
      return detail;
    }
  }

  private final Reason reason;

  public InvalidExpiryException(Reason reason) {
    super(reason.name());
    this.reason = reason;
  }

  public Reason reason() {
    return reason;
  }
}
