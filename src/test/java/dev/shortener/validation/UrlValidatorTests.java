package dev.shortener.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.shortener.AppProperties;
import dev.shortener.validation.InvalidUrlException.Reason;
import java.net.URI;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-05: AC-05.1 (rejections), AC-05.2 (acceptances), AC-05.3 (length), AC-05.4 (no I/O). */
class UrlValidatorTests {

  private final UrlValidator validator =
      new UrlValidator(new AppProperties(URI.create("https://short.example")));

  static Stream<Arguments> rejected() {
    return Stream.of(
        // missing or blank
        Arguments.of(null, Reason.MISSING),
        Arguments.of("", Reason.MISSING),
        Arguments.of(" ", Reason.ILLEGAL_CHARACTER),
        Arguments.of("\t\n", Reason.ILLEGAL_CHARACTER),
        // whitespace anywhere: never trimmed
        Arguments.of(" https://example.com/", Reason.ILLEGAL_CHARACTER),
        Arguments.of("https://example.com/ ", Reason.ILLEGAL_CHARACTER),
        Arguments.of("https://example.com/a b", Reason.ILLEGAL_CHARACTER),
        Arguments.of("https://example.com/a b", Reason.ILLEGAL_CHARACTER), // no-break space
        Arguments.of("https://example.com/a　b", Reason.ILLEGAL_CHARACTER), // ideographic sp.
        // CR/LF and control characters
        Arguments.of("https://example.com/a\r\nSet-Cookie: x=1", Reason.ILLEGAL_CHARACTER),
        Arguments.of("https://example.com/a\nb", Reason.ILLEGAL_CHARACTER),
        Arguments.of("https://example.com/a\u0000b", Reason.ILLEGAL_CHARACTER),
        Arguments.of("https://example.com/a\u007Fb", Reason.ILLEGAL_CHARACTER),
        Arguments.of("https://example.com/a\u0085b", Reason.ILLEGAL_CHARACTER), // C1 control
        Arguments.of("https://example.com/a‮b", Reason.ILLEGAL_CHARACTER), // bidi override
        Arguments.of("https://example.com/a​b", Reason.ILLEGAL_CHARACTER), // zero width
        Arguments.of("https://example.com/a\uD800b", Reason.ILLEGAL_CHARACTER), // lone surrogate
        // relative or malformed
        Arguments.of("/relative/path", Reason.NOT_ABSOLUTE_URI),
        Arguments.of("example.com/path", Reason.NOT_ABSOLUTE_URI),
        Arguments.of("//example.com/path", Reason.NOT_ABSOLUTE_URI),
        Arguments.of("https://example.com/a|b", Reason.NOT_ABSOLUTE_URI),
        Arguments.of("https://example.com/%zz", Reason.NOT_ABSOLUTE_URI),
        Arguments.of("https://example.com\\@evil.example/", Reason.NOT_ABSOLUTE_URI),
        Arguments.of("http:example.com", Reason.NOT_ABSOLUTE_URI), // opaque
        // schemes other than http/https
        Arguments.of("javascript:alert(1)", Reason.NOT_ABSOLUTE_URI),
        Arguments.of("javascript://example.com/%0Aalert(1)", Reason.UNSUPPORTED_SCHEME),
        Arguments.of("data:text/html,hi", Reason.NOT_ABSOLUTE_URI),
        Arguments.of("file:///etc/passwd", Reason.UNSUPPORTED_SCHEME),
        Arguments.of("ftp://files.example/a", Reason.UNSUPPORTED_SCHEME),
        Arguments.of("mailto:someone@example.com", Reason.NOT_ABSOLUTE_URI),
        Arguments.of("httpx://example.com/", Reason.UNSUPPORTED_SCHEME),
        // missing or invalid host
        Arguments.of("https:///path", Reason.INVALID_HOST),
        Arguments.of("https:/path", Reason.INVALID_HOST),
        Arguments.of("https://", Reason.NOT_ABSOLUTE_URI),
        Arguments.of("https://exa_mple.com/", Reason.INVALID_HOST),
        Arguments.of("https://-example.com/", Reason.INVALID_HOST),
        Arguments.of("https://example-.com/", Reason.INVALID_HOST),
        Arguments.of("https://a..b/", Reason.INVALID_HOST),
        Arguments.of("https://example.com./", Reason.INVALID_HOST),
        Arguments.of("https://" + "a".repeat(64) + ".com/", Reason.INVALID_HOST),
        Arguments.of("https://ex%41mple.com/", Reason.INVALID_HOST),
        // invalid non-ASCII hosts: must be submitted as punycode
        Arguments.of("https://bücher.example/", Reason.INVALID_HOST),
        Arguments.of("https://例え.jp/", Reason.INVALID_HOST),
        Arguments.of("https://xn--zz.example/", Reason.INVALID_HOST), // not decodable punycode
        // user information (checked on the raw authority)
        Arguments.of("https://user@example.com/", Reason.USER_INFO),
        Arguments.of("https://user:password@example.com/", Reason.USER_INFO),
        Arguments.of("https://@example.com/", Reason.USER_INFO),
        Arguments.of("https://example.com@evil.example/", Reason.USER_INFO),
        // ports
        Arguments.of("https://example.com:0/", Reason.INVALID_PORT),
        Arguments.of("https://example.com:65536/", Reason.INVALID_PORT),
        Arguments.of("https://example.com:abc/", Reason.INVALID_HOST));
  }

  @ParameterizedTest
  @MethodSource("rejected")
  void rejectsWithSafeReason(String url, Reason expected) {
    assertThatThrownBy(() -> validator.validate(url))
        .isInstanceOfSatisfying(
            InvalidUrlException.class, e -> assertThat(e.reason()).isEqualTo(expected))
        .satisfies(e -> assertNoEcho(e.getMessage(), url));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "http://example.com",
        "https://example.com/",
        "HTTPS://EXAMPLE.COM/",
        "HtTp://Example.Com/Path",
        "https://example.com:8443/path",
        "http://example.com:80/",
        "https://example.com:65535/",
        "https://example.com/a/b/c?x=1&y=two#frag",
        "https://example.com/?",
        "https://example.com/#",
        "https://example.com/a%20b%0D%0A", // percent-encoded bytes are data, not raw CR/LF
        "https://sub.domain.example.co.uk/path",
        "https://xn--bcher-kva.example/", // punycode for bücher.example
        "https://XN--BCHER-KVA.example/",
        "https://example.com/café/日本?q=ü#ß", // valid non-ASCII path, query and fragment
        "https://does-not-exist.invalid/" // syntactic only: no DNS lookup (AC-05.4)
      })
  void acceptsValidHttpUrls(String url) {
    assertThatCode(() -> validator.validate(url)).doesNotThrowAnyException();
  }

  // --- AC-05.3: length in UTF-16 code units ------------------------------------------------------

  private static final String PREFIX = "https://example.com/";

  @Test
  void asciiBoundaryAccepts2048AndRejects2049() {
    String at2048 = PREFIX + "a".repeat(2048 - PREFIX.length());
    assertThat(at2048).hasSize(2048);
    assertThatCode(() -> validator.validate(at2048)).doesNotThrowAnyException();
    assertReason(at2048 + "a", Reason.TOO_LONG);
  }

  @Test
  void nonAsciiBoundaryCountsCharactersNotBytes() {
    String at2048 = PREFIX + "é".repeat(2048 - PREFIX.length()); // 2 UTF-8 bytes each
    assertThat(at2048).hasSize(2048);
    assertThatCode(() -> validator.validate(at2048)).doesNotThrowAnyException();
    assertReason(at2048 + "é", Reason.TOO_LONG);
  }

  @Test
  void supplementaryCharactersCountAsTwoUnitsSoTheLimitIsNeverLaxerThanPostgres() {
    // 😀 is one code point (one PostgreSQL character) but two UTF-16 units (two Java chars).
    String emoji = "😀";
    int units = 2048 - PREFIX.length(); // even, so it fills exactly with emoji
    String at2048 = PREFIX + emoji.repeat(units / 2);
    assertThat(at2048).hasSize(2048);
    assertThat(at2048.codePointCount(0, at2048.length())).isLessThan(2048);
    assertThatCode(() -> validator.validate(at2048)).doesNotThrowAnyException();
    assertReason(at2048 + "a", Reason.TOO_LONG);
  }

  private void assertReason(String url, Reason expected) {
    assertThatThrownBy(() -> validator.validate(url))
        .isInstanceOfSatisfying(
            InvalidUrlException.class, e -> assertThat(e.reason()).isEqualTo(expected));
  }

  private static void assertNoEcho(String message, String url) {
    if (url != null && url.length() > 3) {
      assertThat(message).doesNotContain(url.strip());
    }
  }

  // --- Scenario C destination rules (Q4, Q5). The two IP-literal hosts formerly in
  // acceptsValidHttpUrls ("https://192.0.2.10/path", "https://[2001:db8::1]:8080/path") are
  // now rejected by the approved Q4 decision and are listed below.

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://192.0.2.10/path",
        "https://[2001:db8::1]:8080/path",
        "http://127.0.0.1/",
        "http://10.0.0.1/",
        "http://8.8.8.8/", // public addresses too
        "http://169.254.169.254/latest",
        "http://0.0.0.0/",
        "http://127.1/", // shortened
        "http://127.0.1/",
        "http://2130706433/", // integer
        "http://0x7f000001/", // hexadecimal integer
        "http://0x7f.0.0.1/", // hexadecimal octet
        "http://0X7F.1/",
        "http://0177.0.0.1/", // octal
        "http://017700000001/",
        "http://127.0.0.1:8080/",
        "http://[::1]/",
        "http://[::ffff:127.0.0.1]/",
        "http://[fe80::1]/",
        "http://[0:0:0:0:0:0:0:1]:443/"
      })
  void rejectsIpLiteralHostsInEveryForm(String url) {
    assertThatThrownBy(() -> validator.validate(url))
        .isInstanceOfSatisfying(
            InvalidUrlException.class, e -> assertThat(e.reason()).isEqualTo(Reason.IP_LITERAL));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "http://localhost/",
        "http://LOCALHOST:8080/admin",
        "https://a.localhost/",
        "https://deep.sub.LocalHost/x"
      })
  void rejectsLocalhostAndItsSubdomains(String url) {
    assertThatThrownBy(() -> validator.validate(url))
        .isInstanceOfSatisfying(
            InvalidUrlException.class, e -> assertThat(e.reason()).isEqualTo(Reason.LOCALHOST));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://short.example/r/Abc1234",
        "http://SHORT.EXAMPLE/",
        "https://Short.Example:8443/x"
      })
  void rejectsTheShortenerHostInAnyCaseAndPort(String url) {
    assertThatThrownBy(() -> validator.validate(url))
        .isInstanceOfSatisfying(
            InvalidUrlException.class,
            e -> assertThat(e.reason()).isEqualTo(Reason.SELF_REFERENCE));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://example.com/",
        "https://sub.short.example/", // only the exact shortener host is self-reference
        "https://short.example.com/",
        "https://localhost.example/",
        "https://mylocalhost/",
        "https://1password.com/", // digits allowed when the last label is not numeric
        "https://123.example/",
        "https://example.co1/",
        "https://0xdead.example/"
      })
  void ordinaryHostnamesAreStillAccepted(String url) {
    assertThatCode(() -> validator.validate(url)).doesNotThrowAnyException();
  }
}
