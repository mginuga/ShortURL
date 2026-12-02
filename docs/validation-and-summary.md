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
| NFR-13 Quality | Build, tests, Spotless and SpotBugs pass on JDK 25; gitleaks secret scan (`scripts/secret-scan.sh`) clean | Partial: Trivy, JaCoCo and CI pending |
| NFR-14 Abuse | — | Scenario C |
