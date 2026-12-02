# Engineering summary: URL Shortener (engineer-led, AI-assisted)

> Every figure here comes from the committed evidence: `docs/validation-and-summary.md`, `docs/ai-development-log.md` (AI-001 to AI-034) and the Git history. Where something was not measured, this summary says so.

> Lessons learned and recommendations: [docs/retrospective.md](retrospective.md).

## 1. Business objective and delivered capabilities
**Objective.** Deliver a runnable URL shortener prototype that shows engineer-led, AI-assisted development across three situations: building from scratch, changing a live codebase, and turning an ambiguous requirement into testable scope.

**Delivered (all 12 mandatory FRs and 14 NFRs; no optional features):**
- **Create and redirect:**
  - `POST /api/v1/urls` with strict URL validation (no trimming, no DNS lookups, ASCII or punycode hosts, 2,048-character cap);
  - 7-character random base62 codes, with collision retry handled in SQL;
  - `GET`/`HEAD /r/{code}` → 302.
- **Analytics:** total and per-UTC-day redirect counts, plus `lastAccessedAt`.
  - Written in one atomic SQL statement; `HEAD` is never counted.
  - A failed analytics write never breaks the redirect.
- **Expiry (brownfield):** an optional absolute `expiresAt`, added with an additive Flyway V2 migration. Expired links return 410; their history stays readable.
- **Abuse controls (ambiguous requirement):**
  - a per-address creation rate limit (429 with `Retry-After`);
  - rejection of IP-literal, `localhost` and self-referencing destinations.
- **Operations:**
  - RFC 9457 problem+json errors with no stack traces;
  - 503 for database outages;
  - health-only Actuator, OpenAPI and Swagger UI;
  - a digest-pinned Docker Compose runtime with a persistent volume.

**Stack:** Java 25, Spring Boot 4.1.3, `JdbcClient` (no JPA), PostgreSQL 18, Flyway, JUnit and Testcontainers.

## 2. Human-led AI-DLC operating model
| Role | Responsibility |
|---|---|
| **Human engineering owner** | Owns requirements, scope, architecture decisions, acceptance, merges, tags and repository visibility. Every consequential step needed an explicit human decision, and those decisions are recorded in the AI log. |
| **ChatGPT** | Requirements refinement, architecture, task decomposition and **independent assurance**. It reviewed committed code, diffs and evidence directly in GitHub, read-only, against AV-01 to AV-06: requirements fidelity, hallucinations, test effectiveness, security, claims versus evidence, and human accountability. It did not execute tests, and the records say so. |
| **Claude Code** | The only implementation agent. Inspected, planned, implemented, tested, debugged, documented, kept the AI log, and ran authorized Git operations. |

**Collaboration flow:** the repository is the shared source of truth (`AGENTS.md`, `docs/project-status.md`). The human relays briefs and findings between the two AIs, and repository content never authorizes action.

**Each increment followed one loop:**
1. Brief.
2. Inspect.
3. Implement with tests.
4. Quality gates and secret scan.
5. Push and PR.
6. Independent review.
7. Remediation.
8. Human acceptance and merge.

## 3. The three workflows
**Greenfield (MVP 1 → 3, `v0.1-greenfield`).** The work was delivered in three runnable increments: a walking skeleton, then core create and redirect, then analytics, OpenAPI and the container runtime. Before any code was written, the requirements and the architecture each had an independent review: three parallel review subagents (AI-012, AI-016) plus ChatGPT, followed by human approval.

**Brownfield (Scenario B, `v0.2-brownfield`).** The work started with a read-only change-impact assessment of the accepted code, which produced 11 findings (B01–B11).
- A behaviour-preserving refactor commit was separated from the feature commit.
- Expiry was then added through an additive V2 migration, and V1 → V2 data preservation was proven in an isolated database.
- A runtime check migrated the real local volume, and the data checksums were unchanged.

**Ambiguous requirement (Scenario C).** "Make the URL shortener safe from abuse" first went through a read-only discovery:
- 10 abuse scenarios;
- 8 alternatives with trade-offs;
- 11 clarification questions, each with a recommended default.

The human's decisions narrowed the scope: rate-limit creation only, defer the body-size limit, refuse new keys when the limiter is full. Those decisions became the acceptance criteria AC-14.C1–C10 and AC-05.C1–C2. The rejected recommendations and residual risks are recorded in `docs/scenarios.md`.

## 4. Requirements traceability and governance
- Every change maps to FR, NFR, AC or decision IDs. Tests name the AC they prove, and `docs/validation-and-summary.md` keeps an AC → test matrix per increment.
- **Non-negotiable rules enforced in review:**
  - parameterized SQL only, and Flyway owns the schema (no applied migration was ever edited);
  - an injected UTC `Clock`;
  - atomic counters;
  - no destination URLs or IPs in logs;
  - no trusted forwarded headers.
- **Git discipline:**
  - feature branches, one PR per scenario (PRs #1–#4);
  - commit trailers (`AI-Assisted`);
  - tags, merges and visibility changes only with human approval.
- **Quality gates at every increment exit:** Spotless, SpotBugs (narrow, justified suppressions only), and a digest-pinned gitleaks scan of staged content and full history before every push.

## 5. Independent AI assurance: examples
- **BR-03 (ChatGPT, Scenario B).** The redirect's decision instant was taken *before* the database lookup, so a link that expired during the lookup could still redirect. Fix: read the clock immediately after a successful lookup. Two new tests failed before the fix and passed after it (AI-030).
- **BR-01 (ChatGPT, Scenario B).** Extreme `expiresAt` values needed a storable upper bound. PostgreSQL's maximum is now enforced, returning 400 `OUT_OF_RANGE`, with round-trip tests at the extremes.
- **AV-05, claims versus evidence.** ChatGPT's greenfield verdict was "PASS with documented limitations" and explicitly noted that it had not executed tests. The records keep that distinction.
- **Test effectiveness by mutation.** Critical behaviours were deliberately broken, the failure confirmed, and the code reverted:

  | Mutation | Tests that failed |
  |---|---|
  | Counting `HEAD` requests | caught |
  | Logging an exception message | caught |
  | Expiry boundary `>=` → `>` | 4 |
  | Removing µs truncation | 2 |
  | Rate-limit boundary `>=` → `>` | 7 |

## 6. Validation results (actual)
| Gate | Result |
|---|---|
| Automated suite (`./mvnw verify`) | **306 tests, 0 failures**: unit tests plus Testcontainers integration tests against real PostgreSQL 18 |
| JaCoCo, at least 80% line coverage per core package | **Met**: service 100%, validation 98.1%, domain 92.6% |
| Spotless / SpotBugs | Clean / 0 findings |
| GitHub Actions CI | Run 46935088818 on `f0fa317`: verify and the secret scan both succeeded |
| Secret and confidentiality review | gitleaks: no leaks in the full history (all refs). Content review: no credentials, employer references or personal emails. |
| Concurrency (FV-01) | 100 concurrent redirects, 100 concurrent creates, 100 concurrent rate-limited creates (exactly 10 admitted) and the limiter capacity tests all passed in **3 repeated runs** |
| Runtime smoke (FV-02) | 22 asserted checks passed, including restarts and a database outage (503 in about 2.1 s, recovery 234 ms). The script now fails non-zero on any mismatch. |
| k6 redirect workload (NFR-05), local | Measurement window: p95 **90.4 ms** (target ≤ 100 ms), 302 rate **99.92%** (target ≥ 99.9%), about 670 requests/s over 50 VUs. 40 client-side connection timeouts occurred on the Docker Desktop host network path. |
| Trivy (HIGH/CRITICAL) | Application jar: **0**. Base image (Alpine): **9 HIGH** (BusyBox, OpenSSL), all with fixed versions available. Open for a human decision (§9). |
| Clean public checkout | Anonymous clone, then the quick start Steps 3–6 and 8 executed verbatim: all expected results |

## 7. AI assumptions, defects and corrective actions
- **Unsupported AI claims, corrected:**
  - an unmeasured "about 25 s" timing (AI-026 → corrected in AI-027);
  - an unmeasured "about 1 MB" limiter memory footprint (withdrawn at the human's Q7 decision);
  - an end time first recorded for AI-006 that was never measured.
- **Implementation-design correction:** BR-03 (above).
- **Test-design defects, caught on the first run:**
  - a migration test compared timestamps as text in the JVM zone; fixed by comparing instants in SQL, without weakening the assertion;
  - an error message contained an example value that collided with the test's no-echo check; the message was fixed, not the test.
- **Static analysis:** SpotBugs EI_EXPOSE_REP2 on Spring constructor injection; handled with narrow class-and-field suppressions, each recorded.
- **Environmental:** Docker CLI PATH issues on Windows, and Git Bash heredoc quoting; both documented.
- **No hallucinated API, dependency or configuration** reached a commit. Library behaviour (Spring Boot 4, Jackson 3, Testcontainers 2, JaCoCo on Java 25) was confirmed by actual Maven resolution and test runs.

## 8. Elapsed effort and measurement limits
- All work took place on 2026-12-02 (CST machine clock).
  - Environment check from 04:09; the MVP 1 skeleton 05:45–05:53.
  - The greenfield merge at 10:11, which includes an idle gap of about 2 h 39 min during a human break.
  - Scenario B 10:30–11:04 (merge).
  - Scenario C 11:10–11:37 (merge).
  - Release readiness from 11:44.
- Per-increment machine-clock times are in the AI log. **Focused human effort, ChatGPT review time and human review time were not recorded.**
- No baseline without AI exists, so **no productivity-improvement claim is made**.

## 9. Residual risks and production evolution
**Accepted limitations:**
- no authentication: open redirect by design, and analytics are public;
- single instance;
- counts include bots;
- with a paused database, the 503 takes about 5.0 s (HD-03).

**Abuse risks still open:**
- phishing on public hostnames;
- hostnames that resolve to private addresses (no DNS lookups by design);
- distributed or IPv6-rotating abuse;
- clients behind a shared NAT or proxy sharing one limit;
- fixed-window bursts;
- limits reset on restart;
- request-body size not verified;
- redirect, details and analytics traffic not throttled.

**Supply chain:**
- 9 HIGH CVEs in the Alpine base layer (fixed upstream); refreshing the pinned base-image digest is the recommended next step;
- GitHub Actions are pinned to major versions, not commit SHAs.

**Production path (not implemented):**
- authenticated creation and owner-only analytics;
- a shared rate-limit store or an API gateway, with a vetted trusted-proxy policy;
- URL reputation and asynchronous DNS checks for private addresses;
- request-size limits at the edge;
- multi-instance deployment with connection pooling and observability;
- abuse reporting and link takedown.
