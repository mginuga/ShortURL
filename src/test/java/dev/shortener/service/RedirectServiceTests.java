package dev.shortener.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.shortener.MutableClock;
import dev.shortener.domain.Link;
import dev.shortener.domain.LinkExpiredException;
import dev.shortener.domain.LinkNotFoundException;
import dev.shortener.persistence.LinkRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.QueryTimeoutException;

/** FR-02 (AC-02.2, D-21) and the analytics rules of FR-06, FR-07 and FR-14 at service level. */
class RedirectServiceTests {

  /** Just before UTC midnight; the clock's own zone (UTC+14) is already on the next day. */
  private static final Instant NOW = Instant.parse("2026-12-02T23:59:59.999999999Z");

  private static final Link LINK =
      new Link(42L, "Abc1234", "https://example.com/", Instant.EPOCH, null);

  private final LinkRepository repository = mock(LinkRepository.class);
  private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
  private final RedirectService service =
      new RedirectService(repository, Clock.fixed(NOW, ZoneId.of("Pacific/Kiritimati")), meters);

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"abc", "abcdefgh", "abc-efg", "abc efg", "abcdéfg", "../../x"})
  void malformedCodeIsNotFoundWithoutDatabaseLookup(String code) {
    assertThatThrownBy(() -> service.redirect(code, true))
        .isInstanceOf(LinkNotFoundException.class);
    verifyNoInteractions(repository);
  }

  @Test
  void unknownCodeIsNotFoundAndNothingIsRecorded() {
    when(repository.findByShortCode("Zz9Zz9Z")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.redirect("Zz9Zz9Z", true))
        .isInstanceOf(LinkNotFoundException.class);
    verify(repository, never()).recordRedirect(anyLong(), any(), any());
  }

  @Test
  void getRecordsOneRedirectWithUtcDateFromTheSameMicrosecondInstant() {
    when(repository.findByShortCode("Abc1234")).thenReturn(Optional.of(LINK));

    assertThat(service.redirect("Abc1234", true)).isSameAs(LINK);

    verify(repository)
        .recordRedirect(
            42L, Instant.parse("2026-12-02T23:59:59.999999Z"), LocalDate.parse("2026-12-02"));
    assertThat(failures()).isZero();
  }

  @Test
  void headResolvesButNeverRecords() {
    when(repository.findByShortCode("Abc1234")).thenReturn(Optional.of(LINK));

    assertThat(service.redirect("Abc1234", false)).isSameAs(LINK);

    verify(repository, never()).recordRedirect(anyLong(), any(), any());
  }

  @Test
  void analyticsFailureStillReturnsTheLinkAndIncrementsTheFailureCounter() {
    when(repository.findByShortCode("Abc1234")).thenReturn(Optional.of(LINK));
    doThrow(new QueryTimeoutException("canceling statement due to statement timeout"))
        .when(repository)
        .recordRedirect(anyLong(), any(), any());

    assertThat(service.redirect("Abc1234", true)).isSameAs(LINK);
    assertThat(service.redirect("Abc1234", true)).isSameAs(LINK);

    assertThat(failures()).isEqualTo(2.0);
  }

  @Test
  void unexpectedAnalyticsErrorIsAlsoIsolated() {
    when(repository.findByShortCode("Abc1234")).thenReturn(Optional.of(LINK));
    doThrow(new IllegalStateException("boom"))
        .when(repository)
        .recordRedirect(anyLong(), any(), any());

    assertThat(service.redirect("Abc1234", true)).isSameAs(LINK);
    assertThat(failures()).isEqualTo(1.0);
  }

  // --- FR-08: expiry uses the same decision instant as analytics (B01, B10) ---------------------

  @Test
  void linkExpiringOneMicrosecondAfterTheDecisionInstantIsRedirectedAndRecordedAtThatInstant() {
    Link link =
        new Link(
            42L,
            "Abc1234",
            "https://example.com/",
            Instant.EPOCH,
            Instant.parse("2026-12-03T00:00:00Z"));
    when(repository.findByShortCode("Abc1234")).thenReturn(Optional.of(link));

    assertThat(service.redirect("Abc1234", true)).isSameAs(link);

    verify(repository)
        .recordRedirect(
            42L, Instant.parse("2026-12-02T23:59:59.999999Z"), LocalDate.parse("2026-12-02"));
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false}) // GET counts, HEAD does not: both are 410 when expired
  void linkExpiringAtTheDecisionInstantIsGoneAndNeverRecorded(boolean count) {
    Link link =
        new Link(
            42L,
            "Abc1234",
            "https://example.com/",
            Instant.EPOCH,
            Instant.parse("2026-12-02T23:59:59.999999Z"));
    when(repository.findByShortCode("Abc1234")).thenReturn(Optional.of(link));

    assertThatThrownBy(() -> service.redirect("Abc1234", count))
        .isInstanceOf(LinkExpiredException.class);
    verify(repository, never()).recordRedirect(anyLong(), any(), any());
  }

  /**
   * BR-03 (ChatGPT review): the decision instant is taken after the lookup succeeds. A link that
   * expires while the lookup is in flight is therefore 410 and not counted, rather than redirected
   * on a stale instant from before the lookup.
   */
  @Test
  void linkThatExpiresDuringTheLookupIsGoneAndNotCounted() {
    Instant expiry = Instant.parse("2026-12-02T12:00:00Z");
    MutableClock clock = new MutableClock(expiry.minusNanos(1_000), ZoneId.of("UTC"));
    Link link = new Link(42L, "Abc1234", "https://example.com/", Instant.EPOCH, expiry);
    when(repository.findByShortCode("Abc1234"))
        .thenAnswer(invocation -> {
          clock.set(expiry); // time passes while the database answers
          return Optional.of(link);
        });
    RedirectService lookupSensitive = new RedirectService(repository, clock, meters);

    assertThatThrownBy(() -> lookupSensitive.redirect("Abc1234", true))
        .isInstanceOf(LinkExpiredException.class);
    verify(repository, never()).recordRedirect(anyLong(), any(), any());
  }

  /** BR-03: the instant recorded is the one taken after the lookup, not before it. */
  @Test
  void analyticsUseTheInstantTakenAfterTheLookup() {
    Instant before = Instant.parse("2026-12-02T23:59:59.999999Z");
    Instant after = Instant.parse("2026-12-03T00:00:00.000001Z");
    MutableClock clock = new MutableClock(before, ZoneId.of("UTC"));
    when(repository.findByShortCode("Abc1234"))
        .thenAnswer(invocation -> {
          clock.set(after);
          return Optional.of(LINK);
        });

    new RedirectService(repository, clock, meters).redirect("Abc1234", true);

    verify(repository).recordRedirect(42L, after, LocalDate.parse("2026-12-03"));
  }

  private double failures() {
    return meters.get(RedirectService.ANALYTICS_FAILURES_METRIC).counter().count();
  }
}
