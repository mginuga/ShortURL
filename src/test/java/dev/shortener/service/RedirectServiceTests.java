package dev.shortener.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.shortener.domain.Link;
import dev.shortener.domain.LinkNotFoundException;
import dev.shortener.persistence.LinkRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-02: AC-02.2 and D-21 (malformed codes never reach the database). */
class RedirectServiceTests {

  private final LinkRepository repository = mock(LinkRepository.class);
  private final RedirectService service = new RedirectService(repository);

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"abc", "abcdefgh", "abc-efg", "abc efg", "abcdéfg", "../../x"})
  void malformedCodeIsNotFoundWithoutDatabaseLookup(String code) {
    assertThatThrownBy(() -> service.resolve(code)).isInstanceOf(LinkNotFoundException.class);
    verifyNoInteractions(repository);
  }

  @Test
  void unknownCodeIsNotFound() {
    when(repository.findByShortCode("Zz9Zz9Z")).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.resolve("Zz9Zz9Z")).isInstanceOf(LinkNotFoundException.class);
  }

  @Test
  void knownCodeResolves() {
    Link link = new Link(1L, "Abc1234", "https://example.com/", Instant.EPOCH);
    when(repository.findByShortCode("Abc1234")).thenReturn(Optional.of(link));
    assertThat(service.resolve("Abc1234")).isSameAs(link);
  }
}
