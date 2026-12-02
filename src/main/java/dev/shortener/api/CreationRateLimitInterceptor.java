package dev.shortener.api;

import dev.shortener.service.CreationRateLimiter;
import dev.shortener.service.RateLimitExceededException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.HexFormat;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Admission control for {@code POST /api/v1/urls} (Q2). It runs after handler mapping and
 * <em>before</em> the request body is read, so every attempt that reaches the create handler
 * counts, including malformed JSON and invalid URLs, and a refused attempt never reaches validation
 * or the database. Requests that MVC refuses before choosing the handler (405, 415) never reach
 * creation and are not counted.
 *
 * <p>Client identity is only the TCP peer address ({@link HttpServletRequest#getRemoteAddr()}).
 * Forwarded headers are ignored ({@code server.forward-headers-strategy=none}, D-24). Limiter or
 * key errors propagate, and the create is refused with 500 rather than admitted.
 */
@Component
public class CreationRateLimitInterceptor implements HandlerInterceptor {

  private final CreationRateLimiter limiter;

  public CreationRateLimitInterceptor(CreationRateLimiter limiter) {
    this.limiter = limiter;
  }

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (!"POST".equals(request.getMethod())) {
      return true;
    }
    CreationRateLimiter.Decision decision = limiter.tryAcquire(clientKey(request.getRemoteAddr()));
    if (!decision.admitted()) {
      throw new RateLimitExceededException(decision.retryAfterSeconds());
    }
    return true;
  }

  /**
   * Normalized key for a literal peer address (no DNS: {@link InetAddress#ofLiteral}). IPv4 and
   * IPv4-mapped IPv6 give the dotted IPv4 form. Other IPv6 addresses are grouped by their /64
   * prefix (Q8), so equivalent spellings ({@code ::1}, {@code 0:0:0:0:0:0:0:1}) share one key.
   *
   * @throws IllegalArgumentException if the address is not a literal (fails closed)
   */
  static String clientKey(String remoteAddress) {
    InetAddress address = InetAddress.ofLiteral(remoteAddress);
    if (address instanceof Inet4Address) {
      return "4:" + address.getHostAddress();
    }
    if (address instanceof Inet6Address) {
      byte[] bytes = address.getAddress();
      return "6:" + HexFormat.of().formatHex(bytes, 0, 8) + "::/64";
    }
    throw new IllegalArgumentException("Unsupported address type");
  }
}
