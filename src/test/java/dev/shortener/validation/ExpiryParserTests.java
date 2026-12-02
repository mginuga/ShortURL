package dev.shortener.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-08 AC-08.1 and B02: absolute ISO-8601 with an offset, normalized to UTC microseconds. */
class ExpiryParserTests {

  @Test
  void nullMeansNoExpiry() {
    assertThat(ExpiryParser.parse(null)).isNull();
  }

  @Test
  void utcAndNonUtcOffsetsNormalizeToTheSameUtcInstant() {
    assertThat(ExpiryParser.parse("2026-12-31T00:00:00Z"))
        .isEqualTo(Instant.parse("2026-12-31T00:00:00Z"));
    assertThat(ExpiryParser.parse("2026-12-31T05:30:00+05:30"))
        .isEqualTo(Instant.parse("2026-12-31T00:00:00Z"));
    assertThat(ExpiryParser.parse("2026-12-30T18:00:00-06:00"))
        .isEqualTo(Instant.parse("2026-12-31T00:00:00Z"));
  }

  @Test
  void subMicrosecondDigitsAreTruncatedNotRounded() {
    assertThat(ExpiryParser.parse("2026-12-31T00:00:00.123456999Z"))
        .isEqualTo(Instant.parse("2026-12-31T00:00:00.123456Z"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        " ",
        "2026-12-31T00:00:00", // no offset (AC-08.1)
        "2026-12-31", // date only
        "2026-12-31 00:00:00Z", // space instead of T
        " 2026-12-31T00:00:00Z", // never trimmed
        "2026-12-31T00:00:00Z ",
        "2026-13-01T00:00:00Z",
        "P30D", // TTL / duration input is not supported (H-06)
        "1798675200", // epoch seconds
        "tomorrow"
      })
  void malformedOrOffsetlessValuesAreRejected(String raw) {
    assertThatThrownBy(() -> ExpiryParser.parse(raw))
        .isInstanceOfSatisfying(
            InvalidExpiryException.class,
            e -> assertThat(e.reason()).isEqualTo(InvalidExpiryException.Reason.MALFORMED));
  }

  @Test
  void valuesPostgresCannotStoreAreRejectedAsOutOfRange() {
    assertThat(ExpiryParser.parse("+294276-12-31T23:59:59.999999Z"))
        .isEqualTo(ExpiryParser.LATEST_STORABLE);
    assertThatThrownBy(() -> ExpiryParser.parse("+294277-01-01T00:00:00Z"))
        .isInstanceOfSatisfying(
            InvalidExpiryException.class,
            e -> assertThat(e.reason()).isEqualTo(InvalidExpiryException.Reason.OUT_OF_RANGE));
  }

  @Test
  void detailsNeverEchoTheInput() {
    for (InvalidExpiryException.Reason reason : InvalidExpiryException.Reason.values()) {
      assertThat(reason.detail()).doesNotContain("tomorrow").doesNotContain("294277");
    }
  }
}
