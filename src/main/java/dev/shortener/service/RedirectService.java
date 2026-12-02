package dev.shortener.service;

import dev.shortener.domain.Link;
import dev.shortener.domain.LinkNotFoundException;
import dev.shortener.domain.ShortCode;
import dev.shortener.persistence.LinkRepository;
import org.springframework.stereotype.Service;

/**
 * Resolves short codes for redirects (FR-02). Analytics recording (GET only, never HEAD) is added
 * in MVP 3; this increment only resolves.
 */
@Service
public class RedirectService {

  private final LinkRepository repository;

  public RedirectService(LinkRepository repository) {
    this.repository = repository;
  }

  /** Returns the link, or throws {@link LinkNotFoundException} for unknown or malformed codes. */
  public Link resolve(String shortCode) {
    if (!ShortCode.isWellFormed(shortCode)) {
      throw new LinkNotFoundException(); // no database lookup (D-21, AC-02.2)
    }
    return repository.findByShortCode(shortCode).orElseThrow(LinkNotFoundException::new);
  }
}
