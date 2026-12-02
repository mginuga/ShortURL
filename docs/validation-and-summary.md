# Validation evidence and summary

This document records **actual results only**. Planned checks are listed separately and are never shown as passed. Times come from the local machine clock (CST, 2026-12-02).

**Environment:** Windows 11 Home; Oracle JDK 25.0.5; Maven 3.9.16 (wrapper 3.3.4); Docker Engine 29.10.1 (WSL 2); `postgres:18-alpine` = PostgreSQL 18.7, digest `sha256:0115267ab5a509022df9319c77be365cef335adb71556c75f60f5360ee247e71`.

---

## MVP 1 — Walking skeleton (Phase 3)

### Resolved versions (from `./mvnw dependency:list`)
| Component | Version |
|---|---|
| Spring Boot (parent, starters) | **4.1.3**, as provisioned |
| Spring Framework | 7.0.11 |
| Flyway (`spring-boot-starter-flyway`, `flyway-database-postgresql`) | 12.4.0 |
| PostgreSQL JDBC | 42.7.14 |
| HikariCP | 7.0.2 |
| Tomcat | 11.0.27 |
| Jackson | 3.1.8 (`tools.jackson`) |
| JUnit Jupiter | 6.0.3 |
| Testcontainers (`testcontainers-postgresql`, `-junit-jupiter`) | 2.0.5 |
| Spotless Maven plugin / google-java-format | 3.12.0 / 2.0.0 |
| SpotBugs Maven plugin / SpotBugs | 4.10.5.0 / 4.10.5 |

No version had to be changed. No JPA, Hibernate, Lombok or other unapproved dependency was added.

### Build and automated tests
| Check | Result | Evidence |
|---|---|---|
| `./mvnw -v` | **PASS** | Maven 3.9.16, Java 25.0.5 |
| `./mvnw verify` (first run, before quality plugins) | **PASS** | 23 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS (05:48:49 → 05:49:34) |
| `./mvnw verify` (with Spotless and SpotBugs bound) | **PASS** | 23 tests passed; `spotless:check` clean; SpotBugs `BugInstance size is 0`; BUILD SUCCESS (05:51:39 → 05:52:23) |
| Spotless on JDK 25 | **PASS** | Ran without a compatibility error and detected real format violations in a test file. They were fixed with `spotless:apply` and the check is now clean. No H-12 exception is needed. |
| SpotBugs on JDK 25 | **PASS** (limited scope) | Analysed `target/classes`. Only one main class exists so far. |

### Integration tests: `WalkingSkeletonIntegrationTests` (real PostgreSQL 18 via Testcontainers, no H2)
| Test | Proves | Result |
|---|---|---|
| `databaseIsReachableAndIsPostgres18` | Connectivity; server version 18.x | PASS |
| `flywayAppliedV1Successfully` | Flyway history = `[1]`, success | PASS |
| `bothV1TablesExistAndExpiryIsNotYetPresent` | `short_link` and `link_daily_stat` exist; no `expires_at` yet (H-03) | PASS |
| `statementTimeoutIsActiveOnApplicationConnections` | `SHOW statement_timeout` = `2s` on the app's DataSource (D-28) | PASS |
| `statementTimeoutCancelsLongStatement` | `pg_sleep(3)` is cancelled with "statement timeout" | PASS |
| `hikariPoolUsesApprovedStartingValues` | Pool 10; acquisition 2000 ms; `connectTimeout` 2; `socketTimeout` 5 (D-26) | PASS |
| `validLinkRowIsAcceptedWithDefaults` | Valid row accepted; `total_redirects` defaults to 0 | PASS |
| `duplicateShortCodeIsRejected` | Unique constraint (FR-03 foundation, AC-03.1) | PASS |
| `shortCodesAreCaseSensitive` | `abcdefg` and `ABCDEFG` coexist (Q-12) | PASS |
| `nonBase62OrWrongLengthShortCodeIsRejected` (×6) | Base62 7-character CHECK | PASS |
| `negativeTotalRedirectsIsRejected` | Non-negative CHECK | PASS |
| `dailyStatRequiresExistingLinkAndNonNegativeCount` | FK and non-negative CHECK | PASS |
| `healthIsUpAndHidesDetails` | `/actuator/health` 200, `"status":"UP"`, no components or details | PASS |
| `otherActuatorEndpointsAreNotExposed` (×5) | `/actuator`, `/env`, `/beans`, `/metrics`, `/info` → 404 | PASS |

### Runtime smoke (Docker Compose PostgreSQL + `./mvnw spring-boot:run`)
| Check | Result | Evidence |
|---|---|---|
| PostgreSQL healthy | PASS | `docker compose up -d --wait` → Healthy in about 4 s; `postgres Up (healthy) 127.0.0.1:5432->5432/tcp` |
| Localhost-only port binding | PASS | `docker compose port postgres 5432` → `127.0.0.1:5432` |
| Named persistent volume | PASS | `shorturl_pgdata` |
| Credentials | PASS | Password generated into the git-ignored `.env` (never printed); `git check-ignore .env` confirms |
| Flyway migration | PASS | Log: "Successfully applied 1 migration … now at version v1"; `flyway_schema_history`: `1 \| create short link and daily stat \| t` |
| Application startup | PASS | "Started UrlShortenerApplication in 4.242 seconds"; Tomcat on 8080 |
| `GET /actuator/health` | PASS | `HTTP 200`, body `{"groups":["liveness","readiness"],"status":"UP"}` (no details or components) |
| Other Actuator endpoints | PASS | `/actuator`, `/actuator/env`, `/beans`, `/metrics`, `/info` → `HTTP 404` |
| Tables exist | PASS | `flyway_schema_history`, `link_daily_stat`, `short_link` |
| `statement_timeout` active | PASS | Server default from psql = `0`; a JDBC session opened with the app's connection options = `2s`. So the value comes from the app's connection options (the integration test shows the same on the app's own DataSource). |
| Shutdown | PASS | App process stopped; `docker compose stop` (volume kept) |

### Observations and deferred items
- **Mockito/Byte Buddy dynamic-agent warning on JDK 25** ("Mockito is currently self-attaching… will no longer work in future releases"). It is not a failure today and was predicted in Phase 0. **Deferred** to MVP 2, when mocks are first used: configure Mockito as a `-javaagent` in Surefire.
- The health response lists probe group names (`liveness`, `readiness`) but no details. Accepted as non-sensitive.
- **Not yet validated** (planned, not run): the DB-outage 503 timing (MVP 3 script), concurrency, the analytics CTE, the k6 workload, JaCoCo coverage, Trivy, a clean-checkout run, CI. (gitleaks: first run during repository integration, see AI-020 and AI-021.)
- `statement_timeout`, `connectTimeout` and `socketTimeout` are **configured and observed**. They are **not** claimed to guarantee any end-to-end deadline.

## NFR traceability: MVP 1 status
| NFR | MVP 1 evidence | Status |
|---|---|---|
| NFR-01 Reliability | Unique and Base62 constraints enforced (tests) | Foundation verified; retry logic in MVP 2 |
| NFR-02 Durability | Named volume; Flyway schema persisted | Foundation; restart evidence in MVP 3 |
| NFR-03 Security | `forward-headers-strategy=none`; health-only Actuator; DB bound to 127.0.0.1 | Config verified (Actuator by test); header behaviour tested in MVP 2 |
| NFR-04 Privacy | No visitor columns in V1; JDBC SQL logging at INFO | Foundation; sentinel test in MVP 3 |
| NFR-05 Performance | — | Final phase |
| NFR-06 Concurrency | — | MVP 3 |
| NFR-07 Maintainability | One entry class; no placeholder packages | On track |
| NFR-08 Testability | Testcontainers `@ServiceConnection` harness working | Foundation verified |
| NFR-09 Observability | Health UP with DB; details hidden | Verified (health); failure metric in MVP 3 |
| NFR-10 Scalability | Stateless app | Documented later |
| NFR-11 Portability | Wrapper + Compose + `.env.example` | Local run verified; clean checkout at final |
| NFR-12 Safe change | Flyway V1 with validate-on-migrate; schema exercised by tests | Verified for V1 |
| NFR-13 Quality | Build, tests, Spotless and SpotBugs pass on JDK 25 (MVP 2: one narrow SpotBugs suppression awaiting acceptance); gitleaks secret scan (`scripts/secret-scan.sh`) clean | Partial: Trivy, JaCoCo and CI pending |
| NFR-14 Abuse | — | Scenario C |

---

## MVP 2 — Core URL shortening (Phase 3)
Scope: FR-01, FR-02, FR-03, FR-04, FR-05, FR-07 (`createdAt`), FR-09, FR-10. Out of scope: analytics, link details, `lastAccessedAt`, expiry, abuse controls.

### Build and automated tests (2026-12-02, 07:02:21–07:03:04 CST)
| Check | Result | Evidence |
|---|---|---|
| `./mvnw verify` | **PASS** | **166 tests, 0 failures, 0 errors, 0 skipped**; BUILD SUCCESS |
| Unit tests | PASS | 98: `UrlValidatorTests` 72, `RedirectServiceTests` 10, `AppPropertiesTests` 7, `LinkServiceTests` 5, `DomainTests` 4 |
| Integration tests (real PostgreSQL 18, Testcontainers) | PASS | 68: `LinkApiIntegrationTests` 45, `WalkingSkeletonIntegrationTests` 23 (the MVP 1 tests are kept and now share one context and container) |
| Spotless | PASS | `spotless:check` clean |
| SpotBugs | PASS, **with 1 narrow suppression** | `BugInstance size is 0`. Before the suppression there were 2 × `EI_EXPOSE_REP2`: the Spring-injected `LinkRepository` stored in `LinkService` and `RedirectService`. `spotbugs-exclude.xml` suppresses that pattern for that class pair and field type only. **Needs human acceptance (H-12).** |
| Mockito JDK 25 warning | **Resolved** | Mockito loaded with `-javaagent` (dependency-plugin `properties` goal plus Surefire `argLine`). 0 "self-attaching" or "loaded dynamically" lines in the build log. |
| `scripts/secret-scan.sh` | PASS | Run before commit; see AI-024. |

### Acceptance criteria → tests
| AC | Test(s) | Result |
|---|---|---|
| AC-01.1 create returns `201`, relative `Location`, `shortUrl` = base + `/r/` + code, all fields | `LinkApiIntegrationTests.createReturns201WithRelativeLocationAndConfiguredShortUrl`, `AppPropertiesTests` | PASS |
| AC-01.2 spoofed `Host`, `X-Forwarded-*` and `Forwarded` are ignored | `spoofedHostAndForwardedHeadersNeverChangeShortUrlOrLocation` (raw socket request) | PASS |
| AC-02.1 `302`, ASCII-safe `Location`, `Cache-Control: no-store` | `redirectReturns302WithStoredLocationAndNoStore`, `nonAsciiDestinationRedirectsWithAsciiSafeLocationButIsStoredUnchanged`, `worstCaseLocationHeaderForAMaximumLengthUrlStillRedirects`, `DomainTests` | PASS |
| AC-02.2 unknown code → `404`; malformed code → `404` with no DB lookup | `unknownCodeReturns404ProblemAfterOneLookup`, `malformedCodeReturns404WithoutDatabaseLookup` (×7, spy `never()`), `RedirectServiceTests` (×8, `verifyNoInteractions`) | PASS |
| HEAD handled explicitly, same status and headers as GET | `headIsHandledExplicitlyWithSameStatusAndHeadersAsGet` | PASS |
| AC-03.1 unique constraint | MVP 1 `duplicateShortCodeIsRejected` | PASS |
| AC-03.2 forced collision → retry; existing row unchanged | `collisionRetriesWithNewCodeAndLeavesExistingRowUnchanged`, `LinkServiceTests.collisionRetriesWithNextCode` | PASS |
| AC-03.3 3 collisions → `503`, nothing persisted | `threeCollisionsReturn503AndPersistNothing`, `LinkServiceTests.exactlyThreeAttemptsThenExhausted` | PASS |
| Case-sensitive codes | `shortCodesAreCaseSensitiveEndToEnd`, MVP 1 `shortCodesAreCaseSensitive` | PASS |
| AC-05.1 rejections (parameterized) | `UrlValidatorTests.rejectsWithSafeReason` (51 cases), `invalidUrlReturns400ProblemWithoutEchoingInput` (13 cases over HTTP) | PASS |
| AC-05.2 accepted forms; URL stored exactly as submitted | `acceptsValidHttpUrls` (18), `createPersistsUrlExactlyAsSubmittedWithUtcMicrosecondTimestamp` | PASS |
| AC-05.3 2,048 accepted, 2,049 rejected (ASCII, non-ASCII, surrogate pairs) | `asciiBoundaryAccepts2048AndRejects2049`, `nonAsciiBoundaryCountsCharactersNotBytes`, `supplementaryCharactersCountAsTwoUnits…`, `lengthBoundaryWithNonAsciiAccepts2048AndRejects2049` (stored `char_length` = 2048) | PASS |
| AC-05.4 no fetch, no DNS | The validator is syntactic only (`java.net.URI`, `IDN`); `https://does-not-exist.invalid/` is accepted | PASS (by design and test) |
| AC-07.1 `createdAt` from the `Clock`, UTC, µs | `createsLinkWithUtcTimestampTruncatedToMicroseconds` (clock in a non-UTC zone); integration: clock `…30.123456789Z` → `createdAt` `…30.123456Z`, same value stored | PASS |
| AC-09.1 repeated destination → independent links | `repeatedDestinationCreatesIndependentLinks`, `LinkServiceTests.repeatedDestinationIsNotDeduplicated` | PASS |
| AC-10.1 `application/problem+json` with `type`, `title`, `status`, `detail` | `assertProblem` in every error test | PASS |
| AC-10.2 400, 404, 405, 415, 503, 500 | `malformedJsonReturns400WithoutParserDetails` (×3), `nonJsonContentTypeReturns415`, `unsupportedMethodsReturn405`, `approvedDatabaseAvailabilityExceptionsReturn503` (×4, the approved types), `databaseUnavailableDuringCreateReturns503`, `unexpectedErrorsReturnSanitized500` (×2, including a non-approved `DataAccessException` → 500) | PASS |
| AC-10.3 no stack traces, class names, SQL or URLs in responses | `assertSanitized` | PASS |
| AC-10.4 real DB outage timing | — | **Not run** (MVP 3 script) |

### Runtime smoke (Compose PostgreSQL + `./mvnw spring-boot:run`, 07:03–07:04 CST)
| Check | Result | Evidence |
|---|---|---|
| Health | PASS | `{"groups":["liveness","readiness"],"status":"UP"}`, HTTP 200 |
| Create | PASS | `HTTP/1.1 201`, `Location: /api/v1/urls/d9knCE6`; `shortUrl` `http://localhost:8080/r/d9knCE6`, `createdAt` `2026-12-02T13:03:40.522842Z` |
| Redirect (not followed) | PASS | `302`, `Location: https://example.com/docs?page=1#top`, `Cache-Control: no-store` |
| Repeated destination | PASS | `d9knCE6` and `SVWk3E2` are distinct; both redirect to the same destination |
| Invalid URL | PASS | `javascript:alert(1)` → 400 `application/problem+json`; leading or trailing space → 400 (not trimmed) |
| Unknown and malformed codes | PASS | `/r/Zz9Zz9Z` → 404 problem; `/r/bad` → 404 |
| HEAD | PASS | `302`, same `Location`, `Cache-Control: no-store` |
| Spoofed `Host` / `X-Forwarded-Host` | PASS | `shortUrl` stays `http://localhost:8080/r/…` |
| Non-ASCII destination | PASS (second attempt) | Stored as `https://example.com/café?q=日本`; `Location: https://example.com/caf%C3%A9?q=%E6%97%A5%E6%9C%AC`. The first attempt passed the JSON as a Git Bash command-line argument and returned no code: a client-side argument-encoding issue on Windows, not investigated further. Sent again as a UTF-8 file: pass. |
| 405 / 415 / malformed JSON | PASS | 405, 415, and 400 `Failed to read request` |
| Logs (spot check; not the MVP 3 sentinel test) | PASS | 0 occurrences of destinations, hosts or spoofed values; only `event=link_created shortCode=…` lines |

### Findings fixed during MVP 2
1. **Long non-ASCII URLs broke the redirect (defect).** A valid 2,048-character non-ASCII URL percent-encodes to a `Location` header of about 12–18.4 KB. Tomcat's default 8 KB response-header buffer turned that into a **500** (`HeadersTooLargeException`).
   - Fix: `server.tomcat.max-http-response-header-size: 24KB`, plus a worst-case test (2,028 × `日` → `Location` longer than 18,000 characters → 302).
   - The generic `server.max-http-response-header-size` key is **ignored in Boot 4**. The first attempt used it, and the tests caught that.
   - **Residual risk:** some proxies and clients limit headers to 8 KB. Documented in the README.
2. **`type` missing from Problem Details.** Spring 7 leaves `ProblemDetail.type` null and omits it from the JSON; under RFC 9457 an absent `type` means `about:blank`. AC-10.1 requires the field, so `type: about:blank` is now set explicitly, including on the framework-generated 400, 404, 405 and 415 responses.

### Not yet validated (planned)
Analytics (FR-06, FR-14), link details, `lastAccessedAt`, 100-way concurrency (AC-03.4), DB-outage timing (AC-10.4), the privacy sentinel log test (NFR-04), JaCoCo, Trivy, k6, CI and a clean-checkout run. Smoke-test data is disposable and is **not** analytics history.
