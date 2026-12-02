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

## MVP 3 — Analytics and greenfield completion (Phase 3)
Branch `feature/greenfield`, on top of `main` @ `2721529`. All evidence comes from runs on 2026-12-02 (CST machine clock). Timings are local measurements on one developer machine, not guarantees.

### Automated suite (exit regression run)
`./mvnw verify`, 07:24:05–07:25:14 (69 s): **187 tests, 0 failures, 0 errors, 0 skipped**. `spotless:check` clean; SpotBugs `BugInstance size is 0`; BUILD SUCCESS.

| Class | Tests | Type |
|---|---|---|
| `AnalyticsIntegrationTests` (new) | 13 | Integration (Testcontainers PostgreSQL) |
| `ResilienceIntegrationTests` (new) | 2 | Integration (real lock and real container pause) |
| `PrivacyIntegrationTests` (new) | 1 | Integration (output capture) |
| `OpenApiIntegrationTests` (new) | 2 | Integration |
| `RedirectServiceTests` (10 → 13) | 13 | Unit |
| `LinkApiIntegrationTests`, `WalkingSkeletonIntegrationTests` | 45 + 23 | Integration (unchanged) |
| `UrlValidatorTests`, `AppPropertiesTests`, `DomainTests`, `LinkServiceTests` | 72 + 7 + 4 + 5 | Unit (unchanged) |

The 166-test baseline is kept. `RedirectServiceTests` was rewritten for the new constructor. Its 10 MVP 2 cases (8 malformed codes, unknown, found) are preserved in substance: 8 malformed + unknown + GET recorded + HEAD + 2 failure-isolation cases. Totals: 101 unit and 86 integration.

### AC → test matrix (MVP 3)
| AC | Evidence |
|---|---|
| AC-06.1 new link = 0 | `AnalyticsIntegrationTests.newLinkHasZeroCountsNullLastAccessedAndActiveStatus` |
| AC-06.2 N redirects = N | `eachGetRedirectIncrementsTotalDailyAndLastAccessed` (N = 3); smoke (3, then 4 after the restart) |
| AC-06.3 404 / HEAD not counted | `headUnknownAndMalformedRequestsAreNeverCounted`; `RedirectServiceTests.headResolvesButNeverRecords`, `unknownCodeIsNotFoundAndNothingIsRecorded`. 410 arrives with brownfield. |
| AC-06.4 100 concurrent = 100, failure counter 0 | `hundredConcurrentRedirectsAreAllCountedWithConsistentReadsAndNoFailures` (100 × 302, total 100, metric delta 0) |
| AC-07.2 `lastAccessedAt` null until the first counted redirect | `newLinkHas…`; `headUnknownAndMalformed…` (still null after HEAD) |
| AC-07.3 monotonic `lastAccessedAt` | `lastAccessedAtNeverMovesBackwards`: a write with an earlier timestamp does not move it back (`GREATEST`). This is a deterministic out-of-order test, not a timing race. |
| AC-14.1 / AC-14.2 UTC day | `utcMidnightSplitsDailyCountsAndDaysAreAscending` (`23:59:59.999Z` and `00:00:00.000Z`, clock zone America/Chicago); `RedirectServiceTests.getRecordsOneRedirectWithUtcDateFromTheSameMicrosecondInstant` (clock zone UTC+14) |
| AC-14.3 Σ daily = total | `utcMidnight…` and the concurrent reader in `hundredConcurrentRedirects…` (every read during the 100 redirects was consistent; 0 inconsistencies) |
| AC-14.4 today = 100 | `hundredConcurrentRedirects…` |
| AC-03.4 100 concurrent creates | `hundredConcurrentCreatesGiveHundredDistinctCodesAndRows` (100 distinct codes, 100 rows, each mapped to its own URL) |
| Failure isolation (D-06, X-02, H-04) | `ResilienceIntegrationTests.analyticsTimeoutStillRedirects…`: a real `FOR UPDATE` lock from a second session → 302 in **2,024 ms** (2,045 ms in the targeted run); counts and `lastAccessedAt` unchanged; metric +1; counting resumes after release. Unit: timeout and unexpected exceptions are both isolated. |
| AC-10.4 DB unavailable → 503 | `pausedDatabaseGives503ThenRecovers` (container **paused**, connections hang): redirect 503 in **5,019 ms**, create 503 in **5,017 ms**, health 503 `DOWN` in **5,043 ms**; first 302 **9 ms** after unpause. Smoke (database **stopped**): see below. |
| NFR-04 privacy | `PrivacyIntegrationTests`: sentinel host, path and query flow through create, GET, HEAD, details, analytics, an analytics failure, 4 invalid-input 400s, a malformed-code 404, a 503 and a 500. None appear in the logs or the error bodies. The container log from the smoke run (299 lines) has 0 destination or host mentions. |
| Details / analytics 404 | `unknownCodeDetailsAndAnalyticsReturn404Problem` (2); `malformedCodeDetailsAndAnalyticsReturn404WithoutLookup` (4, with no repository call) |
| AC-11.1 OpenAPI | `OpenApiIntegrationTests`: all 4 paths and 5 operations, the documented 302, no `/actuator` paths; Swagger UI returns 200 |
| AC-11.2 curl examples | `README.md` § API (one example per endpoint); `scripts/smoke.sh` runs them |
| AC-04.1 persistence | Smoke: after an app container restart and a database container **recreate** (`--force-recreate`, named volume kept), links and analytics are intact |

### Test effectiveness (temporary mutations, reverted)
| Mutation | Test that failed | Then |
|---|---|---|
| Controller counts every method (HEAD counted) | `headUnknownAndMalformedRequestsAreNeverCounted` (`expected: 0L`) | Reverted; grep-verified |
| Analytics failure log adds `e.getMessage()` | `PrivacyIntegrationTests` ("logs must not contain sentinel-host-q7x4.example") | Reverted; grep-verified |

### Runtime: Compose `app` profile and `scripts/smoke.sh`
The image `url-shortener:local` was built from the `Dockerfile` in 57 s. It uses Temurin 25 JDK/JRE Alpine, pinned by digest, and runs as the non-root `app` user. `docker compose --profile app up -d --wait` brought both containers to healthy. `scripts/smoke.sh` then ran 07:22:58–07:23:38 and exited 0:

| Step | Result |
|---|---|
| Health | 200 `UP` |
| Create, 3 × GET, 2 × HEAD | 201; 3 × 302 with the destination in `Location`; 2 × HEAD 302 |
| Details / analytics | `totalRedirects` 3 (HEAD not counted), `lastAccessedAt` set, `status` `ACTIVE`; `daily` `[{2026-12-02, 3}]` |
| Errors | unknown 404, malformed 404, invalid URL 400 |
| App container restart | redirect 302; total 4 |
| Database container recreated (volume kept) | total 4; analytics unchanged |
| Database **stopped** | redirect 503 in **2,169 ms**, details 503 in **2,100 ms**, health 503 in **2,101 ms** |
| Database started again | first 302 after **115 ms**; health 200; final total 5 |

The `pgdata` volume still exists after the run. The stack was stopped, not removed.

**Outage timing against the 5 s local target (AC-10.4).**
- A stopped database (connections refused) answers in about 2.1 s, the Hikari connection timeout.
- A paused database (connections hang) answers in about 5.0 s, the pgJDBC `socketTimeout`. Across two runs it took 5,017–5,049 ms, **marginally above the 5 s target**.

AC-10.4 defines a target to measure and record, not a guarantee, so this is a finding for the human to judge, not a hidden failure.

### Quality gates at MVP 3 exit
| Gate | Result |
|---|---|
| `./mvnw verify` | Pass (187 tests) |
| Spotless | Pass |
| SpotBugs | Pass (0 findings; no new suppression) |
| Secret scan | Pass: staged content (69 files) and full history (4 commits), no leaks, 10:06 |
| Actuator exposure | Health only. Metrics are verified through the in-process `MeterRegistry`. |
| JaCoCo, Trivy, k6, CI, clean-checkout run | **Not run**: final validation phase |

### Manual acceptance suite (human, about 10 critical scenarios)
Run these against the Compose stack (README Option A). The human records the result; Claude Code does not mark them as passed.

| # | Scenario | Expected |
|---|---|---|
| M-01 | Create a link for an `https` URL | 201, relative `Location`, `shortUrl` built from `APP_BASE_URL` |
| M-02 | Open `shortUrl` in a browser | Lands on the destination |
| M-03 | `curl -I` the short URL, then check the details | 302; `totalRedirects` unchanged |
| M-04 | Redirect 3 times, then fetch the analytics | Total +3; today's UTC count +3; total = Σ daily |
| M-05 | Create `javascript:alert(1)`, a URL with user info, and one with a trailing space | 400 problem+json; the URL is not echoed |
| M-06 | Unknown and malformed codes on `/r/`, details and analytics | 404 problem+json |
| M-07 | Swagger UI | All endpoints listed; try-it-out create works |
| M-08 | Restart the app container | Links and counts are kept |
| M-09 | Stop PostgreSQL, call redirect and health, then start it again | 503 problem+json and health `DOWN`; recovers without an app restart |
| M-10 | Inspect `docker compose logs app` | No destination URLs or hosts; only codes, events and categories |

### Not yet validated (planned)
- JaCoCo ≥ 80%
- Trivy image scan
- k6 workload
- the CI workflow
- a clean-checkout run
- the full-history confidentiality review
- brownfield expiry (410, AC-06.3 for 410, AC-11.3)

## Greenfield acceptance (`v0.1-greenfield`)
| Item | Evidence |
|---|---|
| Accepted commit | `39ab204` (MVP 3), merged to `main` by the human via PR #2 as `fe7370a9` at 10:11:17 CST. The merge tree is identical to `39ab204` (`2f2f7aa…`). |
| Tag | `v0.1-greenfield` (annotated, object `1a0ef36d`) → commit `fe7370a9c0f13c0e679241e384428753f225eeb0`, pushed to `origin` |
| Independent review | ChatGPT AI-DLC review: **PASS with documented limitations**. AV-01, AV-02 and AV-03 PASS; AV-04 PASS with limitations; AV-05 PASS with qualifications (source and evidence reviewed, **tests not independently executed**). No blocking defects. Recorded after the merge (AI-027). |
| Human decisions | HD-03: paused-DB 503 at 5,011–5,049 ms accepted as a documented limitation; timeouts unchanged. HD-04: unauthenticated Swagger UI and OpenAPI accepted for the local prototype. HD-05: deterministic AC-07.3 evidence accepted. |
| Manual acceptance suite M-01 to M-10 | No results recorded in the repository. The human accepted MVP 3 on the exit report and the independent review. |

### PR #2 acceptance checklist (recorded retrospectively)
`gh` is not installed, so the PR body could not be updated. This is the equivalent record:

| Check | Status | Evidence |
|---|---|---|
| Scope limited to approved MVP 3 (no expiry, no V2, no abuse controls) | Done | AI-026 artifacts; V1 is the only migration |
| `./mvnw verify` green | Done | 187 tests, 0 failures (MVP 3 § Automated suite) |
| Critical AC tests green | Done | MVP 3 AC → test matrix |
| Spotless / SpotBugs | Done | Clean / 0 findings |
| Secret scan (staged and history) | Done | No leaks (10:06, re-run before the commit) |
| Confidentiality inspection of staged files | Done | AI-026 |
| Docs and AI log updated | Done | AI-025, AI-026 |
| Independent review | Done, **after the merge** | AI-027 |
| Human acceptance | Done | AI-027 (HD-03 to HD-05) |
| Merge by the human | Done | `fe7370a9` |
| Tag after acceptance | Done | `v0.1-greenfield` → `fe7370a9` |

### Final-validation follow-ups (added at greenfield closure)
| ID | Follow-up |
|---|---|
| FV-01 | Repeat the 100-concurrent-redirect test, as a repeated run, at final validation. |
| FV-02 | Harden `scripts/smoke.sh` so an incorrect HTTP status or count gives a non-zero exit. Today it prints values for a human to compare. |
| FV-03 | Add bounded HTTP request timeouts and reliable reader-thread cleanup (`finally`) to the concurrency tests. |
| FV-04 | Verify the actual PostgreSQL timeout exception translation: which Spring exception a real `statement_timeout` cancellation produces (and so the logged category), beyond the mocked `QueryTimeoutException`. |

These are in addition to the existing final gates, which stay open: JaCoCo ≥ 80%, Trivy, k6, CI, a clean-checkout run, and the full-history confidentiality review before any public release.

## Scenario B — Brownfield: link expiry (Flyway V2)
Branch `feature/brownfield`: refactor commit `e29f447`, then the feature commit. Runs on 2026-12-02 (CST machine clock).

### Automated suite
| Checkpoint | Run | Result |
|---|---|---|
| Refactor (no behaviour change) | `./mvnw verify` 10:35:42–10:36:54 | **189 tests**, 0 failures/errors/skipped; Spotless clean; SpotBugs 0 |
| Feature (final regression) | `./mvnw verify` 10:44:28–10:45:45 | **230 tests**, 0 failures/errors/skipped; Spotless clean; SpotBugs 0 |

New tests, 43 in total: `ExpiryIntegrationTests` 17, `ExpiryParserTests` 16, `LinkStatusTests` 4, `MigrationRegressionTests` 2, `ResilienceIntegrationTests` +1, `RedirectServiceTests` +3. Totals: 124 unit and 106 integration.

**Baseline test changes (all documented, none weakened):**
- Mechanical signature updates: `Link` gained `expiresAt`, `create` gained `expiresAt`, `insertIfCodeFree` gained a 4th matcher. These are in `LinkServiceTests`, `DomainTests`, `RedirectServiceTests` and `LinkApiIntegrationTests`.
- `WalkingSkeletonIntegrationTests`, two version-specific assertions updated:
  - applied versions `[1]` → `[1, 2]`;
  - "expiry not yet present" → "V2 adds nullable `timestamptz` `expires_at`".

  The V1-only evidence moved to `MigrationRegressionTests.isolatedDatabaseCanBeMigratedToExactlyV1`.
- Structural reliability changes (B07): reader cleanup, bounded waits, the shared lock helper.

### AC → test matrix (Scenario B)
| AC / finding | Evidence |
|---|---|
| AC-08.1 optional, offset required, no TTL | `ExpiryIntegrationTests.omittedAndNullExpiryKeepTheGreenfieldBehaviour`, `nonUtcOffsetIsNormalizedToUtcInTheResponseAndTheDatabase`, `invalidExpiryIsA400ProblemAndNothingIsStored` (no offset, garbage, empty, `P30D`), `nonStringExpiryIsA400Problem`; `ExpiryParserTests` (11 malformed forms, never trimmed) |
| AC-08.2 at or before creation → 400 | `invalidExpiry…` (past; equal; equal with a −06:00 offset); `oneMicrosecondAfterCreationIsAccepted` |
| B02 µs normalization | `invalid…` case `10:15:30.1234569Z` (equal after truncation → 400); `ExpiryParserTests.subMicrosecondDigitsAreTruncatedNotRounded` |
| AC-08.3 boundary (fixed clock) | `boundaryCountsOnlyActiveGetsAndKeepsHistoryAfterExpiry`: −1 µs → 302; at expiry → 410; +1 day → 410. `LinkStatusTests` (null, −1 µs, equal, +1 µs). |
| AC-08.4 / AC-06.3 expired not counted | `boundary…`: total stays 2 and `lastAccessedAt` stays at −1 µs after 410 GET and HEAD; `RedirectServiceTests.linkExpiringAtTheDecisionInstantIsGoneAndNeverRecorded` (GET and HEAD) |
| B01 same instant for expiry and analytics | `RedirectServiceTests.linkExpiringOneMicrosecondAfterTheDecisionInstant…` (recorded at `23:59:59.999999Z`, day `2026-12-02`); `boundary…` (`lastAccessedAt` = the −1 µs instant) |
| B10 HEAD | `boundary…` (active HEAD 302 not counted; expired HEAD 410) |
| AC-08.5 history kept, status | `boundary…`: details and analytics 200, both `EXPIRED`, total 2, daily `[{2026-12-02, 2}]` |
| AC-08.6 / NFR-12 V1 data | `MigrationRegressionTests.v1DataSurvivesV2UnchangedAndStillRedirects` (below) |
| B03 constraint → 500, not 400 | `unexpectedConstraintViolationIsASanitized500`; the database CHECK is enforced in `MigrationRegressionTests` |
| AC-10.2 / AC-10.3 410 problem | `boundary…`: `application/problem+json`, `type` `about:blank`, `status` 410, no `Location`, no URL |
| Sanitized 400 | `invalidExpiry…`: the body never contains the submitted value or the URL; `ExpiryParserTests.detailsNeverEchoTheInput` |
| Existing 404 behaviour | `unknownAndMalformedCodesStay404` and the unchanged greenfield tests |
| AC-11.3 docs | `openApiDocumentsExpiry` (410 on GET and HEAD, `expiresAt` on the request schema, `EXPIRED`); README |
| B11 / FV-04 | `ResilienceIntegrationTests.realStatementTimeoutTranslatesToQueryTimeoutExceptionAndTimeoutCategory`: `QueryTimeoutException`, SQLSTATE 57014, `category=timeout` |

### V1 → V2 migration evidence (isolated database)
*Qualification (BR-04): this test drives the real service and repository SQL on the migrated database, not an HTTP server connected to it. The HTTP behaviour on a migrated database is shown by the BR-02 Compose runtime check (below).*

`MigrationRegressionTests` creates a throwaway database per test in the shared container and drops it afterwards. Flyway is applied with an exact target. The test:
1. Migrates to V1 only, and inserts an unvisited link plus a visited non-ASCII link (µs timestamps, total 5, daily rows `{11-03: 2, 11-04: 3}`).
2. Migrates to V2: applied versions are `[1, 2]`.
3. Checks every link and stat row is **identical** before and after (codes, URLs, timestamps, totals, daily counts), and that both migrated links have a **null** `expires_at`.
4. Redirects the migrated link through the real `RedirectService` and `LinkRepository` on the migrated database: ASCII-safe URI, total 6 with `lastAccessedAt` set, Σ daily = 6.
5. Confirms the V2 CHECK `ck_short_link_expires_after_created` rejects `expires_at = created_at` and `< created_at`.
6. Confirms new links insert with and without an expiry.

### Test effectiveness (temporary mutations, reverted and grep-verified)
| Mutation | Detected by |
|---|---|
| Boundary `>=` → `>` (`decisionInstant.isAfter(expiresAt)`) | 4 failures: `LinkStatusTests.exactlyAtExpiryIsExpired`, `ExpiryIntegrationTests.boundary…`, `RedirectServiceTests.linkExpiringAtTheDecisionInstant…` [GET and HEAD] |
| µs truncation removed from `ExpiryParser` | 2 failures: `ExpiryParserTests.subMicrosecond…` and `invalidExpiry…` case [8] (201 instead of 400, because PostgreSQL rounded the value up) |

### Quality gates
`./mvnw verify` pass (230); Spotless pass; SpotBugs 0 (no new suppression); secret scan before each push (AI-028, AI-029). The runtime smoke and Compose stack were **not re-run** in Scenario B. FV-02 (smoke hardening) and the outstanding final gates remain open.

### Scenario B — independent assurance follow-up (BR-01 to BR-04)
ChatGPT reviewed the committed code and evidence: **conditional PASS**, with no major architectural or migration defects. It did not execute the tests. The four findings were addressed with this evidence:

| Finding | Change | Evidence |
|---|---|---|
| BR-01 PostgreSQL timestamp range | No code change. The bound in `ExpiryParser` is verified to be the real limit. | `ExpiryIntegrationTests.extremeStorableExpiryRoundTripsThroughPostgres`: `9999-12-31T23:59:59.999999Z`, `+10000-01-01T00:00:00Z` and `+294276-12-31T23:59:59.999999Z` are stored and read back **exactly** through pgJDBC and the API, and stay ACTIVE (302). `unstorableExpiryIsASanitized400`: `+294277-01-01T00:00:00Z` and `+999999999-…` give 400 with no echo and nothing stored. `postgresRejectsTheFirstInstantPastTheParserBound`: PostgreSQL itself accepts `294276-12-31 23:59:59.999999+00` and rejects `294277-01-01` as out of range. No business horizon was added. |
| BR-02 V2 runtime | `scripts/smoke-expiry.sh` (new; exits non-zero on any mismatch; never deletes data) | Run 10:56:10–10:57:04, exit 0, on the **existing** `pgdata` volume. Before: Flyway `1`, 5 links, 1 daily-stat row. The app log shows `Current version … 1` → `Successfully applied 1 migration … now at version v2`. After: Flyway `1,2`; link and stat checksums unchanged; all pre-existing `expires_at` null. A pre-existing link: ACTIVE, `expiresAt` null, GET 302 and HEAD 302, total 0 → 1. Create without expiry: 201, null, 302. Create with an expiry 5 s ahead in the `-06:00` offset: returned normalized to UTC; 302 GET and HEAD before expiry; after expiry GET 410, HEAD 410 (`application/problem+json`); details and analytics `EXPIRED`, total 1, daily count 1. A missing offset and a past expiry both gave 400. The volume was kept; the container log (32 lines) has 0 destination mentions. |
| BR-03 decision instant | `RedirectService` takes the instant **immediately after** a successful lookup; it serves expiry, `lastAccessedAt` and the UTC day | `RedirectServiceTests.linkThatExpiresDuringTheLookupIsGoneAndNotCounted` (the clock passes expiry inside the mocked lookup → 410, nothing recorded) and `analyticsUseTheInstantTakenAfterTheLookup` (recorded with the post-lookup instant and its UTC day). **Both failed on the previous order** (2 failures, 10:53) and pass after the fix. |
| BR-04 migration qualification | Docs | See below |

**Qualification of the migration evidence (BR-04).** `MigrationRegressionTests` exercises the **real `RedirectService` and `LinkRepository` SQL** against a database migrated from V1 to V2. It does **not** run an HTTP server connected to that migrated database. The HTTP behaviour on a migrated database is shown by the BR-02 runtime check, which used the real Compose volume and the containerized app.

**Regression:** `./mvnw verify` 10:57:13–10:58:39: **238 tests**, 0 failures/errors/skipped. The 230 earlier tests are kept unchanged; 8 are new (BR-03 2, BR-01 6). Spotless clean; SpotBugs 0.

## Scenario C — Abuse controls (creation rate limiting, destination rules)
Branch `feature/abuse-controls`, from `176c697c`. Runs on 2026-12-02 (CST machine clock).

### Automated suite
| Checkpoint | Run | Result |
|---|---|---|
| Targeted (new and changed classes) | `./mvnw test -Dtest=…` 11:15:52–11:16:43 | **145 tests**, 0 failures. Passed on the first run. |
| Mutation (limiter boundary) | 11:16:48–11:17:22 | 7 of 9 selected tests failed as expected (details below); reverted |
| Full regression, first attempt | `./mvnw verify` 11:17:33–11:18:55 | **306 tests**, 0 failures/errors/skipped; Spotless clean; **SpotBugs 1 finding** (EI_EXPOSE_REP2, see AI-032); build failed |
| Full regression, final | `./mvnw verify` 11:19:15–11:20:34 | **306 tests**, 0 failures/errors/skipped; Spotless clean; SpotBugs 0; BUILD SUCCESS |

There are 68 new tests: 238 baseline + 68 = 306.

| Class | New tests |
|---|---|
| `UrlValidatorTests` | +36 (net +34, because 2 cases moved out) |
| `CreationRateLimiterTests` | 8 |
| `ClientKeyTests` | 5 |
| `RateLimitIntegrationTests` | 8 |
| `DestinationRulesIntegrationTests` | 13 |

Baseline test changes are listed in `docs/scenarios.md` (Scenario C, execution). No assertion was weakened.

### AC → test matrix (Scenario C)
| AC | Evidence |
|---|---|
| AC-14.C1 exactly N, then 429 + `Retry-After`, no row | `RateLimitIntegrationTests.exactlyTenAttemptsAreAdmittedThenA429WithRetryAfterAndNoRow`: production default 10, `Retry-After: 60`, problem+json, `about:blank`, 10 rows. `CreationRateLimiterTests.admitsExactlyTheLimitThenRefusesWithRetryAfter` (39.5 s → 40) |
| AC-14.C2 invalid attempts consume quota | `invalidAttemptsConsumeTheQuota`: a bad scheme, an IP literal and malformed JSON, then 7 creates, then 429; 7 rows |
| AC-14.C3 deterministic reset | `windowResetIsDeterministic` (HTTP: +59 s → 429 with `Retry-After: 1`; +60 s → 201). `windowResetsExactlyAtItsEnd` (−1 ns refused, `Retry-After` never 0) |
| AC-14.C4 independent keys, normalization, /64 | `CreationRateLimiterTests.keysAreIndependent`; `ClientKeyTests` (mapped IPv4, equivalent IPv6 spellings, /64 grouping, non-literal fails closed) |
| AC-14.C5 concurrency | `RateLimitIntegrationTests.concurrentAttemptsAdmitExactlyTheQuota` (100 concurrent HTTP → exactly 10 × 201, 90 × 429, 10 rows); `concurrentAttemptsOnOneKeyNeverExceedTheLimit` (200 threads → 10) |
| AC-14.C6 spoofed headers | `spoofedForwardedHeadersCannotBypassTheLimit`: a different `X-Forwarded-For`, `X-Real-IP` and `Forwarded` on every request; still 10 × 201, then 429 |
| AC-14.C7 capacity bound, cleanup | `capacityIsStrictUnderConcurrentDistinctKeysAndNewKeysAreRefused` (500 concurrent distinct keys, bound 50 → exactly 50 tracked; 450 capacity rejections); `trackedKeysKeepTheirWindowsWhenCapacityIsExhausted`; `expiredEntriesAreRemovedAndCapacityRecovers` |
| AC-14.C8 privacy and metric | `noClientAddressInLogsBodiesOrMetricLabels` (captured output, 429 body, all meter IDs); `metricsCarryOnlyTheReasonTag`; the quota and capacity counters asserted |
| AC-14.C9 other endpoints unaffected | `otherEndpointsAreNotRateLimited`: after the 429, 30 GET redirects (302, all counted), HEAD 302, details 200, analytics 200, health 200, `/v3/api-docs` 200 |
| AC-14.C10 limiter failure fails closed | `limiterFailureFailsClosedWithoutCreating`: limiter throws → 500, sanitized, 0 rows |
| AC-05.C1 destination rules | `UrlValidatorTests.rejectsIpLiteralHostsInEveryForm` (20 forms: dotted, shortened, integer, hex, octal, IPv4 and IPv6, public and private), `rejectsLocalhostAndItsSubdomains`, `rejectsTheShortenerHostInAnyCaseAndPort`, `ordinaryHostnamesAreStillAccepted` (including `sub.short.example`, `1password.com`, `0xdead.example`). HTTP: `DestinationRulesIntegrationTests.forbiddenDestinationsAreSanitized400sAndNotStored` (11 cases; no echo; 0 rows), `ordinaryPublicHostnameIsStillAccepted` |
| AC-05.C2 stored links unchanged | `previouslyStoredIpLiteralLinkKeepsItsRedirectBehaviour`: a pre-existing `http://192.0.2.10/old` row still gets a 302 with an unchanged `Location` and stored value |

### Mutation evidence
**Boundary mutation:** `current.used >= limit` → `>` in `CreationRateLimiter` allows N+1. It was caught by 7 tests:
- `RateLimitIntegrationTests.exactlyTenAttempts…` (HTTP);
- `CreationRateLimiterTests`: `admitsExactlyTheLimit…`, `windowResetsExactlyAtItsEnd`, `keysAreIndependent`, `trackedKeysKeepTheirWindows…`, `concurrentAttemptsOnOneKey…`, `metricsCarryOnlyTheReasonTag`.

The source was restored from a backup copy and the restoration verified (`grep`). The final regression ran on the restored code.

### Not verified or not run
- **Q10, request-body size:** not tested. Whether a body size limit exists is unverified (residual risk).
- No runtime smoke against Compose for Scenario C. The behaviour is covered over real HTTP in the Testcontainers suite only.
- **Memory footprint** of 10,000 keys: not measured, and no claim is made (Q7).
- FV-01, FV-02, JaCoCo, Trivy, k6, CI, the clean checkout and the full-history review remain open (see `docs/project-status.md`).

## Final validation (release readiness, `release/readiness`)
These runs were made on 2026-12-02 (CST machine clock) against the accepted `main` tree plus the release-readiness changes. No functional code changed.

| Gate | Run | Result |
|---|---|---|
| P0 confidentiality, full history | 11:40–11:44. Covered every published ref (`main`, 3 `feature/*` branches, `refs/pull/1–4` (all ancestors of `main`), 2 tags), 15 commits, and every path ever committed. | gitleaks: no leaks (staged and full history). Commit identities are noreply only. No `.env`, credentials, employer names, personal emails, machine paths or transcript links. **Human judgment items:** the real author name in commit metadata, and planning docs that paraphrase the assignment (the original brief is not available for comparison). |
| `./mvnw verify` with JaCoCo | 11:45:57–11:49:04 (alongside the Trivy scan; first JaCoCo download) | **306 tests**, 0 failures/errors/skipped. Spotless clean; SpotBugs 0; **JaCoCo: all coverage checks met**. Line coverage: service 100% (123/123), validation 98.1% (106/108), domain 92.6% (25/27); all packages 96.8%. |
| FV-01 repeat concurrency | 3 runs, 11:50:00–11:51:33: `hundredConcurrentRedirects…`, `hundredConcurrentCreates…`, `CreationRateLimiterTests` concurrency × 2. 3 runs, 11:51:50–11:53:36: `RateLimitIntegrationTests.concurrentAttemptsAdmitExactlyTheQuota`. | All runs exit 0. The last run's surefire XML was checked: 0 failures and 0 errors. *Correction during the run: the first combined `-Dtest` pattern did not select the HTTP rate-limit test, so it was re-run separately.* |
| FV-02 smoke hardening | `scripts/smoke.sh` 11:45:08–11:45:33 against the Compose stack | **22 PASS checks**, exit 0 ("SMOKE PASSED"). Outage: redirect 503 in 2,139 ms, details 503 in 2,085 ms; first 302 after restart 234 ms. **Negative check:** against a closed port the script exits non-zero (7) after reporting `FAIL health`. |
| Trivy (`aquasec/trivy@sha256:6c905f47…`, v0.77.0), HIGH/CRITICAL | 11:46:10–11:49:42 on `url-shortener:local` | `app/app.jar`: **0**. OS (Alpine 3.24.4): **9 HIGH, 0 CRITICAL**, all with fixed versions: BusyBox CVE-2026-140044 (`busybox`, `busybox-binsh`, `ssl_client` → 1.37.0-r32) and OpenSSL CVE-2026-107494 (`libcrypto3`, `libssl3`, `openssl` → 3.5.10-r0), plus further rows in the same packages. **Open:** remediation needs a base-image digest refresh (human decision). |
| k6 (NFR-05) via `scripts/perf.sh` (`grafana/k6:1.4.2`, digest-pinned) | 11:53:42–11:55:20. 50 VUs, 100 seeded links, 15 s warm-up plus a 60 s measurement window, redirects not followed. Path: k6 container → `host.docker.internal:8080` → Docker Desktop port forward → app container. 8 logical CPUs, Windows 11, Docker Desktop (WSL 2). | **Measurement window: p95 90.36 ms (target ≤ 100 ms, met); checks 99.92% 302 (target ≥ 99.9%, met)**; avg 38.7 ms, p99 130.8 ms, max 468.9 ms. Whole run: 64,056 requests at about 672 requests/s, 40 failed. **All 40 failures were client-side `dial: i/o timeout`** on the Docker Desktop host network path, not HTTP errors. Not investigated further (environmental). **Deviation:** the 100 links were seeded by idempotent SQL, because the creation limit (10 per 60 s) blocks API seeding. |
| GitHub Actions CI | Run 46935088818 on `f0fa317`, 17:55:58–17:57:43 UTC | Job `verify`: success. Steps "Build, test and quality gates" (`./mvnw verify`) and "Secret scan" both succeeded. The CI log contents (test counts) were not inspected; that needs authenticated log access. |
| Clean public checkout | 11:56:05–11:57:20. An anonymous `git clone` of the public repository, branch `release/readiness` @ `f0fa317`; `cp .env.example .env`; separate Compose project `cleancheck` | `mvnw` is executable. `up --build --wait` took 44 s, both containers healthy (Docker build cache warm, so not a cold first build). Health `UP`; Swagger 200. **Step 6 code blocks executed verbatim** (exit 0): A (302, HEAD not counted, total 1); B (302 before expiry, 410 after, `EXPIRED`, past expiry 400); C (2 × IP literal and `localhost` 400; burst 201×4 then 429 with `Retry-After: 38`; redirect 302). Step 8: stop and restart kept `totalRedirects` = 2. The scratch volume `cleancheck_pgdata` is left in place; the project volume `shorturl_pgdata` was untouched. |

**Not done or open:**
- ChatGPT findings **SC-01 to SC-04 were not received** in this session, so they have not been addressed.
- Trivy base-image remediation (human decision).
- `./mvnw verify` was not run from the clean clone. CI covers a clean environment.
- The cold first-build time was not measured.
- GitHub Actions are pinned to major versions, not SHAs.
