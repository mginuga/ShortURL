package dev.shortener.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.shortener.AppProperties;
import dev.shortener.domain.Link;
import dev.shortener.domain.ShortCodeExhaustedException;
import dev.shortener.persistence.LinkRepository;
import dev.shortener.validation.InvalidUrlException;
import dev.shortener.validation.UrlValidator;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** FR-01, FR-03 (AC-03.2, AC-03.3), FR-07 (AC-07.1), FR-09 at the service level. */
class LinkServiceTests {

  private static final Instant NOW = Instant.parse("2026-12-02T23:59:59.987654321Z");
  private static final String URL = "https://example.com/a";

  private final LinkRepository repository = mock(LinkRepository.class);
  private final ArrayDeque<String> codes = new ArrayDeque<>();
  // A non-UTC zone: the stored instant must still be UTC and truncated to microseconds.
  private final Clock clock = Clock.fixed(NOW, ZoneId.of("Asia/Kolkata"));
  private final LinkService service =
      new LinkService(
          new UrlValidator(new AppProperties(URI.create("https://short.example"))),
          codes::removeFirst,
          repository,
          clock);

  @Test
  void createsLinkWithUtcTimestampTruncatedToMicroseconds() {
    codes.addAll(List.of("Abc1234"));
    Instant expected = Instant.parse("2026-12-02T23:59:59.987654Z");
    when(repository.insertIfCodeFree("Abc1234", URL, expected, null)).thenReturn(Optional.of(7L));

    Link link = service.create(URL, null);

    assertThat(link).isEqualTo(new Link(7L, "Abc1234", URL, expected, null));
  }

  @Test
  void collisionRetriesWithNextCode() {
    codes.addAll(List.of("Taken01", "Fresh02"));
    when(repository.insertIfCodeFree(eq("Taken01"), anyString(), any(), any()))
        .thenReturn(Optional.empty());
    when(repository.insertIfCodeFree(eq("Fresh02"), anyString(), any(), any()))
        .thenReturn(Optional.of(9L));

    assertThat(service.create(URL, null).shortCode()).isEqualTo("Fresh02");
    verify(repository, times(2)).insertIfCodeFree(anyString(), eq(URL), any(), any());
  }

  @Test
  void exactlyThreeAttemptsThenExhausted() {
    codes.addAll(List.of("Taken01", "Taken02", "Taken03", "NeverUs"));
    when(repository.insertIfCodeFree(anyString(), anyString(), any(), any()))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.create(URL, null))
        .isInstanceOf(ShortCodeExhaustedException.class);
    verify(repository, times(LinkService.MAX_ATTEMPTS))
        .insertIfCodeFree(anyString(), anyString(), any(), any());
    assertThat(codes).containsExactly("NeverUs");
  }

  @Test
  void invalidUrlNeverReachesTheGeneratorOrDatabase() {
    assertThatThrownBy(() -> service.create("ftp://example.com/", null))
        .isInstanceOf(InvalidUrlException.class);
    verifyNoInteractions(repository);
  }

  @Test
  void repeatedDestinationIsNotDeduplicated() {
    codes.addAll(List.of("First01", "Secnd02"));
    when(repository.insertIfCodeFree(anyString(), anyString(), any(), any()))
        .thenReturn(Optional.of(1L), Optional.of(2L));

    assertThat(service.create(URL, null).shortCode()).isEqualTo("First01");
    assertThat(service.create(URL, null).shortCode()).isEqualTo("Secnd02");
  }
}
