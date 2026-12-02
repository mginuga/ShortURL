package dev.shortener.validation;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import org.jspecify.annotations.Nullable;

/**
 * Parses the optional {@code expiresAt} (FR-08, AC-08.1, H-06): an absolute ISO-8601 timestamp that
 * must carry an offset. TTL input is not supported and there is no maximum horizon. The value is
 * never trimmed.
 */
public final class ExpiryParser {

  /**
   * The latest instant PostgreSQL {@code timestamptz} can store. This is a representability limit,
   * not a business horizon: without it, an extreme year would fail in the database with a 500.
   */
  static final Instant LATEST_STORABLE = Instant.parse("+294276-12-31T23:59:59.999999Z");

  private ExpiryParser() {}

  /**
   * Normalizes to a UTC instant truncated to microseconds, the precision PostgreSQL stores (B02).
   * Truncating before any comparison means the value compared is exactly the value persisted.
   *
   * @return null when {@code raw} is null (no expiry)
   * @throws InvalidExpiryException if malformed, missing an offset or not storable
   */
  public static @Nullable Instant parse(@Nullable String raw) {
    if (raw == null) {
      return null;
    }
    Instant instant;
    try {
      instant =
          OffsetDateTime.parse(raw, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
              .toInstant()
              .truncatedTo(ChronoUnit.MICROS);
    } catch (DateTimeParseException e) {
      throw new InvalidExpiryException(InvalidExpiryException.Reason.MALFORMED);
    }
    if (instant.isAfter(LATEST_STORABLE)) {
      throw new InvalidExpiryException(InvalidExpiryException.Reason.OUT_OF_RANGE);
    }
    return instant;
  }
}
