package dev.shortener.service;

import dev.shortener.domain.Link;
import dev.shortener.domain.LinkAnalytics;
import dev.shortener.domain.LinkDetails;
import dev.shortener.domain.LinkNotFoundException;
import dev.shortener.domain.LinkStatus;
import dev.shortener.domain.ShortCode;
import dev.shortener.domain.ShortCodeExhaustedException;
import dev.shortener.domain.ShortCodeGenerator;
import dev.shortener.persistence.LinkRepository;
import dev.shortener.validation.ExpiryParser;
import dev.shortener.validation.InvalidExpiryException;
import dev.shortener.validation.UrlValidator;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Creates short links (FR-01, FR-03, FR-05, FR-07, FR-09). */
@Service
public class LinkService {

  /** Total allocation attempts before giving up with 503 (D-16, H-05). */
  static final int MAX_ATTEMPTS = 3;

  private static final Logger log = LoggerFactory.getLogger(LinkService.class);

  private final UrlValidator validator;
  private final ShortCodeGenerator generator;
  private final LinkRepository repository;
  private final Clock clock;

  public LinkService(
      UrlValidator validator,
      ShortCodeGenerator generator,
      LinkRepository repository,
      Clock clock) {
    this.validator = validator;
    this.generator = generator;
    this.repository = repository;
    this.clock = clock;
  }

  /**
   * Validates and stores {@code originalUrl} exactly as submitted under a new code. Every call
   * creates an independent link, even for a repeated destination (D-09).
   *
   * @param expiresAt optional ISO-8601 timestamp with an offset (FR-08); null means no expiry
   */
  public Link create(String originalUrl, @Nullable String expiresAt) {
    validator.validate(originalUrl);
    Instant createdAt = now(); // UTC, µs (D-07)
    // Both instants are UTC and truncated to µs, so this compares exactly what is stored (B02).
    Instant expiry = ExpiryParser.parse(expiresAt);
    if (expiry != null && !expiry.isAfter(createdAt)) {
      throw new InvalidExpiryException(InvalidExpiryException.Reason.NOT_AFTER_CREATION);
    }

    for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
      String code = generator.next();
      Optional<Long> id = repository.insertIfCodeFree(code, originalUrl, createdAt, expiry);
      if (id.isPresent()) {
        log.info("event=link_created shortCode={}", code);
        return new Link(id.get(), code, originalUrl, createdAt, expiry);
      }
      log.warn("event=short_code_collision attempt={}", attempt);
    }
    log.warn("event=short_code_exhausted attempts={}", MAX_ATTEMPTS);
    throw new ShortCodeExhaustedException(MAX_ATTEMPTS);
  }

  /** Link details with totals (FR-06, FR-07). Malformed codes are rejected without a lookup. */
  public WithStatus<LinkDetails> details(String shortCode) {
    requireWellFormed(shortCode);
    LinkDetails details = repository.findDetails(shortCode).orElseThrow(LinkNotFoundException::new);
    return new WithStatus<>(details, LinkStatus.at(details.expiresAt(), now()));
  }

  /** Total and per-UTC-day counts from one consistent read (FR-06, FR-14). */
  public WithStatus<LinkAnalytics> analytics(String shortCode) {
    requireWellFormed(shortCode);
    LinkAnalytics analytics =
        repository.findAnalytics(shortCode).orElseThrow(LinkNotFoundException::new);
    return new WithStatus<>(analytics, LinkStatus.at(analytics.expiresAt(), now()));
  }

  private Instant now() {
    return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
  }

  private static void requireWellFormed(String shortCode) {
    if (!ShortCode.isWellFormed(shortCode)) {
      throw new LinkNotFoundException();
    }
  }
}
