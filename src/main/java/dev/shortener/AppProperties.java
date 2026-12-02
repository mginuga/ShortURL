package dev.shortener;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Application settings. {@code app.base-url} is the only source of generated short URLs; the
 * request {@code Host} and forwarded headers are never used (D-08, AC-01.2).
 */
@ConfigurationProperties("app")
public record AppProperties(URI baseUrl) {

  public AppProperties {
    if (baseUrl == null) {
      throw new IllegalArgumentException("app.base-url is required");
    }
    String scheme = baseUrl.getScheme();
    if (scheme == null
        || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
        || baseUrl.getHost() == null
        || baseUrl.getRawUserInfo() != null
        || baseUrl.getRawQuery() != null
        || baseUrl.getRawFragment() != null) {
      throw new IllegalArgumentException(
          "app.base-url must be an absolute http(s) URL without user info, query or fragment");
    }
    String text = baseUrl.toString();
    if (text.endsWith("/")) {
      baseUrl = URI.create(text.substring(0, text.length() - 1));
    }
  }

  /** The public short URL for a code: configured base URL + {@code /r/} + code (AC-01.1). */
  public String shortUrl(String shortCode) {
    return baseUrl + "/r/" + shortCode;
  }
}
