package dev.shortener.service;

import dev.shortener.domain.LinkStatus;

/**
 * A read result with its status computed at one decision instant (architecture §4: status is
 * computed, never stored).
 */
public record WithStatus<T>(T value, LinkStatus status) {}
