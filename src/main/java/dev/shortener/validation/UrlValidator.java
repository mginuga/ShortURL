package dev.shortener.validation;

import dev.shortener.AppProperties;
import dev.shortener.validation.InvalidUrlException.Reason;
import java.net.IDN;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Strict destination-URL validation (FR-05, AC-05.1 to AC-05.4, D-19).
 *
 * <ul>
 *   <li>Never trims, normalizes or rewrites: a valid URL is stored exactly as submitted.
 *   <li>Purely syntactic: never fetches the destination and never resolves DNS.
 *   <li>Length is Java {@link String#length()} (UTF-16 code units), never more lenient than
 *       PostgreSQL {@code VARCHAR(2048)}.
 *   <li>Scenario C (NFR-14): rejects IP-literal hosts, {@code localhost} and the shortener's own
 *       host. Applied to new links only; stored links are never revalidated.
 * </ul>
 */
@Component
public class UrlValidator {

  public static final int MAX_LENGTH = 2048;

  /** One DNS label: letters, digits and inner hyphens, 1 to 63 characters (LDH rule). */
  private static final Pattern LDH_LABEL =
      Pattern.compile("[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?");

  private static final int MAX_HOST_LENGTH = 253;
  private static final int MAX_PORT = 65_535;

  /**
   * A last label that browsers (WHATWG URL) read as a number, which makes the whole host an IPv4
   * address: decimal ("1", "2130706433"), hexadecimal ("0x7f", "0x") or octal ("0177"). Covers
   * dotted, shortened ("127.1"), integer and mixed forms without parsing them (Q4).
   */
  private static final Pattern NUMERIC_LAST_LABEL = Pattern.compile("[0-9]+|0[xX][0-9A-Fa-f]*");

  /** The configured shortener host, lower case: links back to it are rejected (Q5). */
  private final String shortenerHost;

  public UrlValidator(AppProperties properties) {
    this.shortenerHost = properties.baseUrl().getHost().toLowerCase(Locale.ROOT);
  }

  /** Throws {@link InvalidUrlException} with a safe reason if {@code raw} is not acceptable. */
  public void validate(String raw) {
    if (raw == null || raw.isEmpty()) {
      throw new InvalidUrlException(Reason.MISSING);
    }
    if (raw.length() > MAX_LENGTH) {
      throw new InvalidUrlException(Reason.TOO_LONG);
    }
    if (raw.codePoints().anyMatch(UrlValidator::isIllegalCharacter)) {
      // Covers blank input, CR/LF (header injection), leading/trailing/internal whitespace.
      throw new InvalidUrlException(Reason.ILLEGAL_CHARACTER);
    }

    URI uri;
    try {
      uri = new URI(raw);
    } catch (URISyntaxException e) {
      throw new InvalidUrlException(Reason.NOT_ABSOLUTE_URI);
    }
    if (!uri.isAbsolute() || uri.isOpaque()) {
      throw new InvalidUrlException(Reason.NOT_ABSOLUTE_URI);
    }
    String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
    if (!scheme.equals("http") && !scheme.equals("https")) {
      throw new InvalidUrlException(Reason.UNSUPPORTED_SCHEME);
    }
    String authority = uri.getRawAuthority();
    if (authority == null || authority.isEmpty()) {
      throw new InvalidUrlException(Reason.INVALID_HOST);
    }
    if (authority.indexOf('@') >= 0) {
      // Checked on the raw authority, so "user@host" is caught even when parsing would fail.
      throw new InvalidUrlException(Reason.USER_INFO);
    }
    // Scenario C destination rules (Q4, Q5), checked before the general host syntax so that numeric
    // forms java.net.URI cannot parse as a hostname are still reported as IP literals.
    rejectForbiddenHost(hostCandidate(uri, authority));
    String host = uri.getHost();
    if (host == null || !isValidHost(host)) {
      // getHost() is null for non-ASCII (non-punycode) hosts and other unparseable authorities.
      throw new InvalidUrlException(Reason.INVALID_HOST);
    }
    if (uri.getPort() == 0 || uri.getPort() > MAX_PORT) {
      throw new InvalidUrlException(Reason.INVALID_PORT);
    }
  }

  /**
   * The host as written: {@link URI#getHost()} when it parsed, otherwise the raw authority without
   * its port. Only used for the destination rules; general host validation still applies after.
   */
  private static String hostCandidate(URI uri, String authority) {
    if (uri.getHost() != null) {
      return uri.getHost();
    }
    if (authority.startsWith("[")) {
      return authority;
    }
    int colon = authority.lastIndexOf(':');
    return colon < 0 ? authority : authority.substring(0, colon);
  }

  /**
   * Q4: any IP literal (IPv6 in brackets, or a host whose last label is numeric). Q4: {@code
   * localhost} and its subdomains. Q5: the configured shortener host, ignoring case and port. No
   * DNS lookup is ever made (AC-05.4).
   */
  private void rejectForbiddenHost(String host) {
    String lower = host.toLowerCase(Locale.ROOT);
    int lastDot = lower.lastIndexOf('.');
    String lastLabel = lower.substring(lastDot + 1);
    if (lower.startsWith("[") || NUMERIC_LAST_LABEL.matcher(lastLabel).matches()) {
      throw new InvalidUrlException(Reason.IP_LITERAL);
    }
    if (lower.equals("localhost") || lower.endsWith(".localhost")) {
      throw new InvalidUrlException(Reason.LOCALHOST);
    }
    if (lower.equals(shortenerHost)) {
      throw new InvalidUrlException(Reason.SELF_REFERENCE);
    }
  }

  /**
   * Whitespace (any Unicode space), control characters, invisible format characters such as
   * bidirectional overrides, and unpaired surrogates. Valid non-ASCII text (for example in a path)
   * is allowed.
   */
  private static boolean isIllegalCharacter(int codePoint) {
    return Character.isWhitespace(codePoint)
        || Character.isSpaceChar(codePoint)
        || Character.isISOControl(codePoint)
        || Character.getType(codePoint) == Character.FORMAT
        || Character.getType(codePoint) == Character.SURROGATE;
  }

  private static boolean isValidHost(String host) {
    if (host.length() > MAX_HOST_LENGTH) {
      return false;
    }
    for (String label : host.split("\\.", -1)) {
      if (!LDH_LABEL.matcher(label).matches()) {
        return false; // also rejects empty labels ("a..b", trailing dot)
      }
      if (label.regionMatches(true, 0, "xn--", 0, 4) && !isDecodablePunycode(label)) {
        return false;
      }
    }
    return true;
  }

  /** {@link IDN#toUnicode} returns its input unchanged when the label is not valid punycode. */
  private static boolean isDecodablePunycode(String label) {
    return !IDN.toUnicode(label).equalsIgnoreCase(label);
  }
}
