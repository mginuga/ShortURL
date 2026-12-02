package dev.shortener.service;

import static org.assertj.core.api.Assertions.assertThat;

import dev.shortener.AbuseProperties;
import dev.shortener.MutableClock;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** Scenario C limiter (NFR-14, H-13, Q3, Q6, Q7) with a controlled clock: no sleeps. */
class CreationRateLimiterTests {

  private static final Instant T0 = Instant.parse("2026-12-02T12:00:00Z");

  private final MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
  private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

  private CreationRateLimiter limiter(int limit, int maxKeys) {
    return new CreationRateLimiter(
        clock, new AbuseProperties(limit, Duration.ofSeconds(60), maxKeys), meters);
  }

  @Test
  void admitsExactlyTheLimitThenRefusesWithRetryAfter() {
    CreationRateLimiter limiter = limiter(10, 100);
    for (int i = 0; i < 10; i++) {
      assertThat(limiter.tryAcquire("4:192.0.2.1").admitted()).as("attempt %d", i + 1).isTrue();
    }
    clock.set(T0.plusMillis(20_500));
    CreationRateLimiter.Decision refused = limiter.tryAcquire("4:192.0.2.1");
    assertThat(refused.admitted()).isFalse();
    assertThat(refused.retryAfterSeconds()).isEqualTo(40); // 39.5 s rounded up
    assertThat(rejections("quota")).isEqualTo(1.0);
  }

  @Test
  void windowResetsExactlyAtItsEnd() {
    CreationRateLimiter limiter = limiter(2, 100);
    limiter.tryAcquire("k");
    limiter.tryAcquire("k");
    clock.set(T0.plusSeconds(60).minusNanos(1));
    assertThat(limiter.tryAcquire("k").admitted()).isFalse();
    assertThat(limiter.tryAcquire("k").retryAfterSeconds()).isEqualTo(1); // never 0
    clock.set(T0.plusSeconds(60));
    assertThat(limiter.tryAcquire("k").admitted()).isTrue();
  }

  @Test
  void keysAreIndependent() {
    CreationRateLimiter limiter = limiter(1, 100);
    assertThat(limiter.tryAcquire("a").admitted()).isTrue();
    assertThat(limiter.tryAcquire("a").admitted()).isFalse();
    assertThat(limiter.tryAcquire("b").admitted()).isTrue();
  }

  @Test
  void concurrentAttemptsOnOneKeyNeverExceedTheLimit() throws Exception {
    CreationRateLimiter limiter = limiter(10, 100);
    List<Boolean> results = concurrently(200, i -> limiter.tryAcquire("hot").admitted());
    assertThat(results.stream().filter(admitted -> admitted).count()).isEqualTo(10);
  }

  @Test
  void capacityIsStrictUnderConcurrentDistinctKeysAndNewKeysAreRefused() throws Exception {
    CreationRateLimiter limiter = limiter(10, 50);
    List<CreationRateLimiter.Decision> results =
        concurrently(500, i -> limiter.tryAcquire("key-" + i));

    assertThat(results.stream().filter(CreationRateLimiter.Decision::admitted).count())
        .isEqualTo(50);
    assertThat(limiter.trackedKeys()).isEqualTo(50);
    assertThat(results)
        .filteredOn(d -> !d.admitted())
        .allSatisfy(d -> assertThat(d.retryAfterSeconds()).isEqualTo(60));
    assertThat(rejections("capacity")).isEqualTo(450.0);
  }

  @Test
  void trackedKeysKeepTheirWindowsWhenCapacityIsExhausted() {
    CreationRateLimiter limiter = limiter(3, 2);
    limiter.tryAcquire("a");
    limiter.tryAcquire("b");
    assertThat(limiter.tryAcquire("c").admitted()).isFalse(); // new key refused (Q6)
    assertThat(limiter.tryAcquire("a").admitted()).isTrue(); // existing key still governed
    assertThat(limiter.tryAcquire("a").admitted()).isTrue();
    assertThat(limiter.tryAcquire("a").admitted()).isFalse(); // by its own quota
  }

  @Test
  void expiredEntriesAreRemovedAndCapacityRecovers() {
    CreationRateLimiter limiter = limiter(10, 3);
    limiter.tryAcquire("a");
    clock.set(T0.plusSeconds(30));
    limiter.tryAcquire("b");
    limiter.tryAcquire("c");
    assertThat(limiter.tryAcquire("d").admitted()).isFalse();

    clock.set(T0.plusSeconds(60)); // only "a" has expired
    assertThat(limiter.tryAcquire("d").admitted()).isTrue();
    assertThat(limiter.trackedKeys()).isEqualTo(3);
    assertThat(limiter.tryAcquire("e").admitted()).isFalse();

    clock.set(T0.plusSeconds(90)); // "b" and "c" have expired
    assertThat(limiter.tryAcquire("e").admitted()).isTrue();
    assertThat(limiter.tryAcquire("f").admitted()).isTrue();
    assertThat(limiter.trackedKeys()).isEqualTo(3);
  }

  @Test
  void metricsCarryOnlyTheReasonTag() {
    CreationRateLimiter limiter = limiter(1, 1);
    limiter.tryAcquire("4:203.0.113.9");
    limiter.tryAcquire("4:203.0.113.9");
    limiter.tryAcquire("4:203.0.113.10");
    for (Meter meter : meters.getMeters()) {
      assertThat(meter.getId().getTags())
          .allSatisfy(tag -> assertThat(tag.getKey()).isEqualTo("reason"));
      assertThat(meter.getId().toString()).doesNotContain("203.0.113");
    }
    assertThat(rejections("quota")).isEqualTo(1.0);
    assertThat(rejections("capacity")).isEqualTo(1.0);
  }

  private double rejections(String reason) {
    return meters
        .get(CreationRateLimiter.REJECTIONS_METRIC)
        .tag("reason", reason)
        .counter()
        .count();
  }

  interface Task<T> {
    T run(int index);
  }

  private static <T> List<T> concurrently(int n, Task<T> task) throws Exception {
    CountDownLatch gate = new CountDownLatch(1);
    try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
      List<Future<T>> futures = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        int index = i;
        futures.add(
            pool.submit(() -> {
              gate.await();
              return task.run(index);
            }));
      }
      gate.countDown();
      List<T> results = new ArrayList<>();
      for (Future<T> future : futures) {
        results.add(future.get(30, TimeUnit.SECONDS));
      }
      return results;
    }
  }
}
