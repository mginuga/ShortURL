package dev.shortener.api;

import dev.shortener.domain.LinkExpiredException;
import dev.shortener.domain.LinkNotFoundException;
import dev.shortener.domain.ShortCodeExhaustedException;
import dev.shortener.service.RateLimitExceededException;
import dev.shortener.validation.InvalidExpiryException;
import dev.shortener.validation.InvalidUrlException;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * RFC 9457 Problem Details for every error (FR-10, D-04, D-29).
 *
 * <ul>
 *   <li>The inherited {@link ResponseEntityExceptionHandler} gives the framework-native 400
 *       (malformed JSON), 404 (no route), 405 and 415 responses with generic, safe details.
 *   <li>The handlers below add 400 (invalid URL or expiry), 404 (unknown or malformed code), 410
 *       (expired link), 503 (approved database-availability exceptions and code exhaustion) and 500
 *       (anything else).
 * </ul>
 *
 * Details are fixed strings: they never echo URLs, SQL, database or parser messages, class names or
 * stack traces. Logs carry only an event and a category (NFR-04).
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
  private static final URI ABOUT_BLANK = URI.create("about:blank");

  @ExceptionHandler(InvalidUrlException.class)
  ProblemDetail invalidUrl(InvalidUrlException ex) {
    return problem(HttpStatus.BAD_REQUEST, ex.reason().detail());
  }

  @ExceptionHandler(InvalidExpiryException.class)
  ProblemDetail invalidExpiry(InvalidExpiryException ex) {
    return problem(HttpStatus.BAD_REQUEST, ex.reason().detail());
  }

  @ExceptionHandler(LinkExpiredException.class)
  ProblemDetail expired(LinkExpiredException ex) {
    return problem(HttpStatus.GONE, "Short link has expired.");
  }

  @ExceptionHandler(LinkNotFoundException.class)
  ProblemDetail notFound(LinkNotFoundException ex) {
    return problem(HttpStatus.NOT_FOUND, "Short link not found.");
  }

  /** Q1: 429 with a positive integer Retry-After. The body never contains the client address. */
  @ExceptionHandler(RateLimitExceededException.class)
  ResponseEntity<ProblemDetail> rateLimited(RateLimitExceededException ex) {
    return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
        .header(HttpHeaders.RETRY_AFTER, Long.toString(ex.retryAfterSeconds()))
        .body(
            problem(HttpStatus.TOO_MANY_REQUESTS, "Too many link creation requests. Retry later."));
  }

  @ExceptionHandler(ShortCodeExhaustedException.class)
  ProblemDetail exhausted(ShortCodeExhaustedException ex) {
    return problem(HttpStatus.SERVICE_UNAVAILABLE, "Service temporarily unavailable.");
  }

  /** The approved database-availability exceptions only (D-29); others fall through to 500. */
  @ExceptionHandler({
    CannotGetJdbcConnectionException.class,
    CannotCreateTransactionException.class,
    DataAccessResourceFailureException.class,
    QueryTimeoutException.class
  })
  ProblemDetail databaseUnavailable(Exception ex) {
    log.warn("event=database_unavailable category=data_access");
    return problem(HttpStatus.SERVICE_UNAVAILABLE, "Service temporarily unavailable.");
  }

  @ExceptionHandler(Exception.class)
  ProblemDetail unexpected(Exception ex) {
    // No message or stack trace: either may contain the submitted URL or SQL (NFR-04).
    log.error("event=unexpected_error category=internal");
    return problem(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
  }

  /**
   * Built-in (400, 404, 405, 415) responses: add the explicit {@code type}. Spring 7 leaves it null
   * and omits it from JSON; AC-10.1 requires it to be present.
   */
  @Override
  protected ResponseEntity<Object> createResponseEntity(
      @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
    if (body instanceof ProblemDetail problem && problem.getType() == null) {
      problem.setType(ABOUT_BLANK);
    }
    return super.createResponseEntity(body, headers, statusCode, request);
  }

  private static ProblemDetail problem(HttpStatus status, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setType(ABOUT_BLANK);
    return problem;
  }
}
