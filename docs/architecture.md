# Architecture

**Status: APPROVED.** The human engineering owner approved this design on 2026-12-02 (AI-017), after the independent review (AI-016) and ChatGPT's refinement. Timeout values and the analytics statement form are approved **starting points**. They are validated in the implementation increments, and nothing here is a measured guarantee.
Requirements: `docs/requirements.md`. Review evidence: `docs/architecture-independent-review.md`.

## 1. Overview

```
 HTTP client
     │
     ▼
┌──────────────────────── Spring Boot app (single instance) ────────────────────────┐
│ api          controllers, request/response records, ProblemDetail advice         │
│   │                                                                               │
│ validation   UrlValidator (strict, no trim, ASCII/punycode host, ≤2,048)          │
│   │                                                                               │
│ service      LinkService (create, details, analytics), RedirectService           │
│   │                                                                               │
│ domain       Link, LinkStatus, ShortCodeGenerator, domain exceptions             │
│   │                                                                               │
│ persistence  LinkRepository (JdbcClient, explicit SQL)                           │
│ root         Application, Clock bean, configuration properties                   │
│ cross-cutting: Clock (UTC, µs), Micrometer counter, sanitized logging, health     │
└───────────────────────────────────────┬───────────────────────────────────────────┘
                                        ▼
                       PostgreSQL 18 (Flyway-managed schema)
```

## 2. Technology stack
| Item | Choice |
|---|---|
| Language | Java 25 LTS (approved deviation from v0.4's Java 21) |
| Framework | Spring Boot **4.1.3** (provisional; verified at the first build), Spring MVC |
| Persistence | **Spring JDBC `JdbcClient`**, no JPA (approved deviation from v0.4) |
| Database | PostgreSQL 18, pinned `postgres:18-alpine`. The same image is used in Compose and Testcontainers; the digest is recorded at MVP 1. |
| Migrations | Flyway (`spring-boot-starter-flyway` + `flyway-database-postgresql`) |
| Build | Maven Wrapper (Maven 3.9.16) |
| Tests | JUnit (Boot-managed), Testcontainers 2.x with `@ServiceConnection` |
| Operations | Actuator (health only), Micrometer |
| API docs | springdoc-openapi 3.1.1 (pinned; not managed by Boot) |
| Local runtime | Docker Compose. MVP 1 runs PostgreSQL only; the app container is added in MVP 3. |

## 3. API contract
| Method | Path | Success | Errors |
|---|---|---|---|
| POST | `/api/v1/urls` | `201`, `Location: /api/v1/urls/{code}` (relative; not derived from the request host) | 400, 415, 503, 500 |
| GET | `/r/{shortCode}` | `302`, `Location` = stored URL in ASCII-safe form, `Cache-Control: no-store`; counted | 404, 410 (brownfield), 503 |
| HEAD | `/r/{shortCode}` | Same status and headers as GET; **not counted** | as GET |
| GET | `/api/v1/urls/{shortCode}` | `200` details | 404, 503 |
| GET | `/api/v1/urls/{shortCode}/analytics` | `200` totals and daily counts | 404, 503 |
| GET | `/actuator/health` | `200` UP / `503` DOWN, details hidden | — |

**Request and response bodies:**
- Request: `{"originalUrl": "https://example.com/a"}`. Brownfield adds an optional `"expiresAt": "2026-12-31T00:00:00Z"`, which must carry an offset.
- Details response: `shortCode`, `shortUrl`, `originalUrl`, `createdAt`, `lastAccessedAt`, `totalRedirects`, `status` (`ACTIVE`, and `EXPIRED` from brownfield). *As built in Scenario B (AI-029): the create and details responses also carry a nullable `expiresAt` (UTC, µs); analytics carries only `status`. `expiresAt` is normalized to UTC and truncated to µs before comparison and storage; values PostgreSQL cannot store are rejected with 400.*
- Analytics response: `shortCode`, `status`, `totalRedirects`, `daily: [{date, count}]`. Dates are UTC and ascending; only days with recorded redirects appear; there is no range filter.
- JSON field names are camelCase.

**Errors:**
- All errors use `application/problem+json` (RFC 9457) with `type: about:blank`.
- The `detail` text is sanitized and never echoes the URL.
- 400, 405 and 415 come from the framework's built-in handling.
- The custom mappings are 404, 410, 503 and 500.

## 4. Database schema
**V1:**
```sql
CREATE TABLE short_link (
  id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  short_code       VARCHAR(7)    NOT NULL UNIQUE CHECK (short_code ~ '^[0-9A-Za-z]{7}$'),
  original_url     VARCHAR(2048) NOT NULL,
  created_at       TIMESTAMPTZ   NOT NULL,
  last_accessed_at TIMESTAMPTZ   NULL,
  total_redirects  BIGINT        NOT NULL DEFAULT 0 CHECK (total_redirects >= 0)
);
CREATE TABLE link_daily_stat (
  link_id        BIGINT NOT NULL REFERENCES short_link(id) ON DELETE RESTRICT,
  stat_date      DATE   NOT NULL,
  redirect_count BIGINT NOT NULL CHECK (redirect_count >= 0),
  PRIMARY KEY (link_id, stat_date)
);
```

**V2 (brownfield):** `ALTER TABLE short_link ADD COLUMN expires_at TIMESTAMPTZ NULL CHECK (expires_at IS NULL OR expires_at > created_at);`. *As built (`V2__add_link_expiry.sql`): the same column and rule, with the CHECK named `ck_short_link_expires_after_created`.* There is no backfill, and `status` is computed from the `Clock`, never stored. Applied migrations are immutable.

## 5. Execution flows
**Create**
1. Validate the input.
2. Generate a code with `SecureRandom` Base62, 7 characters.
3. Run `INSERT … ON CONFLICT (short_code) DO NOTHING RETURNING id` (autocommit).
4. If the code collided, retry. There are 3 attempts in total; after the third collision the request returns `503`.
5. Return `201`.

**Redirect** (as built in Scenario B, AI-028/AI-029: the timestamp is taken first, so one decision instant serves both the expiry check and analytics, B01)
1. Take one UTC decision instant from the `Clock`, truncated to microseconds.
2. If the code fails the regex, return `404` without any database lookup.
3. Look up the link (autocommit, no outer transaction). If it is missing, return `404`.
4. *(Brownfield)* If `LinkStatus.at(expiresAt, decisionInstant)` is `EXPIRED` (`decisionInstant >= expiresAt`), return `410` for GET and HEAD; nothing is counted.
5. If the method is GET, record analytics (below) and catch any failure. A failure increments the counter and logs a sanitized message.
6. Return `302`.

The analytics statement:
```sql
WITH u AS (
  UPDATE short_link
     SET total_redirects = total_redirects + 1,
         last_accessed_at = GREATEST(last_accessed_at, :ts)
   WHERE id = :id
  RETURNING id)
INSERT INTO link_daily_stat (link_id, stat_date, redirect_count)
SELECT id, :utcDate, 1 FROM u
ON CONFLICT (link_id, stat_date)
  DO UPDATE SET redirect_count = link_daily_stat.redirect_count + 1;
```
It is one statement and therefore atomic; the daily upsert is driven by the updated parent row. The approved fallback is two statements inside a `TransactionTemplate`.

**Analytics read:** one statement, `short_link LEFT JOIN link_daily_stat … ORDER BY stat_date`. A single statement sees one snapshot, so total = Σdaily.

**Execution bounds (starting values, tuned in MVP 1 and MVP 3):**
| Setting | Value |
|---|---|
| Hikari pool size | 10 |
| Hikari `connection-timeout` | 2 s |
| pgJDBC `connectTimeout` | 2 s |
| pgJDBC `socketTimeout` | 5 s |
| PostgreSQL `statement_timeout` | 2 s (server-side) |
| Separate lock timeout | none |

The local target for a DB-outage response is **5 s**, measured by script; the settings themselves guarantee no end-to-end deadline. These exceptions map to `503`: `CannotGetJdbcConnectionException`, `CannotCreateTransactionException`, `DataAccessResourceFailureException`, `QueryTimeoutException`, and code exhaustion.

## 6. Architecture decision records (concise)
| ADR | Decision | Why | Trade-off |
|---|---|---|---|
| **ADR-1 Modular monolith** | One layered Spring Boot app with 5 packages; no modules, messaging or cache | Simplest fit for all 14 NFRs (NFR-07, NFR-10) | The core app is stateless and **can scale horizontally** behind a load balancer. The limits are the **single database** (throughput and availability) and the **per-instance in-memory rate limiter** (Scenario C), whose limits apply per instance. |
| **ADR-2 Stack and JDBC** | Java 25, Boot 4.1.3, `JdbcClient`, Flyway, PG 18. `ddl-auto=validate` is replaced by Flyway validate-on-migrate, immutable migrations, real-PostgreSQL integration tests over every repository SQL statement, and a V1→V2 regression test. | Critical writes are native SQL. Avoids JPA lost updates, poisoned transactions, open-in-view and bind-parameter logging. | Hand-written row mappers; no ORM schema check |
| **ADR-3 Code allocation** | `SecureRandom` Base62(7), case-sensitive; unique constraint; `ON CONFLICT DO NOTHING RETURNING id`; 3 attempts, then 503; injectable generator | No exceptions or aborted transactions on collision; deterministic tests | Codes are not authentication |
| **ADR-4 Analytics consistency and failure isolation** | Single atomic CTE; no outer transaction; `statement_timeout`; catch, count and still redirect; single-statement read; HEAD not counted | Total and daily stay consistent; the redirect survives an analytics failure (H-04) | Synchronous write on the redirect path; a failure loses a count (visible via the metric); the hot row serializes writes |
| **ADR-5 Schema evolution** | V1 has two tables; V2 adds nullable `expires_at` with a CHECK; no backfill; status computed | A genuine brownfield migration that preserves data (NFR-12) | — |
| **ADR-6 Incremental security** | Day-one controls (strict validation, configured base URL, no forwarded headers, ASCII-safe `Location`, sanitized logs and errors, health-only Actuator, repo hygiene). Abuse controls come in Scenario C after approval. | Public repo; retrofitting costs more | No auth; open redirect and phishing are accepted limitations |

## 7. NFR-to-architecture traceability
| NFR | Mechanism (ADR) | Fitness check | Increment |
|---|---|---|---|
| 01 Reliability | Unique constraint, ON CONFLICT, 3 attempts (ADR-3) | Forced collision and exhaustion → 503, 0 rows | MVP 2 |
| 02 Durability | Named volume, autocommit | Restart smoke script with output | MVP 3 |
| 03 Security | Validator, configured base, no forwarded headers, ASCII `Location` (ADR-6) | Parameterized negative tests; spoofed `Host` / `X-Forwarded-Host` | MVP 1–2 |
| 04 Privacy | Sanitized logs and errors; no visitor columns; no SQL logging (ADR-6) | Sentinel log test across success and failure paths | MVP 2–3 |
| 05 Performance | Indexed lookup, one-statement analytics (ADR-4) | k6 workload, reported as measured | Final |
| 06 Concurrency | Atomic CTE, single-statement read (ADR-3/4) | 100× create; 100× redirect with a concurrent reader; forced-timeout test | MVP 3 |
| 07 Maintainability | 5 packages, no needless abstractions (ADR-1) | Review checklist | ongoing |
| 08 Testability | `Clock`, generator seam, Testcontainers | Critical AC tests; JaCoCo ≥ 80% (final) | MVP 1→Final |
| 09 Observability | Health, failure counter | Health UP/DOWN; counter test | MVP 1/3 |
| 10 Scalability | Stateless app (ADR-1) | Documented bottleneck | Final |
| 11 Portability | Compose, `mvnw`, `.env.example` | Clean-checkout run | Final |
| 12 Safe change | Flyway, immutable migrations (ADR-2/5) | V1 data → V2 regression test | MVP 1 / Brownfield |
| 13 Quality | CI, gitleaks, SpotBugs, Spotless, JaCoCo, Trivy | CI logs; H-12 exception record | Phase 2/MVP 1 → Final |
| 14 Abuse | Bounded in-memory limiter and host rules (ADR-6) | Approved Scenario C tests | Scenario C |

No NFR needs significant architectural change (AI-016). Compliance is still to be shown by the tests.

## 7a. Configuration and local environment
- `app.base-url` property.
- `server.forward-headers-strategy=none`.
- Actuator `exposure.include=health`, with `show-details=never`.
- SQL logging disabled.
- Compose binds PostgreSQL to `127.0.0.1`, reads `${POSTGRES_PASSWORD}` from `.env` (git-ignored) and commits only `.env.example`.

## 8. Known limitations and risks
- **Accepted limitations:**
  - no authentication;
  - open redirect by design;
  - no phishing detection;
  - counts include bots;
  - single DB and single instance;
  - synchronous analytics;
  - the limiter is per instance;
  - local performance numbers only.
- **Risks:**
  - the Spring Boot 4 and Testcontainers 2 API changes (see the review);
  - Spotless on JDK 25;
  - hot-row contention and timeout tuning on Windows/WSL 2;
  - **schedule**: greenfield is estimated at 95–125 min against a 70-min target. This risk is accepted, and the cut list is in §9.

## 9. Increment plan
| Increment | Target | Gate |
|---|---:|---|
| **MVP 1** skeleton: pom, wrapper, Compose (PG only), `.env.example`, Flyway V1, `application.yml` (health only, no forwarded headers, timeouts, SQL logging off), Testcontainers context/health/schema test | 20 min | `./mvnw verify` green; app is healthy against Compose; `statement_timeout` shown to be active |
| **MVP 2** core: validator, generator, insert, create, redirect GET/HEAD (not counted), ProblemDetail and 503/500 mapping, tests for AC-01/02/03/05/09/10 | 25 min | P0 AC tests green; curl smoke (disposable data) |
| **MVP 3** analytics and quality: CTE recorder and counter, details and analytics endpoints, concurrency, forced-timeout, UTC-boundary and sentinel tests, scripted DB-outage timing, springdoc, Dockerfile, restart smoke, README, AC→test matrix | 25 min | `v0.1-greenfield` evidence list (review §7); human review |

**Cut first if over time** (each item is deferred, not dropped):
1. ADR prose polish;
2. structured-logging polish;
3. Swagger examples;
4. moving the app container to Phase 4, which needs human approval.

**Never cut:** the concurrency tests, the HEAD test, the 503 mapping, the sentinel test, and secret scanning before the first push.

## 10. Scenario C — abuse controls (as built; AI-032)
**Rate limiting.** Admission control applies to `POST /api/v1/urls` only (requirements §15).

**Request path:**
1. `WebConfig` registers `api.CreationRateLimitInterceptor` on the MVC path pattern `/api/v1/urls`, and it acts on POST.
2. The interceptor runs after handler mapping and before the request body is read. So:
   - every attempt that reaches the create handler is counted, including invalid ones;
   - a refused attempt never reaches validation or the database;
   - 405 and 415 responses, rejected by MVC before a handler is chosen, never reach creation and are not counted.

**Client key.** It is taken only from `getRemoteAddr()`, because `forward-headers-strategy=none` (D-24).
- Parsed with `InetAddress.ofLiteral`, so there is no DNS lookup.
- IPv4 and IPv4-mapped addresses → dotted IPv4; IPv6 → /64 prefix.
- Parse failures fail closed (500, no creation).

**Limiter** (`service.CreationRateLimiter`): an in-memory fixed window per key.
- The window starts at the key's first admitted attempt.
- One lock guards a `HashMap`, which makes the 10,000-key bound strict under concurrency.
- At capacity, expired windows are removed. The scan is skipped until the earliest window can have expired.
- If the map is still full, the new key is refused (429, `Retry-After` = time until the earliest window ends, at least 1 s). Tracked keys keep their own windows.
- Time comes from the injected `Clock`.
- The `shortener.ratelimit.rejections{reason=quota|capacity}` counter is internal only; Actuator still exposes only health.
- No per-request log line, so an attack cannot flood the logs. Keys are never logged or persisted.

**Configuration:** `AbuseProperties` binds `app.abuse.create-limit` (10), `create-window` (60 s, whole seconds) and `max-tracked-keys` (10,000), validated at startup.

**Destination rules** (`validation.UrlValidator`, creation only). These are rejected:
- hosts in brackets (IPv6);
- hosts whose last label is numeric (`[0-9]+` or `0x[0-9a-f]*`). This is the WHATWG rule that makes browsers treat the host as IPv4, and it covers dotted, shortened, integer, hexadecimal and octal forms without parsing them;
- `localhost` and `*.localhost`;
- the exact `app.base-url` host (case-insensitive, any port).

There is no DNS lookup, and stored links are never revalidated.

**Production evolution (not implemented):**
- a shared limiter store (for example Redis) or an API gateway for multi-instance deployments;
- trusted-proxy configuration with a vetted forwarded-header policy;
- a sliding window or token bucket;
- request-body size limits at the proxy and the server;
- URL reputation (for example Safe Browsing) and DNS-based private-address checks done asynchronously;
- authenticated creation, and owner-only analytics;
- abuse reporting and link takedown.
