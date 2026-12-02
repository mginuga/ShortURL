package dev.shortener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** D-08: the configured base URL is the only source of short URLs, and is checked at startup. */
class AppPropertiesTests {

  @Test
  void shortUrlIsBaseUrlPlusRedirectPath() {
    assertThat(new AppProperties(URI.create("https://sho.rt")).shortUrl("Abc1234"))
        .isEqualTo("https://sho.rt/r/Abc1234");
  }

  @Test
  void trailingSlashIsRemovedSoThereIsNoDoubleSlash() {
    assertThat(new AppProperties(URI.create("http://localhost:8080/")).shortUrl("Abc1234"))
        .isEqualTo("http://localhost:8080/r/Abc1234");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "localhost:8080",
        "/relative",
        "ftp://sho.rt",
        "https://u@sho.rt",
        "https://sho.rt?x=1"
      })
  void invalidBaseUrlFailsFast(String baseUrl) {
    assertThatThrownBy(() -> new AppProperties(URI.create(baseUrl)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
