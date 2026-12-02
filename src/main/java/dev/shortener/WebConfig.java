package dev.shortener;

import dev.shortener.api.CreationRateLimitInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Applies the creation rate limit to the create endpoint only (Q2). The pattern is matched by
 * Spring MVC itself, so every request that maps to {@code POST /api/v1/urls} passes through it.
 * Redirect, details, analytics, health and documentation endpoints are not limited.
 */
@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebMvcConfigurer {

  private final CreationRateLimitInterceptor creationRateLimit;

  public WebConfig(CreationRateLimitInterceptor creationRateLimit) {
    this.creationRateLimit = creationRateLimit;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(creationRateLimit).addPathPatterns("/api/v1/urls");
  }
}
