# Requirements and design decisions (source of truth)

| Section | Status |
|---|---|
| §1–§9: scope, functional and non-functional requirements and priorities, acceptance criteria, EPRs, H-01 to H-15, safeguards, delivery strategy, budget, traceability | **APPROVED.** Phase 1.1 and Phase 1.2 were closed by the human engineering owner on 2026-12-02 (exact time not recorded). |
| §10–§14: design decisions, architecture, versions, API, schema, questions and contradictions | **APPROVED.** The human approved the 12 final architecture items on 2026-12-02 (AI-017). Items marked **Validate in increment** are approved but depend on implementation evidence. Scenario C details remain **Deferred**. |
| **Phase 1** | **CLOSED** (2026-12-02). Architecture: `docs/architecture.md`. |

**Baseline:** Execution plan v0.4 is the original baseline and is unchanged. This document records the approved refinements and deviations to it.
**Evidence:** `docs/requirements-independent-review.md` keeps the pre-approval agent findings. `docs/ai-development-log.md` records the decision history.
**History:** Draft v0.1 was written by Claude Code on 2026-12-02 at 04:45 (AI-010). It was consolidated into this version after the Phase 1.2 approval (AI-013 / AI-014). §10–14 and the related wording corrections (X-06, X-07, AC-05, AC-10.4, NFR-12, §7.1, §9a) were updated after the architecture approval (AI-017 / AI-018).

---

## 1. Purpose and approved strategy
A runnable URL shortener prototype: create short links, redirect reliably, count redirects in total and per UTC day, and expire links. It is built to show engineer-led, AI-assisted development across greenfield, brownfield and ambiguous scenarios. It is a local prototype, not hardened for production.

**Approved approach:** speed to value → incremental enhancement → risk mitigation → validated quality.

**Fixed for the assignment:**
- All 12 mandatory FRs and all 14 NFRs.
- EPR-01 and EPR-02.
- Java 25 LTS, an approved deviation from v0.4 (which specified Java 21).
- ChatGPT and Claude Code as the only two AI tools. Claude Code is the only implementation agent.
- The human owns engineering decisions, acceptance and submission.
- No optional features are planned.

**Reference products (benchmark, for direction only).** Bitly, TinyURL, Rebrandly and Short.io share a common core: shortening, redirects, click analytics, and optionally custom aliases, expiry, link management, branded domains and QR codes. This prototype covers the core: shortening, redirects, total and daily counts, and expiry. Feature parity is not a goal.

## 2. Scope
- **Mandatory:** FR-01 to FR-11 and FR-14.
- **Not planned (H-11):** FR-12 custom alias, FR-13 QR, FR-15 edit destination, FR-16 deactivate, FR-17 web UI, FR-18 bulk. The independent review rated FR-15, FR-16 and FR-18 unsafe without authentication.
- **Out of scope:** everything listed in plan v0.4 §3 (branded domains, multi-tenancy, targeting, passwords, enterprise authentication, visitor tracking, campaigns, microservices, distributed caching, Kubernetes, cloud hosting).
- **Priority rule:** a priority sets delivery order and relative value. It never permits dropping a requirement silently.

## 3. Functional requirements — APPROVED
Value, effort and risk are the qualitative H/M/L assessments from the independent review (§3 of that document), not measurements. Priority and delivery are human-approved (Phase 1.2). Acceptance criteria combine the review's criteria with the approved refinements (H-01 to H-15 and the §8 safeguards).

| ID | Requirement | Value | Effort | Risk | Priority | Delivery |
|---|---|---|---|---|---|---|
| FR-01 | Create short URL | H | L | L–M | P0 | MVP 2 |
| FR-02 | Redirect | H | L | L–H¹ | P0 | MVP 2 |
| FR-03 | Unique short codes | H | M | M–H | P0 | MVP 2 |
| FR-04 | Persistence | H | L | L–M | P0 | MVP 1–2 |
| FR-05 | URL validation | H | L–M | M–H | P0 | MVP 2 (abuse-controls scenario adds host rules) |
| FR-06 | Total analytics | H | L–M | M | P1 | MVP 3 |
| FR-07 | Timestamps | M | L | L | P1 | MVP 2–3 |
| FR-08 | Expiration | M–H | M | M | P1 | Brownfield (Flyway V2) |
| FR-09 | Independent repeated destinations | M | L | L | P0 | MVP 2 |
| FR-10 | Error handling | M–H | L | L | P0 | MVP 2; `410` added in brownfield |
| FR-11 | API documentation | M–H | L | L | P1 | MVP 3; extended in brownfield |
| FR-14 | Daily analytics | M–H | L (if designed in) | L–M | P1 | MVP 3 (H-01) |

¹ The quality reviewer rated the redirect high risk (open redirect, header injection); the other two reviewers rated it low.

### 3.1 Acceptance criteria
| ID | Acceptance criteria |
|---|---|
| FR-01 | **AC-01.1** A valid `POST /api/v1/urls` returns `201` with a `Location` header. The body contains a 7-character Base62 `shortCode`, `shortUrl` = configured base URL + `/r/` + code, `originalUrl`, and `createdAt` (UTC, ISO-8601). **AC-01.2** A spoofed `Host` or `X-Forwarded-Host` header never changes `shortUrl`. |
| FR-02 | **AC-02.1** An active code returns `302` with `Location` equal to the **ASCII-safe representation of the stored destination URL** (identical to the stored URL when that URL is already ASCII) and `Cache-Control: no-store`. **AC-02.2** An unknown code returns `404` Problem Details. A malformed code (not 7 Base62 characters) returns `404` without a database lookup. |
| FR-03 | **AC-03.1** The database enforces a unique constraint on the short code. **AC-03.2** A forced collision (through a generator seam) triggers a retry with a new code, and the existing row is unchanged. **AC-03.3** If all **3 attempts** collide, the response is `503` Problem Details and nothing is persisted (H-05). **AC-03.4** 100 concurrent creations produce 100 distinct codes and 100 rows, each resolving to its own destination. |
| FR-04 | **AC-04.1** Links and analytics survive an app container restart and a database container restart while the named volume is kept. Evidence: the smoke script plus recorded output (manual, not an automated test). |
| FR-05 | **AC-05.1** The following return `400`, each covered by a parameterized test: missing or blank URL; not an absolute URI; any scheme other than `http`/`https` (including `javascript:`, `data:`, `file:`, `ftp:`, `mailto:`); missing host; user info present (checked on the raw authority); CR/LF, whitespace (leading, trailing or internal; **never trimmed**) or control characters; a host that is not valid ASCII or punycode; more than 2,048 characters. **AC-05.2** Accepted: scheme in any letter case, explicit port, path, query, fragment. A valid URL is **stored exactly as submitted**, and the redirect `Location` is emitted in ASCII-safe form. **AC-05.3** Boundary: 2,048 characters accepted, 2,049 rejected. Length is measured as Java `String.length()` (UTF-16 code units) of the submitted value, which is never more lenient than PostgreSQL `VARCHAR(2048)`. Tests document this, including a non-ASCII case. **AC-05.4** The destination is never fetched and no DNS lookup is made. |
| FR-06 | **AC-06.1** A new link has `totalRedirects = 0`. **AC-06.2** N counted redirects give a total of N. Counts are *recorded successful redirect decisions*, not unique visitors or confirmed visits. **AC-06.3** `404`, `410` and `HEAD` responses are not counted. **AC-06.4** 100 concurrent redirects on one link all return `302`, the total is 100, and the **analytics-failure counter is 0**. |
| FR-07 | **AC-07.1** `createdAt` comes from the injected `Clock`, in UTC. **AC-07.2** `lastAccessedAt` is `null` until the first counted redirect. **AC-07.3** `lastAccessedAt` never moves backwards under concurrent redirects (H-04). |
| FR-08 | **AC-08.1** `expiresAt` is optional and must be an absolute ISO-8601 timestamp **with an offset**. TTL input is not supported and there is no maximum horizon (H-06). **AC-08.2** An expiry at or before creation time returns `400`. **AC-08.3** With a fixed `Clock`, `expiresAt − 1 ms` returns `302` and `now = expiresAt` returns `410`. **AC-08.4** Expired redirects are not counted. **AC-08.5** Expired links and their analytics are kept. The details and analytics endpoints return `200` with a status field. **AC-08.6** Links that existed before V2 never expire and still redirect with their totals and daily counts unchanged (NFR-12). |
| FR-09 | **AC-09.1** Creating the same URL twice gives two codes with independent counts (and independent expiry once FR-08 exists). |
| FR-10 | **AC-10.1** Every error is `application/problem+json` with `type`, `title` and `status`, plus `detail` where safe. **AC-10.2** Covered statuses: `400`, `404` and `503` (MVP 2), `410` (brownfield). Unexpected errors return `500`. **AC-10.3** Responses contain no stack traces or internal class names. **AC-10.4** `503` is returned on collision exhaustion and when the database is unavailable. The mapping is proven by automated tests. The local outage target is **5 s**: a scripted real database outage measures and records the actual response time and the health status. The timeout settings are not claimed to guarantee an end-to-end deadline. No `Retry-After` header is required (H-05). |
| FR-11 | **AC-11.1** `/v3/api-docs` and Swagger UI list every endpoint. **AC-11.2** The README has a `curl` example for each endpoint, and the smoke script runs them. **AC-11.3** In brownfield, the docs are extended to cover `expiresAt` and `410`. |
| FR-14 | **AC-14.1** Daily counts are grouped by UTC date. **AC-14.2** With a fixed `Clock`, redirects at `23:59:59.999Z` and `00:00:00.000Z` fall on different days. **AC-14.3** The sum of daily counts always equals the total (atomic with FR-06, H-04). **AC-14.4** After 100 concurrent redirects, today's count is 100. |

## 4. Non-functional requirements — APPROVED
Value, effort and risk come from the independent review. MVP and final priorities are the human-approved matrix (H-08, modified).

| ID | Attribute | Value | Effort | Risk | MVP priority | Final priority | MVP minimum | Final acceptance |
|---|---|---|---|---|---|---|---|---|
| NFR-01 | Reliability | H | L | M–H | P0 | P0 | Unique index; 3 attempts; generator seam | Collision and exhaustion tests return `503` |
| NFR-02 | Durability | H | L | L–M | P0 | P0 | Named volume | Restart smoke evidence (links and analytics) |
| NFR-03 | Security | H | L–M | M–H | P0 | P0 | FR-05 rules; base URL from configuration; forwarded headers ignored; only health exposed on Actuator | Plus host rules from the abuse-controls scenario; secret scan clean |
| NFR-04 | Privacy | H | L | L–M | P0 | P0 | No IP or user-agent columns; logs contain only the short code, event type and a sanitized error category; **no destination URLs or hostnames by default**; SQL parameter logging off | A log-capture test shows a sentinel destination host and path never appear in the logs |
| NFR-05 | Performance | M | M | L–M | P1 | P1 | — | The k6 workload (§7) is run and its p95 and `302` rate reported as measured. These are targets, not SLAs or release gates (H-10). |
| NFR-06 | Concurrency | H | M | M–H | P0 | P0 | 100-thread create test and 100-thread redirect test, run against PostgreSQL | Counts exact; failure counter 0 |
| NFR-07 | Maintainability | M–H | L | L | P0 (foundation) | P1 (review) | Layering: API → service → persistence, with no business logic in controllers | Review checklist |
| NFR-08 | Testability | H | M | L–M | P0 (critical tests) | P1 (coverage) | Tests for every P0 acceptance criterion; JaCoCo report | ≥ 80% line coverage on the service, domain and validation packages, enforced in Phase 6 (H-09) |
| NFR-09 | Observability | M | L | L–M | P0 (health and failure metric) | P1 (advanced logging) | `/actuator/health` including the database; analytics-failure counter | Structured, sanitized logs |
| NFR-10 | Scalability | L | L | L | P2 | P2 | Stateless app | Bottleneck explained: single database; row lock serializes writes on a hot link |
| NFR-11 | Portability | H | L | M | P0 | P0 | Compose + `mvnw` | A clean-checkout run, recorded |
| NFR-12 | Safe change | H | L–M | L–M | P0 | P0 | Flyway V1 with validate-on-migrate; applied migrations immutable; real-PostgreSQL tests exercise every repository SQL statement. *(This replaces `ddl-auto=validate`, which does not apply under JDBC; approved deviation, AI-017.)* | V1 data survives V2, proven by a regression test |
| NFR-13 | Engineering quality | H | M | H (JDK 25 tooling) | P0 (build, tests, secrets) | P0 (final quality assessment) | Clean build; critical tests; secret scan before the first push; Spotless and SpotBugs attempted early | All gates run. Any unresolved exception is documented and accepted by the human (H-12). |
| NFR-14 | Abuse prevention | M–H | M | M | P1 | P0 | — | Abuse-controls scenario (v0.3): its approved criteria and tests |

**Priority definitions:** P0 = a critical foundational control or a mandatory release requirement. P1 = a high-value capability or validation target. P2 = architectural readiness and future scalability.

## 5. Engineering process requirements — APPROVED
- **EPR-01: AI traceability and human oversight (P0).** Every significant AI-assisted activity records its task intent, the prompt (or a sanitized summary), the recommendation, the human disposition and rationale, the artifacts, the validation evidence, and Git references once they exist.
- **EPR-02: AI-assisted engineering efficiency (P0 for capturing evidence, P1 for analysis).** Capture actual phase timings, focused effort where known, AI contributions, rework, validation outcomes and human intervention. Keep elapsed time separate from focused effort. Do not claim productivity percentages without a credible baseline. *Current state: only machine-clock elapsed times for Claude Code activities have been recorded. Focused effort and the human/ChatGPT time have not been captured.*

## 6. Approved independent-review decisions (H-01 to H-15)
| ID | Disposition | Decision |
|---|---|---|
| H-01 | Accepted | Daily analytics stays in greenfield (MVP 3). |
| H-02 | Rejected | Daily analytics will not automatically fall back to brownfield. |
| H-03 | Accepted | Expiration is introduced through a genuine Flyway V2 migration. |
| H-04 | Accepted with safeguards | Analytics runs in a separate transaction. Total and daily counts update atomically. Last-access time never moves backwards. A failure metric is recorded. |
| H-05 | Accepted | 3 code-generation attempts in total. `503` on collision exhaustion or database unavailability. Bounded connection timeout. Other unexpected errors return `500`. No `Retry-After`. |
| H-06 | Accepted | Expired redirects return `410`. Details and analytics stay accessible with a status. Expiry is an absolute ISO-8601 timestamp with a required offset. No TTL input and no maximum horizon. |
| H-07 | Accepted | The day-one engineering controls listed by the independent agents (§8.5). |
| H-08 | Modified | The revised NFR priority matrix in §4 is used. |
| H-09 | Accepted | At least 80% line coverage on the service, domain and validation packages, enforced in final quality validation. |
| H-10 | Accepted | The k6 workload is defined. Performance thresholds are measured targets, not production SLAs or hard release gates. |
| H-11 | Accepted | No optional features are planned. |
| H-12 | Accepted with safeguards | Spotless investigation on JDK 25 is limited to 15 minutes. Any unresolved tooling gap is documented and needs human acceptance. |
| H-13 | Accepted with safeguards | In-memory fixed-window rate limiting keyed on the remote address. Literal-IP restrictions, self-reference protection, no DNS resolution, bounded storage with cleanup. |
| H-14 | Accepted | The brownfield improvement must address a genuine finding. Defects are never planted. |
| H-15 | Accepted | This document is the requirements source of truth. |

## 7. Additional approved safeguards
**Analytics failure isolation**
- Analytics writes run in a separate transaction, with no unnecessary outer transaction.
- Execution time is bounded per transaction or per statement. The Hikari connection timeout alone is not relied on.
- An analytics failure never blocks an otherwise valid redirect.
- Total and daily counts commit or roll back together.
- Failures are observable through a metric.
- Concurrency tests assert zero failures while the database is healthy.
- `lastAccessedAt` never moves backwards.

**Rate limiter resource protection (abuse-controls scenario)**
- Storage is bounded and expired entries are cleaned up.
- The limiter itself must not become a way to exhaust resources.
- IP addresses are never persisted.
- Spoofable forwarded headers are not trusted.
- The single-instance limitation is documented.

**Quality-gate exceptions**
- Build correctness, critical tests and secret protection are mandatory.
- Spotless and SpotBugs are attempted early.
- Formatter compatibility on JDK 25 gets a 15-minute timebox. If needed, a compatible alternative is evaluated.
- Actual failures, skipped checks and residual risks are recorded.
- Any unresolved exception needs explicit human acceptance.
- A failed or skipped check is never reported as passed.

**Privacy-safe logging**
- Logs prefer the short code, event type and a sanitized error category.
- Destination URLs and **hostnames** are not logged by default.
- SQL parameter logging is off.
- Database error text and JSON-parser messages are sanitized before logging or returning them, because they can contain the submitted URL.
- Secrets, credentials and visitor identifiers are never logged.

**k6 workload (H-10, from the brief and the review).** 50 virtual users, 100 links created in advance, a 15-second warm-up, a 60-second measurement window, and redirects not followed. Closed model with no think time; warm-up and measurement are separate scenarios. Targets: p95 ≤ 100 ms and ≥ 99.9% `302`. Results are reported as provisional local measurements (Windows, Docker on WSL 2), and the network path and connection-pool size are recorded.

### 7.1 Day-one engineering controls (H-07)
These must be in place in greenfield:
- FR-05 validator, including CR/LF and control characters.
- Base URL from configuration, with forwarded headers ignored.
- Privacy-safe logging; SQL logging off.
- Only health exposed on Actuator.
- Secret scanning and `.gitignore` before the first public push.
- Database unique constraint and a generator seam.
- Separate analytics transaction with a failure counter.
- Injectable `Clock`; UTC timestamps (`timestamptz`).
- Flyway from V1 with validate-on-migrate and immutable applied migrations. *This replaces `ddl-auto=validate`; see NFR-12.*
- Testcontainers PostgreSQL rather than an in-memory database.
- Bounded connection timeout and bounded analytics execution time.

## 8. Delivery strategy and budget — APPROVED
**Greenfield (Phase 3) is delivered in increments.** The timeboxes are management targets, not measured or guaranteed times.

| Increment | Target | Delivers | Exit criterion |
|---|---:|---|---|
| MVP 1: walking skeleton | 20 min | Running Spring Boot app; PostgreSQL and Compose; Flyway V1; health; successful build; first database integration test | App starts and connects to PostgreSQL |
| MVP 2: core value | 25 min | FR-01, 02, 03, 04, 05, 09, 10 (`400`/`404`/`503`/`500`); essential tests | End-to-end shortening and redirect work. *This is an internal checkpoint, not the greenfield release. Redirects made before MVP 3 are not presented as analytics history, and smoke data is disposable.* |
| MVP 3: analytics and quality | 25 min | FR-06, 07, 14, 11; atomic analytics; concurrency and persistence validation; human review | `v0.1-greenfield` meets its approved acceptance criteria |

The goal is the first usable software within about 45 minutes of starting greenfield, and the full baseline within about 70 minutes. **Schedule risk:** the independent agents estimated greenfield at 85–100 minutes. That estimate is kept as a risk, not replaced.

**Later scenarios:**
- **v0.2-brownfield (55 min):**
  1. Inspect the actual v0.1 implementation and prioritize a genuine improvement (H-14).
  2. Do an impact analysis.
  3. Write a regression test, then implement the fix.
  4. Add FR-08 through Flyway V2, keeping existing mappings and analytics.
  5. Validate the migration, expiry boundaries and regression behaviour.
  6. Extend the API docs.
- **v0.3-abuse-controls (35 min):**
  1. Clarify what "safe from abuse" should mean, with assumptions and alternatives.
  2. **Get human approval of the detailed acceptance criteria.**
  3. Implement the controls (H-13 and the §7 safeguards).
  4. Run negative and boundary tests.
  5. Document the residual risks.
- **v1.0-submission:**
  1. Run the quality gates.
  2. Record performance and concurrency results.
  3. Assess coverage and security.
  4. Run from a clean checkout.
  5. Complete the documentation.
  6. Get human release acceptance.

| Phase | Target (min) |
|---|---:|
| 0 Environment | 25 |
| 1 Requirements and design | 40 |
| 2 Repository and AI setup | 20 |
| 3 Greenfield MVP | 70 |
| 4 Brownfield | 55 |
| 5 Ambiguous requirement | 35 |
| 6 Quality validation | 45 |
| 7 Documentation and submission | 40 |
| Contingency | 30 |
| **Total** | **360** |

These are planning allocations. Actual elapsed time and focused effort are recorded separately in the AI log (EPR-02).

## 9. Requirement-to-scenario traceability
| Requirement | MVP 1 | MVP 2 | MVP 3 | Brownfield | Abuse controls | Final |
|---|---|---|---|---|---|---|
| FR-01, 02, 03, 05, 09 | | ● | | | FR-05 host rules | regression |
| FR-04 | ● (schema, volume) | ● | ● restart evidence | | | clean-checkout run |
| FR-06, FR-14 | | | ● | preserved after migration | | concurrency, k6 |
| FR-07 | | ● (`createdAt`) | ● (`lastAccessedAt`) | | | |
| FR-08 | | | | ● (V2) | | |
| FR-10 | | ● | | ● `410` | `429` (if approved) | |
| FR-11 | | | ● | ● extended | ● extended | |
| NFR-01, 03, 04, 06, 07, 09, 11, 12 | foundation | ● | ● | ● (12) | ● (03, 04) | ● |
| NFR-05, 08 (coverage), 10, 13 (final) | | | | | | ● |
| NFR-14 | | | | | ● | ● |
| EPR-01, EPR-02 | ● | ● | ● | ● | ● | ● |

The test-level traceability matrix (acceptance criterion → test) is added from MVP 2 onward, in `docs/validation-and-summary.md`.

## 9a. Known limitations (accepted for the prototype)
- No authentication. Anyone who can reach the service can create links and read any link's analytics. Random 7-character codes make casual guessing unlikely but are not a security control.
- The service is an open redirector by design. HTTP/HTTPS validation does not prevent phishing. Destinations are never fetched, so DNS-based checks are not possible.
- Counts include bots and link-preview requests (only `HEAD` requests are excluded). They are not unique visitors.
- Analytics are written synchronously on the redirect path. A failed write loses that count, which is visible through a metric.
- Single database and single app instance. The rate limiter works per instance and in memory.
- Performance figures are local measurements on Windows with Docker on WSL 2.
- FR-04 restart persistence is shown by a smoke script, not an automated test.

---

## 10. Design decisions D-01 to D-32 (status after Phase 1 closure)

**Legend:**
- **Approved**: human-approved (AI-013 for requirement-level items, AI-017 for architecture).
- **Validate in increment**: approved, but compliance depends on implementation evidence in the named increment.
- **Deferred**: decided in a later phase.

Mechanisms are described in `docs/architecture.md`.

| ID | Decision | Status |
|---|---|---|
| D-01 | `SecureRandom` Base62, 7 case-sensitive characters, unique constraint, bounded attempts | **Approved** (ADR-3) |
| D-02 | `302` and `Cache-Control: no-store` | **Approved** |
| D-03 | `404` unknown, `410` expired | **Approved** |
| D-04 | RFC 7807/9457 errors through framework-native Spring `ProblemDetail` | **Approved** |
| D-05 | Total and daily updated atomically by a **single CTE statement**, with the daily upsert driven by the updated parent row. Fallback: two statements in one transaction. | **Approved** (ADR-4). Validate in MVP 3. |
| D-06 | An analytics failure still redirects; failures are logged (sanitized) and counted by a metric | **Approved** |
| D-07 | UTC; injectable `Clock`; **truncated to microseconds** | **Approved** |
| D-08 | `shortUrl` and `Location` built from configuration, never from `Host` or forwarded headers | **Approved** |
| D-09 | Independent link per create | **Approved** |
| D-10 | Retry without a failed transaction: `INSERT … ON CONFLICT DO NOTHING RETURNING id` | **Approved** (ADR-3) |
| D-11 | Java 25 LTS | **Approved** |
| D-12 | Spring Boot **4.1.3** (provisional, verified at the first build) and its managed versions; springdoc 3.1.1; Maven 3.9.16 wrapper; JaCoCo 0.8.16 | **Approved.** Validate in MVP 1. |
| D-13 | PostgreSQL 18, pinned image `postgres:18-alpine`, the same in Compose and Testcontainers | **Approved.** Digest recorded in MVP 1. |
| D-14 | SpotBugs (not Error Prone); Spotless with google-java-format pinned; 15-minute JDK 25 timebox; exceptions need human acceptance | **Approved.** Versions are validated when the build exists. |
| D-15 | Separate analytics unit of work with **no outer transaction**. The single CTE statement satisfies this. | **Approved** |
| D-16 | 3 attempts in total, then `503` | **Approved** |
| D-17 | `410` on redirect only; details and analytics return `200` with a status | **Approved** |
| D-18 | Expired when `now ≥ expiresAt`; expiry must be in the future | **Approved** (brownfield) |
| D-19 | 2,048-character limit (Java `String.length()`); no fetching or DNS; **reject whitespace, never trim**; store valid URLs as submitted; ASCII-safe `Location`; ASCII or punycode hosts | **Approved** (supersedes the earlier "trimmed" wording, X-07) |
| D-20 | `HEAD` is not counted (Spring routes HEAD to GET handlers, so the exclusion is explicit and tested) | **Approved.** Validate in MVP 3. |
| D-21 | Malformed code → `404` without a database lookup | **Approved** |
| D-22 | Flyway owns the schema. **`ddl-auto=validate` is replaced** by Flyway validate-on-migrate, immutable applied migrations, real-PostgreSQL tests over repository SQL, and a V1→V2 regression test. `BIGINT` identity keys. | **Approved deviation** from v0.4 (X-06) |
| D-23 | Daily analytics: UTC dates, ascending, recorded days only, no range filter | **Approved** |
| D-24 | Rate-limit key is the remote address, held in memory, with forwarded headers not trusted | **Approved** principle. Detailed policy **Deferred** to Scenario C. |
| D-25 | `ON CONFLICT DO NOTHING RETURNING id`; injectable generator seam | **Approved** |
| D-26 | Hikari pool 10; connection timeout 2 s; pgJDBC `connectTimeout` 2 s and `socketTimeout` 5 s | **Approved starting values.** Validate and tune in MVP 1 and MVP 3. |
| D-27 | Analytics via the single CTE through `JdbcClient`; `GREATEST(last_accessed_at, :ts)`; UTC date computed in Java (no JPA `@Modifying` or `REQUIRES_NEW`, X-09) | **Approved.** Validate in MVP 3. |
| D-28 | Server-side PostgreSQL `statement_timeout` of 2 s; no separate lock timeout | **Approved starting value.** Verify it is active in MVP 1. Test both sides of X-02 in MVP 3. |
| D-29 | `503` for `CannotGetJdbcConnectionException`, `CannotCreateTransactionException`, `DataAccessResourceFailureException`, `QueryTimeoutException`, and code exhaustion; everything else `500` | **Approved** |
| D-30 | `server.forward-headers-strategy=none`; Actuator exposes `health` only with details hidden | **Approved** |
| D-31 | Packages `api`, `service`, `domain`, `persistence`, `validation`; configuration in the root package; more only when justified | **Approved** |
| D-32 | Rate-limiter design: limits, storage bound, behaviour when full, cleanup | **Deferred** to Scenario C (needs human approval) |

## 11. Architecture — APPROVED
See `docs/architecture.md`: overview, stack, ADR-1 to ADR-6, flows, NFR traceability and the increment plan.

## 12. API contract — APPROVED
See `docs/architecture.md` §3.
- The create request field is `originalUrl`.
- `status` (`ACTIVE`) is returned from greenfield onward, so the brownfield change is additive.
- Errors use `about:blank` ProblemDetail. Built-in handling covers 400, 405 and 415; the custom mappings are 404, 410, 503 and 500.

## 13. Database schema — APPROVED
See `docs/architecture.md` §4.
- **V1:** `short_link` and `link_daily_stat`, with CHECK constraints and FK `ON DELETE RESTRICT`. No indexes beyond the unique key and primary keys.
- **V2:** nullable `expires_at` with a CHECK; no backfill.

## 14. Questions and contradictions — resolution

### 14.1 Questions
| ID | Resolution |
|---|---|
| Q-01 | Spring Boot 4.1.3, provisional (D-12) |
| Q-02 | `503` (H-05) |
| Q-03 | `200` with a status (H-06) |
| Q-04 | Not counted (AC-06.3, D-20) |
| Q-05 | 2,048 characters, measured as `String.length()` (AC-05.3) |
| Q-06 | No optional features (H-11) |
| Q-07 | `service`, `domain`, `validation` (H-09) |
| Q-08 | D-01 to D-10 approved, with mechanisms per §10 |
| Q-09 | D-26 and D-28 starting values, tuned with evidence in MVP 1 and MVP 3 |
| Q-10 | Five packages (D-31) |
| Q-11 | Reject whitespace, no trimming; store as submitted; ASCII-safe `Location`; ASCII or punycode hosts; length measured with `String.length()` (D-19) |
| Q-12 | Case-sensitive (D-01; schema CHECK) |
| Q-13 | **Deferred** to Scenario C (D-32) |
| Q-14 | Automated error-mapping tests, plus a scripted real database outage that records the actual response time and health status (AC-10.4) |
| Q-15 | **Deferred.** Scenario C acceptance criteria need human approval in Phase 5. |

### 14.2 Contradictions
| ID | Resolution |
|---|---|
| X-01 | The stricter rule applies: no destination URLs or **hostnames** in logs. Database and JSON-parser messages are sanitized (§7). |
| X-02 | Resolved in design. The single CTE statement and a 2 s `statement_timeout` bound the time; the pool of 10 caps lock waiters. **Validate in MVP 3**: a 100× redirect test with 0 failures, and a forced-timeout test that expects `302`, an unchanged count and a failure counter of 1. |
| X-03 | Phase 1 exceeded its 40-minute target. Actual times are recorded in the AI log; the schedule risk is accepted. |
| X-04 | The Phase 2 schedule risk is accepted. |
| X-05 | No conflict (priority is sequencing). |
| X-06 | The approved JDBC deviation replaces `ddl-auto=validate` (D-22, NFR-12). |
| X-07 | Reject whitespace; never trim (D-19, AC-05.1). |
| X-08 | The 5 s local target is measured by script; no deadline is guaranteed (AC-10.4). |
| X-09 | D-27 has been reworded for JDBC. |

### 14.3 Implementation-dependent validation (not yet evidenced)
- Boot 4.1.3, Testcontainers 2.x and the Java 25 build.
- The timeouts are actually active.
- The CTE is suitable; otherwise the approved fallback is used.
- Concurrency counts are exact, with 0 failures.
- The DB-outage time is measured.
- Spotless and SpotBugs work on JDK 25.
- k6 results.
- Coverage of at least 80%.

None of these has been run yet.

## 15. Scenario C — approved abuse-control scope (NFR-14; AI-032)
The original requirement was ambiguous: "Make the URL shortener safe from abuse."

The human approved the following interpretation after Claude Code's discovery assessment and ChatGPT's independent review. It resolves **D-32**, **Q-13** and **Q-15**, and makes **429** part of FR-10.

| ID | Decision |
|---|---|
| Q1 | 429 `application/problem+json` with a positive integer `Retry-After` |
| Q2 | Rate-limit **only** `POST /api/v1/urls`. Redirect, details, analytics, health and docs are not limited. |
| Q3 | 10 creation attempts per 60 s per remote address (configurable) |
| Q4 | Reject **all** IP-literal destinations, including non-canonical numeric IPv4 forms |
| Q5 | Reject destinations on the configured shortener host |
| Q6 | At capacity, remove expired entries; if still full, refuse new keys with 429; tracked keys keep their windows |
| Q7 | At most 10,000 tracked keys (configurable); no memory-footprint claim |
| Q8 | Group IPv6 by /64 |
| Q9 | No host denylist |
| Q10 | Request-body size enforcement deferred (documented gap) |
| Q11 | Configuration under `app.abuse.*`, validated at startup |

**Acceptance criteria (approved scope):**
- **AC-14.C1:** with a fixed clock, exactly N (default 10) creation attempts per address per window are admitted. Attempt N+1 → 429 problem+json with `Retry-After` ≥ 1 and no row created.
- **AC-14.C2:** invalid attempts (bad URL, forbidden host, malformed JSON) consume the quota.
- **AC-14.C3:** the window resets deterministically at its end (clock-driven).
- **AC-14.C4:** limits are independent per client key. IPv4-mapped IPv6 equals IPv4, and IPv6 is grouped by /64.
- **AC-14.C5:** concurrent attempts never admit more than N.
- **AC-14.C6:** `X-Forwarded-For`, `Forwarded` and `X-Real-IP` do not affect the key.
- **AC-14.C7:** tracked keys never exceed the maximum under concurrent distinct keys. Expired entries are removed and capacity recovers. New keys are refused while full.
- **AC-14.C8:** no client address appears in logs, metric labels or 429 bodies. `shortener.ratelimit.rejections{reason}` increments.
- **AC-14.C9:** redirect, details, analytics, health and docs are not rate-limited.
- **AC-14.C10:** a limiter failure refuses the create (500) and stores nothing.
- **AC-05.C1:** IPv4 (dotted, shortened, integer, hexadecimal, octal) and IPv6 literals, `localhost` and `*.localhost`, and the shortener host in any letter case or port are rejected with 400, with nothing stored. Ordinary public hostnames are still accepted. There are no DNS lookups.
- **AC-05.C2:** existing stored links are not revalidated; their redirects are unchanged.

**Rejected recommendations:**
- rate-limiting access endpoints (Q2);
- a host denylist (Q9);
- an 8 KB body limit (Q10, deferred).

**Residual risks:**
- phishing or malware on public hostnames;
- hostnames resolving to private addresses (no DNS);
- distributed or botnet abuse and IPv6 rotation beyond /64;
- shared NAT or proxy clients sharing one limit;
- fixed-window edge bursts (up to 2N across a boundary);
- limits reset on restart and are per instance;
- public analytics (no authentication);
- oversized request bodies (unverified);
- unthrottled redirect, details and analytics traffic.
