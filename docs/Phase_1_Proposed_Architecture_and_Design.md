# Phase 1.3–1.5 — Proposed architecture and design

Status: ChatGPT proposal for independent review; not human-approved design. Phase 0, 1.1 and 1.2 are closed. The local docs/requirements.md is authoritative for approved requirements. Preserve execution plan v0.4. Resolve conflicts explicitly rather than silently changing approved scope.

## Objective and principles
Deliver a runnable local URL shortener rapidly, with a sound foundation for all 12 mandatory FRs, 14 NFRs and two EPRs. KISS, YAGNI, pragmatic separation of responsibilities, security and testability by design, evolutionary architecture. No optional features, microservices, messaging, distributed cache or production hosting. Human owns acceptance; Claude Code implements; ChatGPT independently reviews.

## Key design decisions (proposed mechanisms)
| ID | Decision | Recommendation and trade-off |
|---|---|---|
| AD-01 | Architecture | One layered Spring Boot application; avoid separate modules and unnecessary interfaces. |
| AD-02 | Stack | Java 25 LTS (approved), Spring MVC, Maven Wrapper; Boot 4.1.3 provisional, verify availability and compatibility during first build. Prefer managed dependencies. |
| AD-03 | Persistence | Spring JDBC/JdbcClient instead of JPA (proposed deviation from v0.4). Explicit SQL for atomic updates and upserts; no Hibernate ddl-auto setting; Flyway plus real database tests validate schema compatibility. |
| AD-04 | Database | Single PostgreSQL instance; 18.7 previously environment-tested per Claude report; pin verified image for Compose and Testcontainers. No HA claim. |
| AD-05 | Deployment | Docker Compose, persistent named volume, external configuration, Maven Wrapper and GitHub Actions. Bind local prototype ports to loopback where practical. |
| AD-06 | API | Versioned REST, separate redirect path, ProblemDetail (RFC 9457 compatible). |
| AD-07 | Codes | SecureRandom Base62, seven case-sensitive characters; unique constraint; three total attempts; collision-safe insert; codes are not authentication. |
| AD-08 | Redirect | 302, Location stored destination, Cache-Control: no-store; HEAD not counted. |
| AD-09 | Analytics | Synchronous atomic total/daily writes in separate transaction; bounded execution; valid redirect survives analytics failure; possible undercount. |
| AD-10 | Schema | Two tables, V1 includes daily analytics schema; no speculative indexes. |
| AD-11 | Evolution | Flyway V2 adds nullable expiration, preserves existing data. |
| AD-12 | Security | Essential validation/privacy from day one; bounded local abuse controls in Scenario C. No auth or phishing protection claim. |

Document six concise ADRs in docs/architecture.md: monolith; stack/persistence; code allocation; analytics consistency/failure isolation; schema evolution; incremental security. Map to existing D identifiers rather than replacing them.

## Architecture and flows
Client -> Spring MVC controllers -> services -> JDBC repositories -> PostgreSQL. Cross-cutting: validation, Problem Details, configuration, Clock, health, metrics and sanitized logging. Proposed packages api, service, domain, repository, validation, config, exception; abuse only in Scenario C. Consolidate classes where appropriate; no empty abstractions.

Create: validate -> generate -> INSERT ... ON CONFLICT (short_code) DO NOTHING RETURNING id -> retry collision only (three attempts total) -> 201 or 503. Parameterized SQL; generator seam for deterministic tests.

Redirect: validate code -> lookup -> check expiration (brownfield) -> capture one UTC decision timestamp -> invoke separate transactional analytics recorder for GET only -> 302. No outer transaction holding a connection during analytics. Atomic increment and daily upsert; GREATEST(last_accessed_at, event timestamp); rollback both on failure; catch outside transactional boundary; sanitized failure metric. Use a consistent snapshot or single query for analytics reads so total equals sum(daily) during concurrent writes. Unknown/malformed code 404; expired 410; lookup unavailable 503. HEAD same redirect decision, no increment.

## API proposal
| Method/path | Success |
|---|---|
| POST /api/v1/urls | 201, Location points to details resource; body shortCode, shortUrl, originalUrl, createdAt |
| GET /r/{shortCode} | 302, Location, no-store |
| HEAD /r/{shortCode} | Same redirect status/headers, no count |
| GET /api/v1/urls/{shortCode} | 200, shortCode, shortUrl, originalUrl, createdAt, lastAccessedAt, totalRedirects, status |
| GET /api/v1/urls/{shortCode}/analytics | 200, shortCode, status, totalRedirects, daily [{date,count}] |
| GET /actuator/health | 200 UP / 503 DOWN, details hidden |

Creation request {"originalUrl":"https://example.com"}. Brownfield adds optional expiresAt with explicit ISO-8601 offset; future instant only; expired when now >= expiresAt; details/analytics remain 200 with EXPIRED status. Greenfield status ACTIVE. Daily UTC dates ascending, only recorded days, no range filtering. CamelCase JSON. Errors application/problem+json, about:blank initially, sanitized details, 400 invalid/malformed JSON, 404 unknown, 405 unsupported method, 415 unsupported content type, 503 collision exhaustion or narrow DB-unavailability errors, 500 unexpected defects; 410 brownfield; 429 with Retry-After Scenario C. No sensitive values in errors. Review API compatibility across increments.

## Schema proposal
V1 short_link: BIGINT generated identity PK; short_code VARCHAR(7) unique, case-sensitive and Base62 length check; original_url VARCHAR(2048) not null; created_at TIMESTAMPTZ not null; last_accessed_at nullable TIMESTAMPTZ; total_redirects BIGINT not null default 0 check >=0.
V1 link_daily_stat: link_id BIGINT FK restrictive delete; stat_date DATE; redirect_count BIGINT not null check >=0; PK(link_id,stat_date). Both key columns non-null. V2 adds nullable expires_at TIMESTAMPTZ CHECK(expires_at IS NULL OR expires_at > created_at); no backfill. Review timestamp precision and Unicode length semantics.

## Operational and security choices
Provisional Hikari pool 10, acquisition 2s, statement 2s, analytics lock 1s; review simpler bounded transaction/statement/socket approach. Local DB-down test target controlled 503 within 5s; not a guaranteed end-to-end deadline. Tune against 100 concurrent requests; healthy analytics failures must be zero. Validate absolute HTTP/S, host, max 2048 Unicode characters, no whitespace/control chars/userinfo; preserve accepted destination, ASCII hostname or punycode proposed; no destination fetch or DNS checks. Configured base URL, forwarded headers disabled. No destination URLs/hosts, visitor IPs or user agents in logs; no persistent visitor identifiers. Health-only Actuator, Micrometer failure counter. Scenario C: bounded in-memory fixed-window POST limiter keyed by remote address, cleanup, fail closed for new keys at capacity proposed; literal private/loopback/link-local restrictions and self-reference checks; detailed policy requires later human approval.

## NFR architectural fitness (preliminary, not validated)
| NFR | Enabler | Validation / residual risk |
|---|---|---|
| 01 Reliability | Unique constraint, bounded retries, analytics isolation | Forced collision/exhaustion, failure injection; DB lookup outage still fails |
| 02 Durability | Transactions, named volume | Restart smoke; no disaster recovery guarantee |
| 03 Security | Validation, parameterized SQL, configured base | Negative tests, spoofed headers, scans; phishing residual |
| 04 Privacy | Minimal schema, sanitized logs | Sentinel host/path absent, no visitor columns |
| 05 Performance | Indexed lookup, JDBC, pool | k6 50 VUs, 100 links, 15s warmup + 60s measured, no redirect following; p95 <=100ms and >=99.9% 302 targets, not SLA/gate |
| 06 Concurrency | Atomic SQL, constraints, consistent read snapshot | 100 concurrent creates and 100 redirects to same link; exact counts, zero failures; hot-row contention |
| 07 Maintainability | Layered packages | Review separation; avoid premature abstractions |
| 08 Testability | Clock, generator seam, JUnit, Testcontainers | Critical tests and >=80% core line coverage final |
| 09 Observability | Actuator, Micrometer, sanitized logs | Health and failure counter tests |
| 10 Scalability | Stateless core, indexed lookup | Document single DB bottleneck and local limiter state; no distributed deployment claim |
| 11 Portability | Compose, wrapper, external config | Clean checkout run |
| 12 Safe change | Flyway V1/V2 | Migration regression preserving data |
| 13 Quality | CI, JaCoCo, Spotless, SpotBugs, Trivy, Gitleaks | Actual checks, no unresolved critical findings; tooling exceptions require human acceptance |
| 14 Abuse | Validation and bounded request limiter | Scenario C approved negative/boundary tests; per-instance limits |

No significant redesign currently identified for prototype scope; independent review and implementation validation pending. Performance/lock contention, Java 25 compatibility and database failure timing are material risks. Do not introduce distributed infrastructure without evidence and human approval.

## Incremental delivery
MVP1 20m: app, PostgreSQL, Compose, V1, health, first build and real DB integration test. MVP2 25m: create/redirect, validation, persistence, collisions, errors, critical tests. Internal checkpoint only; disposable smoke data before analytics, no historical count claim. MVP3 25m: total/daily analytics, timestamps, failure isolation, concurrency/persistence, API docs, human review, v0.1-greenfield. Consider recording analytics from first redirect if simpler; do not defer daily analytics to brownfield. Brownfield 55m: genuine finding, impact analysis, regression, V2 expiry, preserve data, v0.2-brownfield. Scenario C 35m: clarify abuse intent, alternatives, human-approved criteria, controls/tests, residual risks, v0.3-abuse-controls. Final quality 45m, docs 40m. Full approved budget 360m including environment 25, design 40, repo setup 20, contingency 30. Targets not measured effort; independent earlier estimate greenfield 85–100m. No optional scope.

## Decisions to defer
Exact dependency versions and formatter compatibility (15m timebox), detailed classes, pool/timeouts tuning based on tests; actual brownfield finding; detailed abuse thresholds/capacity and policy. Keep all approved requirements and human gates. Correct misleading “unguessable” wording and stale cross-references in later approved consolidation. No code or local files changed by this proposal.
