package dev.shortener;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/** Test clock that tests can move, for UTC-boundary and monotonic-timestamp tests (D-07). */
public class MutableClock extends Clock {

  private final ZoneId zone;
  private volatile Instant instant;

  public MutableClock(Instant instant, ZoneId zone) {
    this.instant = instant;
    this.zone = zone;
  }

  public void set(Instant newInstant) {
    this.instant = newInstant;
  }

  @Override
  public ZoneId getZone() {
    return zone;
  }

  @Override
  public Clock withZone(ZoneId newZone) {
    return new MutableClock(instant, newZone);
  }

  @Override
  public Instant instant() {
    return instant;
  }
}
