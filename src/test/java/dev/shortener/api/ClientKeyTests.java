package dev.shortener.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Scenario C client identity: literal peer address only, normalized, IPv6 grouped by /64 (Q8). */
class ClientKeyTests {

  @Test
  void ipv4IsKeyedByItsAddress() {
    assertThat(CreationRateLimitInterceptor.clientKey("192.0.2.1")).isEqualTo("4:192.0.2.1");
  }

  @Test
  void ipv4MappedIpv6IsTheSameClientAsIpv4() {
    assertThat(CreationRateLimitInterceptor.clientKey("::ffff:192.0.2.1"))
        .isEqualTo(CreationRateLimitInterceptor.clientKey("192.0.2.1"));
  }

  @Test
  void equivalentIpv6SpellingsShareAKey() {
    assertThat(CreationRateLimitInterceptor.clientKey("0:0:0:0:0:0:0:1"))
        .isEqualTo(CreationRateLimitInterceptor.clientKey("::1"));
  }

  @Test
  void ipv6IsGroupedBySlash64() {
    String a = CreationRateLimitInterceptor.clientKey("2001:db8:1:2:aaaa:bbbb:cccc:dddd");
    String b = CreationRateLimitInterceptor.clientKey("2001:db8:1:2::1");
    String otherPrefix = CreationRateLimitInterceptor.clientKey("2001:db8:1:3::1");
    assertThat(a).isEqualTo(b).isEqualTo("6:20010db800010002::/64");
    assertThat(otherPrefix).isNotEqualTo(a);
  }

  @Test
  void nonLiteralAddressFailsClosedWithoutDns() {
    assertThatThrownBy(() -> CreationRateLimitInterceptor.clientKey("example.com"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
