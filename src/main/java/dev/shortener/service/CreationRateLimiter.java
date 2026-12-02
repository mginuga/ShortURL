package dev.shortener.service;

import dev.shortener.AbuseProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Per-instance, in-memory fixed-window limiter for link creation (NFR-14, H-13, D-24, D-32, Q2–Q8).
 *
 * <ul>
 *   <li>Each client key gets {@code createLimit} attempts per window. The window starts at the
 *       key's first admitted attempt.
 *   <li>At most {@code maxTrackedKeys} keys are held. When a new key arrives at capacity, expired
 *       windows are removed. If none can be removed, the new key is refused (Q6); keys already
 *       tracked keep their own windows.
 *   <li>One lock guards all state. Admission is a few map operations, and the capacity scan runs
 *       only once the earliest window has expired, so the bound is strict even under concurrency.
 *   <li>Keys live only in memory. They are never logged, persisted or used as metric labels (§7).
 * </ul>
 */
@Service
public class CreationRateLimiter {

  /** Rejected creation attempts, tagged only by reason ({@code quota} or {@code capacity}). */
  public static final String REJECTIONS_METRIC = "shortener.ratelimit.rejections";

  /** Admission outcome. {@code retryAfterSeconds} is at least 1 when not admitted. */
  public record Decision(boolean admitted, long retryAfterSeconds) {
    static final Decision ADMITTED = new Decision(true, 0);
  }

  private static final class Window {
    final Instant end;
    int used;

    Window(Instant end) {
      this.end = end;
    }
  }

  private final Clock clock;
  private final int limit;
  private final Duration window;
  private final int maxKeys;
  private final Counter quotaRejections;
  private final Counter capacityRejections;

  private final Map<String, Window> windows = new HashMap<>();
  private Instant earliestEnd = Instant.MAX;

  public CreationRateLimiter(Clock clock, AbuseProperties properties, MeterRegistry meters) {
    this.clock = clock;
    this.limit = properties.createLimit();
    this.window = properties.createWindow();
    this.maxKeys = properties.maxTrackedKeys();
    this.quotaRejections = rejections(meters, "quota");
    this.capacityRejections = rejections(meters, "capacity");
  }

  /** Counts one creation attempt for {@code clientKey} and decides whether to admit it. */
  public synchronized Decision tryAcquire(String clientKey) {
    Instant now = clock.instant();
    Window current = windows.get(clientKey);
    if (current != null && !now.isBefore(current.end)) {
      windows.remove(clientKey); // the key's window has ended: start afresh
      current = null;
    }
    if (current == null) {
      if (windows.size() >= maxKeys) {
        removeExpired(now);
      }
      if (windows.size() >= maxKeys) {
        capacityRejections.increment();
        return new Decision(false, secondsUntil(earliestEnd, now));
      }
      current = new Window(now.plus(window));
      windows.put(clientKey, current);
      if (current.end.isBefore(earliestEnd)) {
        earliestEnd = current.end;
      }
    }
    if (current.used >= limit) {
      quotaRejections.increment();
      return new Decision(false, secondsUntil(current.end, now));
    }
    current.used++;
    return Decision.ADMITTED;
  }

  /** Number of client keys currently held (bounded by {@code maxTrackedKeys}). */
  public synchronized int trackedKeys() {
    return windows.size();
  }

  /** Forgets every window. For tests and operational resets; not exposed over HTTP. */
  public synchronized void clear() {
    windows.clear();
    earliestEnd = Instant.MAX;
  }

  private void removeExpired(Instant now) {
    if (now.isBefore(earliestEnd)) {
      return; // nothing can have expired yet: avoids a full scan per refused key
    }
    Instant nextEarliest = Instant.MAX;
    for (Iterator<Window> it = windows.values().iterator(); it.hasNext(); ) {
      Window w = it.next();
      if (!now.isBefore(w.end)) {
        it.remove();
      } else if (w.end.isBefore(nextEarliest)) {
        nextEarliest = w.end;
      }
    }
    earliestEnd = nextEarliest;
  }

  /** Whole seconds until {@code end}, rounded up and at least 1 (a valid Retry-After). */
  private static long secondsUntil(Instant end, Instant now) {
    long millis = Duration.between(now, end).toMillis();
    return Math.max(1, (millis + 999) / 1000);
  }

  private static Counter rejections(MeterRegistry meters, String reason) {
    return Counter.builder(REJECTIONS_METRIC)
        .description("Link creation attempts refused by the rate limiter")
        .tag("reason", reason)
        .register(meters);
  }
}
