package dev.shortener;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Scenario C abuse controls (NFR-14, H-13, D-32, Q3, Q7, Q11), validated at startup.
 *
 * @param createLimit creation attempts admitted per client key per window (default 10)
 * @param createWindow fixed-window length (default 60 s, whole seconds, at least 1 s)
 * @param maxTrackedKeys maximum client keys held in memory (default 10,000)
 */
@ConfigurationProperties("app.abuse")
public record AbuseProperties(
    @DefaultValue("10") int createLimit,
    @DefaultValue("60s") Duration createWindow,
    @DefaultValue("10000") int maxTrackedKeys) {

  public AbuseProperties {
    if (createLimit < 1) {
      throw new IllegalArgumentException("app.abuse.create-limit must be at least 1");
    }
    if (createWindow == null
        || createWindow.compareTo(Duration.ofSeconds(1)) < 0
        || createWindow.toNanosPart() != 0) {
      throw new IllegalArgumentException("app.abuse.create-window must be whole seconds, >= 1s");
    }
    if (maxTrackedKeys < 1) {
      throw new IllegalArgumentException("app.abuse.max-tracked-keys must be at least 1");
    }
  }
}
