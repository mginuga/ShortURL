package dev.shortener.persistence;

import dev.shortener.domain.Link;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Explicit, parameterized SQL over the Flyway V1 schema (ADR-2). Every statement runs in
 * autocommit; there is no outer transaction.
 */
@Repository
public class LinkRepository {

  private final JdbcClient jdbc;

  public LinkRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * Inserts the link unless the code is taken (D-10, ADR-3). A collision returns empty instead of
   * raising an exception, so nothing is aborted and the existing row is untouched.
   *
   * @return the new row id, or empty if {@code shortCode} already exists
   */
  public Optional<Long> insertIfCodeFree(String shortCode, String originalUrl, Instant createdAt) {
    return jdbc.sql(
            """
            INSERT INTO short_link (short_code, original_url, created_at)
            VALUES (:shortCode, :originalUrl, :createdAt)
            ON CONFLICT (short_code) DO NOTHING
            RETURNING id
            """)
        .param("shortCode", shortCode)
        .param("originalUrl", originalUrl)
        .param("createdAt", OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC))
        .query(Long.class)
        .optional();
  }

  public Optional<Link> findByShortCode(String shortCode) {
    return jdbc.sql(
            """
            SELECT id, short_code, original_url, created_at
            FROM short_link
            WHERE short_code = :shortCode
            """)
        .param("shortCode", shortCode)
        .query(LinkRepository::mapLink)
        .optional();
  }

  private static Link mapLink(ResultSet rs, int rowNum) throws SQLException {
    return new Link(
        rs.getLong("id"),
        rs.getString("short_code"),
        rs.getString("original_url"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant());
  }
}
