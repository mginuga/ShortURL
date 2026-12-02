package dev.shortener.domain;

/**
 * Source of candidate short codes. An interface only because it is the approved test seam for
 * forcing collisions (ADR-3, AC-03.2).
 */
@FunctionalInterface
public interface ShortCodeGenerator {

  /** Returns a new candidate code; uniqueness is enforced by the database, not here. */
  String next();
}
