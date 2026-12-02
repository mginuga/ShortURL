package dev.shortener;

import dev.shortener.domain.ShortCodeGenerator;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;

/**
 * Deterministic generator seam (AC-03.2, AC-03.3): returns scripted codes first, then falls back to
 * the real generator. Thread-safe because the shared test context may serve concurrent calls.
 */
public class ScriptedShortCodeGenerator implements ShortCodeGenerator {

  private final ShortCodeGenerator fallback;
  private final Deque<String> scripted = new ArrayDeque<>();

  public ScriptedShortCodeGenerator(ShortCodeGenerator fallback) {
    this.fallback = fallback;
  }

  public synchronized void script(String... codes) {
    Collections.addAll(scripted, codes);
  }

  public synchronized void clear() {
    scripted.clear();
  }

  @Override
  public synchronized String next() {
    String code = scripted.pollFirst();
    return code != null ? code : fallback.next();
  }
}
