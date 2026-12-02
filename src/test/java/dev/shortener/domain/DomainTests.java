package dev.shortener.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** D-01 code format and generator; AC-02.1 ASCII-safe redirect target. */
class DomainTests {

  @Test
  void generatorProducesWellFormedCodesUsingTheWholeAlphabet() {
    SecureRandomShortCodeGenerator generator = new SecureRandomShortCodeGenerator();
    Set<String> codes = new HashSet<>();
    Set<Character> seen = new HashSet<>();
    for (int i = 0; i < 5_000; i++) {
      String code = generator.next();
      assertThat(ShortCode.isWellFormed(code)).as(code).isTrue();
      codes.add(code);
      code.chars().forEach(c -> seen.add((char) c));
    }
    assertThat(codes).hasSize(5_000); // 62^7 ≈ 3.5e12: a repeat here would indicate a defect
    assertThat(seen).hasSize(ShortCode.ALPHABET.length());
  }

  @Test
  void shortCodeFormatIsSevenCaseSensitiveBase62Characters() {
    assertThat(ShortCode.isWellFormed("abcDEF9")).isTrue();
    assertThat(ShortCode.isWellFormed("abcdef")).isFalse();
    assertThat(ShortCode.isWellFormed("abcdefgh")).isFalse();
    assertThat(ShortCode.isWellFormed("abc-efg")).isFalse();
    assertThat(ShortCode.isWellFormed("abcdéfg")).isFalse();
    assertThat(ShortCode.isWellFormed(null)).isFalse();
  }

  @Test
  void asciiUrlIsRedirectedUnchanged() {
    String url = "https://Example.com:8443/a%20b?q=1&r=%2F#Frag";
    assertThat(link(url).redirectUri().toString()).isEqualTo(url);
  }

  @Test
  void nonAsciiCharactersArePercentEncodedAsUtf8() {
    assertThat(link("https://example.com/café?q=日本#ü").redirectUri().toString())
        .isEqualTo("https://example.com/caf%C3%A9?q=%E6%97%A5%E6%9C%AC#%C3%BC");
  }

  private static Link link(String url) {
    return new Link(1L, "Abc1234", url, Instant.EPOCH, null);
  }
}
