package dev.shortener.persistence;

import dev.shortener.domain.Link;
import dev.shortener.domain.LinkAnalytics;
import dev.shortener.domain.LinkAnalytics.DailyCount;
import dev.shortener.domain.LinkDetails;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Explicit, parameterized SQL over the Flyway V1 schema (ADR-2). Every statement runs in
 * autocommit; there is no outer transaction.
 */
@Repository
public class LinkRepository {

  /**
   * Columns every single-link read selects (B05). A schema change to the link row is made here
   * once, so the redirect and details reads cannot drift apart. A constant, never user input.
   */
  private static final String LINK_COLUMNS = "id, short_code, original_url, created_at, expires_at";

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
  public Optional<Long> insertIfCodeFree(
      String shortCode, String originalUrl, Instant createdAt, @Nullable Instant expiresAt) {
    return jdbc.sql(
            """
            INSERT INTO short_link (short_code, original_url, created_at, expires_at)
            VALUES (:shortCode, :originalUrl, :createdAt, :expiresAt)
            ON CONFLICT (short_code) DO NOTHING
            RETURNING id
            """)
        .param("shortCode", shortCode)
        .param("originalUrl", originalUrl)
        .param("createdAt", OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC))
        .param("expiresAt", utc(expiresAt), Types.TIMESTAMP_WITH_TIMEZONE)
        .query(Long.class)
        .optional();
  }

  public Optional<Link> findByShortCode(String shortCode) {
    return jdbc.sql("SELECT " + LINK_COLUMNS + " FROM short_link WHERE short_code = :shortCode")
        .param("shortCode", shortCode)
        .query(LinkRepository::mapLink)
        .optional();
  }

  /**
   * Records one redirect atomically (D-05, D-27, ADR-4): one statement increments the total, moves
   * {@code last_accessed_at} forward only ({@code GREATEST}, AC-07.3) and upserts the daily count
   * from the updated parent row. Autocommit, no outer transaction (D-15); bounded by {@code
   * statement_timeout} (D-28).
   *
   * @param utcDate the UTC date of {@code accessedAt}, derived in Java (D-27)
   */
  public void recordRedirect(long linkId, Instant accessedAt, LocalDate utcDate) {
    jdbc.sql(
            """
            WITH updated AS (
              UPDATE short_link
                 SET total_redirects = total_redirects + 1,
                     last_accessed_at = GREATEST(last_accessed_at, :accessedAt)
               WHERE id = :linkId
              RETURNING id)
            INSERT INTO link_daily_stat (link_id, stat_date, redirect_count)
            SELECT id, :utcDate, 1 FROM updated
            ON CONFLICT (link_id, stat_date)
              DO UPDATE SET redirect_count = link_daily_stat.redirect_count + 1
            """)
        .param("linkId", linkId)
        .param("accessedAt", OffsetDateTime.ofInstant(accessedAt, ZoneOffset.UTC))
        .param("utcDate", utcDate)
        .update();
  }

  public Optional<LinkDetails> findDetails(String shortCode) {
    return jdbc.sql(
            "SELECT "
                + LINK_COLUMNS
                + ", last_accessed_at, total_redirects FROM short_link"
                + " WHERE short_code = :shortCode")
        .param("shortCode", shortCode)
        .query((rs, rowNum) ->
            new LinkDetails(
                rs.getString("short_code"),
                rs.getString("original_url"),
                instant(rs, "created_at"),
                instant(rs, "expires_at"),
                instant(rs, "last_accessed_at"),
                rs.getLong("total_redirects")))
        .optional();
  }

  /**
   * One statement, therefore one snapshot: the total and the daily rows are consistent even while
   * redirects are being recorded (AC-14.3, architecture §5 "Analytics read").
   */
  public Optional<LinkAnalytics> findAnalytics(String shortCode) {
    List<Map<String, Object>> rows =
        jdbc.sql(
                """
                SELECT l.short_code, l.expires_at, l.total_redirects, d.stat_date, d.redirect_count
                FROM short_link l
                LEFT JOIN link_daily_stat d ON d.link_id = l.id
                WHERE l.short_code = :shortCode
                ORDER BY d.stat_date
                """)
            .param("shortCode", shortCode)
            .query()
            .listOfRows();
    if (rows.isEmpty()) {
      return Optional.empty();
    }
    List<DailyCount> daily = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      if (row.get("stat_date") != null) {
        daily.add(
            new DailyCount(
                ((java.sql.Date) row.get("stat_date")).toLocalDate(),
                ((Number) row.get("redirect_count")).longValue()));
      }
    }
    Map<String, Object> first = rows.getFirst();
    return Optional.of(
        new LinkAnalytics(
            (String) first.get("short_code"),
            toInstant(first.get("expires_at")),
            ((Number) first.get("total_redirects")).longValue(),
            daily));
  }

  /** Column-map values (B09 deferred): pgJDBC returns {@code Timestamp} for timestamptz. */
  private static @Nullable Instant toInstant(@Nullable Object value) {
    return switch (value) {
      case null -> null;
      case Timestamp timestamp -> timestamp.toInstant();
      case OffsetDateTime offsetDateTime -> offsetDateTime.toInstant();
      default -> throw new IllegalStateException("Unexpected timestamptz type");
    };
  }

  private static @Nullable OffsetDateTime utc(@Nullable Instant instant) {
    return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
  }

  private static @Nullable Instant instant(ResultSet rs, String column) throws SQLException {
    OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
    return value == null ? null : value.toInstant();
  }

  private static Link mapLink(ResultSet rs, int rowNum) throws SQLException {
    return new Link(
        rs.getLong("id"),
        rs.getString("short_code"),
        rs.getString("original_url"),
        rs.getObject("created_at", OffsetDateTime.class).toInstant(),
        instant(rs, "expires_at"));
  }
}
