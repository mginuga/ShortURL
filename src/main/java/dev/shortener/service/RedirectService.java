package dev.shortener.service;

import dev.shortener.domain.Link;
import dev.shortener.domain.LinkExpiredException;
import dev.shortener.domain.LinkNotFoundException;
import dev.shortener.domain.LinkStatus;
import dev.shortener.domain.ShortCode;
import dev.shortener.persistence.LinkRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.stereotype.Service;

/**
 * Resolves short codes and records redirect analytics (FR-02, FR-06, FR-07, FR-14).
 *
 * <p>Counts are <em>recorded successful redirect decisions</em>: not confirmed visits and not
 * unique visitors (AC-06.2). The lookup and the analytics write are separate autocommit statements
 * with no outer transaction (D-15), and an analytics failure never blocks a valid redirect (D-06,
 * H-04).
 */
@Service
public class RedirectService {

  /** Analytics writes that failed; the redirect was still served (NFR-09). */
  public static final String ANALYTICS_FAILURES_METRIC = "shortener.analytics.failures";

  private static final Logger log = LoggerFactory.getLogger(RedirectService.class);

  private final LinkRepository repository;
  private final Clock clock;
  private final Counter analyticsFailures;

  public RedirectService(LinkRepository repository, Clock clock, MeterRegistry meterRegistry) {
    this.repository = repository;
    this.clock = clock;
    this.analyticsFailures =
        Counter.builder(ANALYTICS_FAILURES_METRIC)
            .description("Redirect analytics writes that failed; the redirect was still served")
            .register(meterRegistry);
  }

  /**
   * Resolves the code and, when {@code count} is true (GET, never HEAD: D-20), records the
   * redirect. Unknown and malformed codes throw before anything is recorded (AC-06.3).
   */
  public Link redirect(String shortCode, boolean count) {
    Link link = resolve(shortCode);
    // One decision instant per redirect (B01), taken immediately after the lookup succeeds (BR-03):
    // the expiry check, lastAccessedAt and the UTC day all use it (D-07, D-27).
    Instant decisionInstant = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    // Expired GET and HEAD both return 410 and are never counted (AC-08.3, AC-08.4, B10).
    if (LinkStatus.at(link.expiresAt(), decisionInstant) == LinkStatus.EXPIRED) {
      throw new LinkExpiredException();
    }
    if (count) {
      recordSafely(link, decisionInstant);
    }
    return link;
  }

  /** Returns the link, or throws {@link LinkNotFoundException} for unknown or malformed codes. */
  private Link resolve(String shortCode) {
    if (!ShortCode.isWellFormed(shortCode)) {
      throw new LinkNotFoundException(); // no database lookup (D-21, AC-02.2)
    }
    return repository.findByShortCode(shortCode).orElseThrow(LinkNotFoundException::new);
  }

  private void recordSafely(Link link, Instant accessedAt) {
    // The same instant gives the timestamp and the UTC day (D-07, D-27).
    try {
      repository.recordRedirect(
          link.id(), accessedAt, LocalDate.ofInstant(accessedAt, ZoneOffset.UTC));
    } catch (RuntimeException e) {
      analyticsFailures.increment();
      // Code and category only: never the URL, SQL, parameters or the exception message (NFR-04).
      log.warn("event=analytics_failed shortCode={} category={}", link.shortCode(), category(e));
    }
  }

  private static String category(RuntimeException e) {
    if (e instanceof QueryTimeoutException) {
      return "timeout";
    }
    return e instanceof DataAccessException ? "data_access" : "internal";
  }
}
