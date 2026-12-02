# Phase 1.3–1.5 — Independent architecture review

**Status: FOR CHATGPT REVIEW AND HUMAN APPROVAL.** This review proposes design decisions; it does not approve any. Approved requirements (`docs/requirements.md` §1–9) and plan v0.4 are unchanged.
**Reviewed:** `docs/Phase_1_Proposed_Architecture_and_Design.md` (ChatGPT proposal, AD-01 to AD-12), following `docs/Phase_1_Independent_Architecture_Review.md`.

## 0. Execution evidence and limitations

| Item | Fact |
|---|---|
| Mechanism | Three real subagents (type `Plan`, read-only tools) ran in parallel. Each received the same input documents and proposal and a role lens taken from the brief. None saw another's findings. Claude Code consolidated only after all three finished. |
| Model | Claude Code 2.1.334. Consolidator and subagents are the same underlying model (Claude Opus 5.5). |
| Timing (machine clock, 2026-12-02 CST) | Started 05:24:30. Launch around 05:25. Durations reported by the harness: **Agent 1 (Solution Architect) 117.6 s**, **Agent 2 (Senior Engineer) 118.4 s**, **Agent 3 (Quality and Security) 127.6 s**. All had finished by 05:27:22. |
| Tool calls | Agent 1: 4. Agent 2: 6. Agent 3: 5. All read-only; no files changed. |
| **Limitations** | (1) **One model, three lenses.** These are not independent models or independent humans, so they may share blind spots. (2) All agents could read earlier recommendations in `requirements.md` and `requirements-independent-review.md`, so their agreement with earlier positions is not independent evidence. (3) **Agent 1 only grep-searched** plan v0.4, the requirements review and the environment check; it did not read them in full. It read the proposal, the brief and `requirements.md` in full. (4) Effort and time figures are estimates. Nothing was built or measured. |

## 1. Executive recommendation

1. **The architecture fits. No significant redesign is needed (3/3 agents).** It is a layered Spring Boot monolith on a single PostgreSQL with two tables. All 14 NFRs can be met with mechanism-level refinements. None needs new infrastructure.
2. **Use JDBC (`JdbcClient`), not JPA (3/3).** Every write that matters is native SQL (`ON CONFLICT`, atomic increments, `GREATEST`, daily upsert). JPA would add:
   - lost-update risk from read-modify-write;
   - a poisoned transaction after a collision (`25P02`);
   - outer transactions held open by open-in-view;
   - Hibernate bind-parameter logging, a privacy risk.

   **This deviates from plan v0.4 and needs human approval (X-06).**
3. **Simplify the proposal in four places (consensus):**
   - Drop the separate 1 s lock timeout; a single statement/query timeout already covers lock waits.
   - Drop the `exception` package and any hand-written 405/415 handling; the framework's ProblemDetail support covers them.
   - Read analytics with one SQL statement (total and daily together).
   - Use about 5–6 packages and about 19 main classes.
4. **Resolve three blockers before MVP1:**
   - **X-06:** an approved replacement for `ddl-auto=validate`;
   - the **D-28 timeout mechanism and values**, which resolve X-02;
   - **X-07** (trim vs reject).
5. **Schedule risk remains material.** Agent 2 estimates greenfield at **95–125 min** against the 70 min target; the earlier estimate was 85–100. A cut list that defers work without dropping scope is in §7.

## 2. Individual agent findings (summary)

### Agent 1: Solution Architect
- **Accepts AD-01** (monolith) and **AD-03** (JDBC).
- **P0 findings:**
  - F1: `ddl-auto=validate` conflicts with JDBC. Replacement: Flyway validate-on-migrate plus Testcontainers tests that exercise every SQL statement plus the V1→V2 test.
  - F2: bound execution time with only Hikari `connection-timeout=2s` and `spring.jdbc.template.query-timeout=2s`; drop `lock_timeout`.
  - F3: read analytics in a single `LEFT JOIN` statement.
  - F4: create and lookup run in autocommit. `AnalyticsRecorder` is a separate bean with plain `@Transactional` (`REQUIRES_NEW` is unnecessary). It updates the parent row first, then the daily row, so locks are taken in a fixed order. The caller catches `DataAccessException` and `TransactionException`.
- **P1 findings:**
  - Truncate timestamps to microseconds.
  - Map these to 503: `CannotGetJdbcConnectionException`, `CannotCreateTransactionException`, `DataAccessResourceFailureException`, `QueryTimeoutException`.
  - Do not trim input (reject instead). `String.length() ≤ 2048` is safe against `VARCHAR(2048)`.
  - `VARCHAR(7)` plus a Base62 `CHECK`; delete restricted; no extra indexes.
- **P2 findings:**
  - Use a CTE as a fallback if there is contention.
  - Six packages, with no `exception` package.
  - Boot 4.1.3.
- **X-02 estimate:** pool 10 means at most about 9 lock waiters × an estimated 1–5 ms each, giving about 40× margin against 2 s. Connection-acquisition queueing for 100 threads is estimated at 0.1–0.5 s. If failures are above 0, raise both timeouts to 3 s and do not shrink the pool.
- **Rework risks:**
  - JPA;
  - reading analytics in two queries;
  - an outer `@Transactional` or open-in-view;
  - storing status instead of computing it;
  - leaving `status` out of the greenfield API;
  - no timestamp truncation.

### Agent 2: Senior Software Engineer
- **JDBC from an implementation-speed standpoint:** fewer classes, and no Hibernate SQL-logging risk.
- **P0 findings:**
  - Same `ddl-auto` conflict as Agent 1.
  - **`@GetMapping` also serves HEAD by default, so HEAD would be counted.** Add an explicit HEAD handler or method check, with a test.
  - **Record analytics in one CTE statement in autocommit.** It is atomic, needs no recorder bean or `REQUIRES_NEW`, and avoids proxy self-invocation traps. Bound it with a query timeout of about 3 s. *Agent 2 was unsure whether `spring.jdbc.template.query-timeout` applies to the Boot-configured `JdbcClient`; this must be verified.* Fallback: two statements in a `TransactionTemplate`.
- **P1 findings:**
  - Two timeout settings plus pgJDBC `connectTimeout=2`.
  - Single-statement analytics read.
  - `ResponseEntityExceptionHandler` plus ProblemDetail: built-in handling gives 400/405/415; custom mappings only for 404, 503 and 500.
  - A plain `UrlValidator` rather than Bean Validation.
  - Five packages (`api`, `service`, `domain`, `validation`, `persistence`).
  - Test the 503 mapping with `@MockitoBean`; check the time bound with a scripted container stop in the smoke script, not in JUnit.
  - **MVP1 Compose runs PostgreSQL only** (the app runs via `mvnw spring-boot:run`). Add the Dockerfile and the app container in MVP3.
- **P2 findings:**
  - Microsecond truncation.
  - Defer IDN.
  - Write the six ADRs briefly, after MVP3.
- **Build risks with Boot 4:**
  - `spring-boot-starter-flyway` is now required; so are `starter-webmvc` and the matching test starters.
  - `@MockBean` is removed; use `@MockitoBean`.
  - Testcontainers 2 has new artifact names and the `org.testcontainers.postgresql` package.
  - Jackson 3 moves to the `tools.jackson.*` packages. Whether `Instant` is serialized as ISO-8601 is **not verified** and must be asserted in a test.
  - springdoc 3.1.1 must be pinned and smoke-tested.
  - Spotless stays out of the MVP critical path.
- **Estimates:** MVP1 25–35 min, MVP2 35–45 min, MVP3 35–45 min. About 19 main classes and 6 tests.

### Agent 3: Quality and Security Engineer
- **JDBC from a correctness and safety standpoint:** explicit atomic SQL, no TRACE bind-parameter logging, no hidden outer transactions.
- **P0 findings:**
  - F1: **single-CTE write**, with one **server-side `statement_timeout` of about 2 s** and no `lock_timeout`. Test both sides of X-02:
    1. the 100-thread redirect test, recording the maximum analytics latency;
    2. a **forced-timeout test** that holds the row with `SELECT … FOR UPDATE` in another transaction and expects a 302, failure counter = 1 and counts unchanged.
  - F2: Hikari alone does not bound a hung server. Add pgJDBC `connectTimeout` of about 2 s and `socketTimeout` of about 5 s (greater than the statement timeout). Test with a mocked repository in MVP2, then a **dedicated stopped Testcontainers DB in MVP3** where create, redirect and details each return 503 within 5 s and health reports DOWN.
  - F3: X-06.
  - F4: **non-ASCII destinations can corrupt the `Location` header** (Tomcat writes headers as ISO-8859-1). Accept printable ASCII only and require IDN hosts in punycode. Check the raw authority for `@`. Never percent-decode. Never echo the URL in error responses.
  - F5: **PostgreSQL error text ("Failing row contains…") and Jackson parse messages can leak the destination into logs.** Log the exception class and category only. Extend the sentinel log test to cover the invalid-JSON, constraint-violation and DB-down paths.
- **P1 findings:**
  - Build `Location` without using the request host; test spoofed `Host`/`X-Forwarded-Host` against both `shortUrl` and `Location`.
  - HEAD check.
  - Microsecond truncation.
  - Single-statement read.
  - Accept `ON CONFLICT DO NOTHING RETURNING`.
  - **Public-repo hygiene:**
    - commit `.env.example` and gitignore `.env`;
    - Compose uses `${POSTGRES_PASSWORD}` with a clearly marked local default, bound to `127.0.0.1`;
    - gitleaks over the full history before the first push;
    - CI runs with `permissions: contents: read`.
  - X-07: do not trim.
- **P2 findings:** defer limiter capacity behaviour to Scenario C (F13); migration regression test design (F14).
- **New contradictions:** X-06, X-07, X-08, X-09 (see §6). Confirms the proposal follows the stricter X-01 rule.
- Defines greenfield release evidence (§7) and the production hardening that is out of scope.

## 3. Consensus, disagreements, alternatives

### Consensus (3/3 unless noted)
- AD-01 monolith; AD-03 JDBC with `JdbcClient`; human approval required for the `ddl-auto=validate` replacement (X-06).
- V1 includes the daily table. V2 adds a nullable `expires_at` with a CHECK constraint and no backfill.
- Code allocation uses `INSERT … ON CONFLICT (short_code) DO NOTHING RETURNING id`, 3 attempts, a generator seam.
- Analytics reads are a **single SQL statement**: the link row `LEFT JOIN` its daily rows. Under READ COMMITTED one statement sees one snapshot, so total always equals the sum of daily counts. No REPEATABLE READ is needed.
- No separate `lock_timeout`. One statement/query timeout of about 2 s, plus a Hikari connection timeout of about 2 s.
- Truncate `Clock` instants to microseconds. Derive the UTC date in Java from the same instant.
- Reject leading/trailing whitespace rather than trimming (X-07).
- `forward-headers-strategy=none`; Actuator exposes health only.
- Map connection/resource/timeout exceptions to 503 and everything else to 500.
- HEAD must be prevented from counting explicitly (Agents 2 and 3 found the Spring default; Agent 1 implicit).
- `status: ACTIVE` is returned from greenfield onward, so the brownfield change is additive (Agents 1 and 2).

### Disagreements

| Topic | Agent 1 | Agent 2 | Agent 3 | Consolidator view (proposal only) |
|---|---|---|---|---|
| Analytics write | Two statements in a separate `@Transactional` bean (CTE as fallback) | **One CTE statement**, autocommit | **One CTE statement**, autocommit | **CTE (2/3).** Atomic by construction, one round trip, no proxy pitfalls. Keep the two-statement form as the fallback if readability or testing suffers. |
| Timeout mechanism | Spring `query-timeout` 2 s (client-side) | Spring `query-timeout` about 3 s (applicability to `JdbcClient` unverified) | **Server-side `statement_timeout` about 2 s** plus pgJDBC `connectTimeout` 2 s / `socketTimeout` 5 s | **Server-side `statement_timeout`** (for example via the JDBC URL `options`): it works regardless of Spring wiring. Add Hikari 2 s and pgJDBC `connectTimeout` 2 s. `socketTimeout` about 5 s as a backstop (Agent 1 would defer it). Verify in MVP1. |
| DB-outage test location | Mocked unit test; container-stop optional | Mocked test; container stop in **smoke script only** | Mocked test (MVP2) **and** a dedicated stopped Testcontainers test asserting < 5 s (MVP3) | Mocked test is required. Human chooses: automated container-stop test (stronger evidence for AC-10.4) or scripted smoke (faster). |
| Non-ASCII / IDN (Q-11) | An extra rule beyond requirements; defer | Defer; store as submitted | **P0:** printable ASCII only, punycode hosts (Location-header safety) | Agent 3's risk is real. A middle option needs no new rule: store as submitted and emit `Location` from `URI.toASCIIString()`. **Human decision.** |
| Packages | 6 (`… repository, config`) | 5 (`… persistence`; config at root) | — | Either is fine; take 5. |
| HEAD mechanism | Check the method inside the GET mapping | Explicit `HEAD` mapping | Check the method | Either; the test is what matters. |
| Greenfield estimate | — | 95–125 min | — | Kept as schedule risk alongside 85–100 (Phase 1.2). |

### Simplifications adopted in the proposals (none drop scope)
- Remove the separate lock timeout.
- Remove the `exception` package; remove hand-written 405/415 handling.
- No `REQUIRES_NEW` (no outer transaction exists).
- No Bean Validation for URLs.
- Compose runs PostgreSQL only in MVP1.
- ADRs kept short and written after MVP3.
- Pool tuning and `socketTimeout` may be deferred.

## 4. JDBC vs JPA decision and the six proposed ADRs (all **proposed**, pending human approval)

| ADR | Title | Proposed decision | Maps to |
|---|---|---|---|
| ADR-1 | Modular monolith | One layered Spring Boot app: `api → service → persistence`, plus `domain` and `validation`. No modules, messaging or cache. | AD-01, NFR-07, NFR-10, D-31 |
| ADR-2 | Stack and persistence | Java 25 (approved), Spring Boot 4.1.3 (Q-01), Spring MVC, **`JdbcClient` without JPA**, Flyway, PostgreSQL 18, Testcontainers 2.0.5 with `@ServiceConnection`. **Replaces `ddl-auto=validate`** with: Flyway validate-on-migrate, no edits to applied `V*` files, and Testcontainers integration tests that exercise every SQL statement. | AD-02, AD-03, AD-04, D-12, D-13, D-22, X-06, NFR-12 |
| ADR-3 | Code allocation | `SecureRandom` Base62, 7 characters, case-sensitive. `INSERT … ON CONFLICT DO NOTHING RETURNING id`, 3 attempts, then 503. Injectable generator. | AD-07, D-01, D-10, D-16, D-25, Q-12 |
| ADR-4 | Analytics consistency and failure isolation | Lookup in autocommit with no outer transaction. Record with **one CTE statement**: parent `UPDATE … total+1, GREATEST(last_accessed_at, :ts)`, then daily upsert. Bounded by a server-side `statement_timeout` of about 2 s. The caller catches the exception, increments a Micrometer counter and still returns 302. Reads use a single statement (`LEFT JOIN`). HEAD is not counted. | AD-09, D-05, D-06, D-15, D-20, D-27, D-28, X-02, H-04 |
| ADR-5 | Schema evolution | V1: `short_link` and `link_daily_stat` with CHECKs. V2: nullable `expires_at` with a CHECK, no backfill. Status is computed from `Clock`, never stored. Applied migrations are immutable. | AD-10, AD-11, D-22, NFR-12, H-03 |
| ADR-6 | Incremental security | Day-one controls (H-07); ASCII/Location safety (Q-11); sanitized exception logging; configured base URL and no forwarded headers; public-repo hygiene. Abuse controls arrive in Scenario C after Q-15 approval. | AD-12, NFR-03, NFR-04, NFR-13, NFR-14, H-13 |

## 5. NFR-to-architecture traceability (design support, not compliance)

| NFR | Value (approved) | Approved AC (short) | Supporting AD/ADR | Gap / refinement | Minimum foundational control | Increment | Fitness check (repeatable) | Classification | Residual risk |
|---|---|---|---|---|---|---|---|---|---|
| 01 Reliability | H | 3 attempts, 503 on exhaustion | ADR-3 | — | Unique constraint, generator seam | MVP2 | Forced-collision and exhaustion tests (0 rows on exhaustion) | Supported; implementation validation required | Single database is a single point of failure |
| 02 Durability | H | Restart smoke | ADR-2/5, named volume | Evidence is manual | Named volume | MVP3 | Restart smoke script plus output | Implementation validation required | No backup or disaster recovery |
| 03 Security | H | FR-05; configured base URL; health-only Actuator | ADR-6 | Location/ASCII (Q-11), request-host `Location` (F6), trim (X-07) | Validator, `forward-headers=none` | MVP1–2 | Parameterized negative tests; spoofed `Host`/`X-Forwarded-Host` on `shortUrl` and `Location` | Minor refinement | Open redirect, phishing (accepted) |
| 04 Privacy | H | Sentinel never appears in logs | ADR-6, ADR-2 (no Hibernate) | Database and Jackson error text can leak the destination | Exception-class-only logging; SQL logging off | MVP2 (test in MVP3) | Log-capture test across create, redirect, invalid JSON, constraint violation and DB-down paths | Minor refinement | Third-party debug logging if enabled |
| 05 Performance | M | k6 p95 / 302 rate reported | ADR-4 (one round trip), indexed lookup | Synchronous write on the redirect path | Pool 10, timeouts | Final | k6 workload (§7 of `requirements.md`) | Implementation validation required | WSL 2 network noise; hot-row serialization |
| 06 Concurrency | H | Exact counts, 0 failures | ADR-3, ADR-4 | X-02 | Atomic CTE, fixed lock order, single-statement read | MVP3 | 100× create; 100× redirect with a concurrent reader asserting total = Σdaily; forced-timeout test | Implementation validation required | Timeout tuning on Windows |
| 07 Maintainability | M–H | Layering checklist | ADR-1 | Proposal over-packaged | 5 packages, about 19 classes | MVP1 | Review checklist | Supported | — |
| 08 Testability | H | P0 AC tests; ≥80% coverage | Clock, generator seam, Testcontainers | Timestamp precision | Microsecond truncation | MVP1→Final | JaCoCo check on `service`/`domain`/`validation` | Minor refinement | Docker dependency in CI |
| 09 Observability | M | Health with DB; failure counter | Actuator, Micrometer | — | Health only, details hidden | MVP1/3 | Health UP/DOWN; counter increments on injected failure (`MeterRegistry`) | Supported | — |
| 10 Scalability | L | Bottleneck explained | ADR-1 | — | Stateless application | Final | Documentation | Supported (documented) | Single database; per-instance limiter |
| 11 Portability | H | Clean-checkout run | Compose, `mvnw`, `.env.example` | `.env` handling | `.env.example`, loopback binding | MVP1/Final | Fresh clone run recorded | Minor refinement; implementation validation required | — |
| 12 Safe change | H | V1 data survives V2 | ADR-5 | **X-06** (`ddl-auto`) | Flyway V1; immutable migrations | MVP1/Brownfield | Flyway `target=1` → seed → V2 → assert unchanged and not expired → 302 | Minor refinement; **needs approval** | — |
| 13 Quality | H | Gates run; exceptions accepted | CI, gitleaks, SpotBugs, Spotless, Trivy, JaCoCo | JDK 25 tooling | gitleaks before the first push; CI `contents: read` | Phase 2→Final | CI logs; H-12 exception record | Implementation validation required | Spotless/JDK 25 |
| 14 Abuse | M–H | Scenario C criteria | ADR-6 | D-32, Q-13, Q-15 | — | Scenario C | Approved boundary tests | Deferred by design | Per-instance state |

**No NFR is classified "significant change required."**

## 6. Dispositions: D, Q and X items (proposed; the human decides)

**Legend:**
- **AR**: already approved requirement, no action.
- **PM**: proposed mechanism, needs approval.
- **DEF**: deferred to the named increment.
- **HA**: human approval needed.

| ID | Local wording (short) | Disposition |
|---|---|---|
| D-01 | Random Base62, 7 characters, `SecureRandom`, unique index, bounded attempts | AR. Mechanism PM (ADR-3). |
| D-02 | Redirect 302 + no-store | AR |
| D-03 | 404 unknown, 410 expired | AR |
| D-04 | RFC 7807 errors; Spring ProblemDetail mechanism pending | PM: ProblemDetail plus `ResponseEntityExceptionHandler`, with built-in 400/405/415 handling |
| D-05 | Atomic total UPDATE plus daily upsert | AR. Mechanism PM: single CTE (ADR-4). |
| D-06 | Analytics failure still redirects, is logged and metered | AR |
| D-07 | UTC; injectable Clock | AR. Add microsecond truncation (PM). |
| D-08 | Configured base URL | AR. Add: create `Location` not taken from the request (PM). |
| D-09 | Independent links | AR |
| D-10 | Retry outside the failed transaction | AR. Mechanism PM: ON CONFLICT. |
| D-11 | Java 25 | AR |
| D-12 | Boot 4.1.3, managed versions, springdoc 3.1.1, Maven 3.9.16, JaCoCo 0.8.16 | **HA** (Q-01). All three agents accept 4.1.3. |
| D-13 | PostgreSQL 18 (`postgres:18-alpine`) in Compose and Testcontainers | **HA**. Accept, pin the image. |
| D-14 | SpotBugs not Error Prone; Spotless pinned | Approved in principle. Versions DEF (Phase 2, H-12 timebox). |
| D-15 | Separate analytics transaction | AR. Realized as one autocommit statement (ADR-4), which satisfies "separate" and "atomic". **Confirm.** |
| D-16 | 3 attempts then 503 | AR |
| D-17 | 410 on redirect only | AR |
| D-18 | `now ≥ expiresAt`; future only | AR (brownfield) |
| D-19 | 2,048 limit, no fetching; "stored as submitted (trimmed)" | AR for limit and no-fetch. Trimming conflicts with AC-05.1 (**X-07**). ASCII/IDN **HA** (Q-11). |
| D-20 | HEAD not counted | AR. Add an explicit test (Spring routes HEAD to GET). |
| D-21 | Malformed code → 404 | AR. Regex check before any database lookup. |
| D-22 | Flyway owns the schema; `ddl-auto=validate`; BIGINT identity | **HA** (X-06): replace `ddl-auto` per ADR-2. |
| D-23 | Daily analytics: recorded days only, no range | PM: accept; ascending order. |
| D-24 | Rate-limit key = remote address, in memory | AR. Detail DEF (Scenario C). |
| D-25 | ON CONFLICT vs catching the exception; generator seam | PM: ON CONFLICT (3/3) |
| D-26 | Hikari timeout and pool size | PM: pool 10, `connection-timeout` 2 s, pgJDBC `connectTimeout` 2 s. Tuning DEF (Final). |
| D-27 | `AnalyticsRecorder` / `REQUIRES_NEW` / `@Modifying` / `GREATEST` / UTC in Java | PM: single CTE via `JdbcClient`; no `REQUIRES_NEW` or `@Modifying` (JPA terms, **X-09**). |
| D-28 | How analytics time is bounded, and the values | **HA**: server-side `statement_timeout` about 2 s, no `lock_timeout`, `socketTimeout` about 5 s as a backstop. |
| D-29 | 503 vs 500 mapping | PM: 503 for `CannotGetJdbcConnectionException`, `CannotCreateTransactionException`, `DataAccessResourceFailureException`, `QueryTimeoutException` and code exhaustion; everything else 500. **HA** to confirm. |
| D-30 | `forward-headers-strategy=none`; health-only Actuator | AR (H-07). Mechanism accepted. |
| D-31 | Package structure | PM: 5 packages `api`, `service`, `domain`, `validation`, `persistence` |
| D-32 | Rate-limiter design | DEF (Scenario C, Q-15) |
| Q-01 | Boot 4.1.3 vs 4.2.0 | **HA**: 4.1.3 recommended (3/3) |
| Q-02 to Q-07 | — | Already resolved (`requirements.md` §14.1) |
| Q-08 | Approve D-01 to D-10 | Partially resolved. Mechanisms for D-04, D-05 and D-10 are proposed above. |
| Q-09 | Statement/transaction timeouts; pool size | **HA**: covered by D-26 and D-28 |
| Q-10 | Package layout | PM (D-31) |
| Q-11 | Normalization, IDN, characters vs bytes | **HA**: (a) printable ASCII with punycode hosts (Agent 3), or (b) store as submitted and emit `Location` via `toASCIIString()`. Characters vs bytes: `String.length()` is safe (Agents 1 and 2). No trim. |
| Q-12 | Case-sensitive codes | PM: yes (Base62 CHECK; deterministic collation) |
| Q-13 | Limiter when full | DEF (Scenario C) |
| Q-14 | How the 503 bound is tested | **HA**: mocked test is required. Choose an automated stopped-container test (Agent 3) or a smoke-script stop (Agent 2). |
| Q-15 | Scenario C acceptance criteria | DEF (Phase 5 approval) |
| X-01 | Logging hostnames | The proposal complies with the stricter rule. **Still awaiting human confirmation.** |
| X-02 | Bounded time vs 0 failures at 100× on a hot row | **Resolved in design (PM)**: the pool caps lock waiters at about 9. Statement timeout about 2 s. Both sides tested (100× test with 0 failures; forced `FOR UPDATE` timeout test). Validated in MVP3. |
| X-03 | Phase 1 budget | Phase 1 has run from 04:45 to at least 05:27 CST on Claude Code time alone (about 42+ min elapsed, not focused effort). This exceeds the 40-minute target. Risk. |
| X-04 | Phase 2 budget | Unchanged risk |
| X-05 | P1 FRs vs P0 concurrency test | No conflict (recorded in `requirements.md`) |
| **X-06** (new) | `ddl-auto=validate` (H-07, §7.1, NFR-12, D-22) vs JDBC | **HA**: approve the ADR-2 replacement |
| **X-07** (new) | D-19 "stored trimmed" vs AC-05.1 "whitespace → 400" | **HA**: reject, do not trim (3/3) |
| **X-08** (new) | Proposal: DB-down bound "not a guaranteed end-to-end deadline" vs AC-10.4 "bounded time" | **HA**: set a number asserted by a test; 5 s locally proposed |
| **X-09** (new) | D-27 wording uses JPA terms (`@Modifying`, `REQUIRES_NEW`) | Reword when approved |

*The brief referred to X-01 to X-04; `requirements.md` also contains X-05, which is included above.*

## 7. Minimal incremental implementation sequence

Estimates are from Agent 2. They are labelled estimates, not targets or actual effort.

| Increment | Target | Estimate | Tasks (dependency order) | Acceptance gate |
|---|---:|---:|---|---|
| **MVP1** | 20 | 25–35 | 1. pom (Boot 4.1.3, Boot 4 starters, Testcontainers 2), wrapper. 2. `compose.yaml` (PostgreSQL only, named volume, `${POSTGRES_PASSWORD}`, 127.0.0.1), `.env.example`, `.gitignore`. 3. Flyway V1 (both tables, CHECKs). 4. `application.yml`: health only, `forward-headers-strategy=none`, Hikari/pgJDBC/statement timeouts, SQL logging off. 5. `@ServiceConnection` Testcontainers config plus a context/health/schema test. | `./mvnw verify` green; app starts against Compose; health UP; statement timeout verified active |
| **MVP2** | 25 | 35–45 | 1. `UrlValidator` with parameterized tests (no trim; Q-11 rule). 2. Generator and repository insert (ON CONFLICT). 3. `LinkService.create` (3 attempts, then 503). 4. POST controller with configured `shortUrl` and a non-request `Location`. 5. Redirect GET/HEAD (no counting yet), regex 404 before lookup, `no-store`. 6. ProblemDetail advice with 503/500 mapping and sanitized logging. 7. Integration tests for AC-01, 02, 03.2–03.4, 05, 09, 10 (mocked 503). | All P0 AC tests green; curl smoke. *Internal checkpoint only; data is disposable.* |
| **MVP3** | 25 | 35–45 | 1. CTE recorder, counter, HEAD exclusion. 2. Details and analytics endpoints (single-statement read, `status: ACTIVE`). 3. 100× create and 100× redirect tests (with a concurrent reader), forced-timeout test, UTC boundary test. 4. Sentinel log-capture test. 5. springdoc 3.1.1 with an `/v3/api-docs` smoke check. 6. Dockerfile plus the app in Compose; restart smoke evidence. 7. README curl examples. 8. AC→test matrix; human review; tag `v0.1-greenfield`. | Greenfield release evidence (below) |
| **Total greenfield** | **70** | **95–125** | | |

**Greenfield release evidence (Agent 3):**
- Tests pass for AC-01.1–2, 02.1–2, 03.1–4, 05.1–4, 06.1–4, 07.1–3, 09.1, 10.1–4, 11.1–2 and 14.1–4.
- The forced-timeout test and the sentinel log test pass.
- Restart smoke output is recorded.
- gitleaks reports clean and CI is green.
- The AC→test matrix is complete.
- The human review is recorded.

**Cut first if over time** (defers work; drops no scope):
1. ADR prose, moved to Phase 7.
2. Structured-logging polish (P1 at final).
3. Swagger UI examples (keep `/v3/api-docs`).
4. Dockerfile/app container, moved to the start of Phase 4, **only with human acceptance**, because AC-04.1 must be met before final.

**Never cut:**
- the concurrency tests;
- the HEAD test;
- the 503 mapping;
- the sentinel log test;
- gitleaks before the first push.

**Later scenarios:** unchanged from `requirements.md` §8. Expiry stays in brownfield via V2, with Agent 3's F14 migration test. Scenario C's detailed criteria need human approval first. No optional features.

**Schedule:** the greenfield estimate (95–125 min) exceeds the 70-minute target plus the 30-minute contingency. Phase 1 is also over budget (X-03). The human should decide whether to accept the overrun risk or apply the cut list early.

## 8. Decisions for human approval, and blockers before implementation

**Blockers before MVP1 starts:**

| # | Decision | Recommendation |
|---|---|---|
| B-1 | **X-06 / D-22 / ADR-2:** JDBC (`JdbcClient`) instead of JPA, replacing `ddl-auto=validate` with Flyway validate-on-migrate, immutable migrations, and integration tests exercising every statement | Approve (3/3) |
| B-2 | **D-28 / D-26 / Q-09:** server-side `statement_timeout` about 2 s; Hikari `connection-timeout` 2 s; pgJDBC `connectTimeout` 2 s and `socketTimeout` about 5 s; pool 10; no `lock_timeout` | Approve. Raise to 3 s only if the 100× test shows failures. |
| B-3 | **Q-01 / D-12 / D-13:** Spring Boot 4.1.3 and PostgreSQL 18 (`postgres:18-alpine`) | Approve |

**Needed before MVP2:**

| # | Decision | Recommendation |
|---|---|---|
| H-A | **X-07:** reject whitespace, do not trim | Approve |
| H-B | **Q-11:** ASCII-only with punycode hosts (a), or store as submitted with an ASCII-encoded `Location` (b) | Choose. (b) is the smaller change; (a) is stricter. |
| H-C | **D-29:** the 503/500 exception mapping | Approve |
| H-D | **X-08 / Q-14:** 503 time bound of 5 s locally; automated stopped-container test or smoke-script stop | Approve 5 s and choose the test location |

**Needed before MVP3:**

| # | Decision | Recommendation |
|---|---|---|
| H-E | **ADR-4 / D-15 / D-27:** a single CTE statement satisfies "separate transaction" and "atomic" (2/3; Agent 1 preferred a `@Transactional` bean) | Approve the CTE, with the two-statement form as fallback |
| H-F | **X-01:** confirm the stricter no-hostname logging rule | Confirm |

**Also for approval:**
- **H-G:** the ADR-1 to ADR-6 set (§4) and D-31 packages. Recommendation: approve as proposed. Write the ADRs briefly after MVP3.
- **H-H:** schedule risk. Accept the 95–125 min greenfield estimate as a risk, or apply the cut list early.
