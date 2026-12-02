package dev.shortener.validation;

/**
 * The submitted URL was rejected. The message is a fixed, safe reason that never echoes the input
 * (NFR-04, AC-10.1). Mapped to 400.
 */
public class InvalidUrlException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final Reason reason;

  public InvalidUrlException(Reason reason) {
    super(reason.detail());
    this.reason = reason;
  }

  public Reason reason() {
    return reason;
  }

  /** Why a URL was rejected; {@link #detail()} is safe to return to clients. */
  public enum Reason {
    MISSING("originalUrl is required"),
    TOO_LONG("originalUrl must be at most " + UrlValidator.MAX_LENGTH + " characters"),
    ILLEGAL_CHARACTER("originalUrl must not contain whitespace or control characters"),
    NOT_ABSOLUTE_URI("originalUrl must be an absolute URI"),
    UNSUPPORTED_SCHEME("originalUrl must use the http or https scheme"),
    USER_INFO("originalUrl must not contain user information"),
    INVALID_HOST("originalUrl must have a valid ASCII or punycode host"),
    INVALID_PORT("originalUrl has an invalid port"),
    IP_LITERAL("originalUrl must use a domain name, not an IP address"),
    LOCALHOST("originalUrl must not point to localhost"),
    SELF_REFERENCE("originalUrl must not point to this URL shortener");

    private final String detail;

    Reason(String detail) {
      this.detail = detail;
    }

    public String detail() {
      return detail;
    }
  }
}
