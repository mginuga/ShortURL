# URL Shortener — AI-assisted engineering execution plan
**Version 0.4 | Operating approach agreed; requirements, decisions and scenarios proposed for final approval**

**Changes from v0.3:** environment check moved first; planning and documentation trimmed to fit the timebox; ambiguous scenario changed to abuse prevention; brownfield scenario now includes a real refactor or fix found by inspection; key design decisions proposed up front; fast-to-set-up quality-gate tools named; practical sign-off and AI-logging approach for a single engineer; FR-14 daily counts promoted to mandatory.

## 1. Objective and constraints
Deliver a runnable URL shortener prototype with core APIs, analytics and reliability features, demonstrating engineer-led AI-assisted development, architectural judgment, iterative improvement and validation. The product is the deliverable, not an autonomous engineering orchestration tool. Start from scratch; establish a genuine working baseline and improve it. Demonstrate greenfield, brownfield and ambiguous-requirement scenarios, each with decomposition, execution and validation. Budget 4–6 hours of focused work; submit within 48 hours of receipt. Submit a public GitHub repository with reproducible running instructions and evidence of a successful run; hosted deployment is not required.

## 2. Operating model
| Participant | Responsibility |
|---|---|
| Human engineering owner | Owns scope, decisions, prioritization, approvals, code acceptance, validation and submission. |
| ChatGPT | Requirements, architecture, task decomposition, prompt preparation, independent review of shared diffs and evidence, engineering summary. |
| Claude Code | Only implementation agent: inspects the repository, proposes plans, implements, refactors, debugs, tests and maintains documentation. |
| IntelliJ IDEA | Local development, inspection, execution and debugging. |
| Git/GitHub | Version history, milestones, CI and submission. |

The human transfers context between ChatGPT and Claude Code; there is no automatic agent-to-agent communication. The repository is the source of truth. Independent review (ChatGPT) is targeted at consequential decisions and diffs, not routine edits. Context hand-offs between the two tools are noted briefly in the AI development log.

## 3. Scope

### Reference products (directional only)
Bitly, TinyURL, Rebrandly and Short.io show common patterns: shortening, custom aliases, analytics, expiration, link management, branded domains and QR codes. This is a short benchmark paragraph in `docs/requirements.md`, not a separate document or a feature-parity goal.

### Mandatory prototype requirements
| ID | Requirement | Acceptance intent |
|---|---|---|
| FR-01 | Create a shortened URL | A valid destination returns a usable short URL built from the configured base URL. |
| FR-02 | Redirect | An active short code returns `302` to the stored destination with `Cache-Control: no-store`. |
| FR-03 | Unique short codes | Concurrent creation never overwrites or duplicates an assigned code. |
| FR-04 | Persistence | Mappings survive application and database restarts with the retained volume. |
| FR-05 | URL validation | Reject malformed URLs, schemes other than HTTP/HTTPS, embedded credentials and over-length input. |
| FR-06 | Analytics: total | Total successful redirect responses per link (not unique visitors or confirmed visits). |
| FR-07 | Timestamps | Creation and last-access timestamps in UTC; last-access is null before the first redirect. |
| FR-08 | Optional expiration | Links may be created with or without an expiry; expired links return `410 Gone`. |
| FR-09 | Repeated destinations | Each create request produces a new, independent link (independent analytics and expiry). Documented and tested. |
| FR-10 | Errors | Consistent RFC 7807 Problem Details for invalid (`400`), unknown (`404`) and expired (`410`) links. |
| FR-11 | API documentation | OpenAPI spec and README examples let a reviewer exercise every endpoint. |
| FR-14 | Analytics: daily | Redirect counts per UTC day for each link. |

### Optional, only after mandatory scope and quality gates pass
| ID | Capability | Priority |
|---|---|---|
| FR-12 | Custom alias | High |
| FR-16 | Deactivate link | Medium |
| FR-15 | Edit destination | Medium |
| FR-13 | QR code generation | Low |
| FR-17 | Minimal web UI | Low |
| FR-18 | Bulk shortening | Low |

**Out of scope:** branded domains, multi-tenancy, geographic or device targeting, password-protected links, enterprise authentication, visitor tracking, campaign management, microservices, distributed caching, Kubernetes and cloud hosting. A public source repository does not mean deploying an unauthenticated public service; this limitation is documented.

## 4. Non-functional requirements and provisional targets
| ID | Area | Acceptance intent |
|---|---|---|
| NFR-01 | Reliability | Database unique constraint plus bounded retry (max 3) on code collision; no overwritten mappings. |
| NFR-02 | Durability | Mappings and analytics survive app and database container restarts with the retained volume. |
| NFR-03 | Security | HTTP/HTTPS only; validated host and input; short URLs built from configuration, never from request headers; no secrets in code or logs. |
| NFR-04 | Privacy | No IP addresses, user agents or other personal data stored; destination URLs not logged in full. |
| NFR-05 | Performance | Measure local p95 redirect latency with a documented k6 workload; provisional target ≤ 100 ms. |
| NFR-06 | Concurrency | 100 concurrent creations and concurrent redirects on one link: no lost mappings or counts. |
| NFR-07 | Maintainability | API, business logic and persistence separated; no business logic in controllers. |
| NFR-08 | Testability | Unit, integration, negative, boundary and concurrency tests; 80%+ line coverage on core logic packages. |
| NFR-09 | Observability | Health endpoint, sanitized structured logs, a metric for failed analytics updates. |
| NFR-10 | Scalability | Stateless app instances and indexed lookup; database bottleneck explained, not solved. |
| NFR-11 | Portability | A clean checkout starts with documented commands. |
| NFR-12 | Safe change | Versioned Flyway migrations; regression test proving baseline data still works after migration. |
| NFR-13 | Quality | Formatting, static analysis, dependency and secret scanning; no unresolved critical findings. |
| NFR-14 | Abuse | Addressed in scenario C. |

Targets are proposals, not employer mandates or achieved results. Define workload, hardware, concurrency, sample size and method before measuring. Report actual results and gaps; never fabricate evidence. HTTP/HTTPS validation alone does not prevent phishing. No destination fetching is performed.

## 5. Architecture and design decisions (proposed for approval)
Modular monolith: API client → REST controllers and validation → creation, redirect and analytics services → repositories → PostgreSQL. Cross-cutting: Problem Details error handling, health, sanitized logging, injectable `Clock`.

**Stack:** Java 21, Spring Boot, Spring Data JPA, PostgreSQL, Flyway, Maven wrapper, JUnit 5, Testcontainers, Spring Boot Actuator, springdoc-openapi, Docker Compose, GitHub Actions.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/urls` | Create a short link |
| GET | `/r/{shortCode}` | Redirect (302) |
| GET | `/api/v1/urls/{shortCode}` | Link details and totals |
| GET | `/api/v1/urls/{shortCode}/analytics` | Total and daily redirect counts |
| GET | `/actuator/health` | Health |

| Decision | Proposed choice | Rationale |
|---|---|---|
| Short-code generation | Random Base62, 7 characters, secure random source; unique index; up to 3 retries on collision | Non-guessable, no coordination; collisions rare and handled |
| Redirect status | `302` + `Cache-Control: no-store` | Every click is counted and expiry is honored; `301` would be cached |
| Unknown vs expired | `404` unknown, `410` expired | Clear, testable distinction |
| Error contract | RFC 7807 via Spring `ProblemDetail` | Standard and consistent with little code |
| Click counting | One atomic `UPDATE … SET total = total + 1, last_accessed_at = …` plus a daily-count upsert in the redirect transaction | Correct under concurrency; latency trade-off documented |
| Analytics write failure | Still redirect; log and increment a failure metric | Redirect availability outweighs one lost count |
| Time | UTC everywhere; injectable `Clock` | Deterministic expiry boundary tests |
| Base URL | Configuration property | Prevents host-header injection |
| Repeated destinations | New independent link per request | Independent analytics and expiry; simplest |
| Transactions | Creation retry outside the failed transaction; one transaction per attempt | Avoids reusing a rolled-back transaction |

High-impact decisions are not changed silently. Distributed production readiness is not claimed.

## 6. Three engineering scenarios

### A. Greenfield — working baseline (`v0.1-greenfield`)
**Intent:** create compact shareable links that redirect reliably.
**Decomposition:** approve API, data model and code strategy → scaffold app, Docker Compose and first migration → creation, validation, redirect and errors → total and daily analytics → unit and integration tests → smoke test → PR review and tag.
**Validation:** tests green in CI; smoke test from a clean start; persisted mappings after restart.
**Evidence:** task list, prompt cards, AI log entries, working APIs, test results, tagged commit. Do not plant defects or weaken security to create later improvements.

### B. Brownfield — inspect, fix and extend (`v0.2-brownfield`)
**Intent:** improve the existing baseline's reliability and lifecycle management.
**Decomposition:**
1. **Inspect first.** Claude Code reviews v0.1 modules, API contracts, schema, data flows and tests, and lists real findings (for example lost counts under concurrency, transaction scope, duplicated error handling, missing boundary tests). The human prioritizes them.
2. **Impact analysis** for each approved change: affected modules, endpoints, schema, data flows and tests.
3. **Fix or refactor at least one genuine finding**, with a regression test that fails before and passes after.
4. **Extend:** add expiration (FR-08) through a versioned migration that preserves existing links.
5. **Validate:** regression test on baseline data after migration; concurrent creation and counting; expiry boundaries; restart persistence.

**Evidence:** findings list, impact analysis, before/after behavior, migration results, review notes, test output, tagged commit. No unrelated refactoring.

### C. Ambiguous — "Make the service safe from abuse" (`v0.3-abuse-controls`)
**Intent:** a deliberately vague request: abuse of what, by whom, at what cost to legitimate users?
**Decomposition:**
1. **Clarify:** list the questions you would ask a product owner, then the assumptions made.
2. **Threat list:** mass link creation, links to internal or private-network hosts (localhost, private IP ranges, link-local, metadata endpoints), shortening the service's own URLs (redirect loops), over-long input, enumeration of codes, phishing destinations.
3. **Alternatives:** per-client rate limiting (in-memory vs database vs gateway), blocklists vs allowlists, external reputation services (out of scope), authentication (out of scope).
4. **Decision:** normalized into acceptance criteria, for example creation rate limit per client with `429` and `Retry-After`; reject private, loopback and link-local literal hosts; reject self-referencing links; length limits; documented phishing limitation.
5. **Implement and test:** negative tests for each rule; rate-limit tests with the injectable `Clock`.

**Evidence:** clarifying questions, assumptions, alternatives, decision rationale, tests, documented residual risks, tagged commit. Note: DNS-based checks are not performed because the service never fetches destinations; this limitation is stated.

## 7. Timeboxed execution
| Phase | Minutes | Exit outcome |
|---|---:|---|
| 0. Environment check | 10 | JDK 21, Docker, Testcontainers, `./mvnw`, Git and GitHub access verified |
| 1. Requirements and decisions | 25 | Approved requirements, acceptance criteria and design decisions |
| 2. Repository and AI setup | 20 | Repo, `AGENTS.md`/`CLAUDE.md`, Claude Code permissions, CI skeleton, PR template |
| 3. Scenario A: greenfield | 70 | Runnable baseline, tests, `v0.1-greenfield` |
| 4. Scenario B: brownfield | 65 | Findings, fix, expiry, migration evidence, `v0.2-brownfield` |
| 5. Scenario C: ambiguous | 35 | Decision record, controls and tests, `v0.3-abuse-controls` |
| 6. Quality validation | 40 | Actual scan, coverage, concurrency and k6 results |
| 7. Documentation and submission | 40 | Clean-clone run, README, summary, `v1.0-submission`, public link verified |
| Core execution | 305 | About 5 hours |
| Contingency | 55 | Troubleshooting or optional features |
| Total | 360 | 6 hours |

Drop optional features first, then simplify infrastructure. Preserve the three scenarios, a runnable product and honest validation. Track actual time; do not claim productivity gains without a credible baseline.

## 8. AI-assisted workflow and approval gates
**Significant tasks:** human + ChatGPT define intent and acceptance criteria → ChatGPT prepares the prompt card → Claude Code inspects context and proposes plan, impact and risks → human approves high-impact items → Claude Code implements scoped code and tests → human (and ChatGPT for consequential diffs) reviews the diff and actual evidence → human accepts, logs and commits.

**Stop for approval:** architecture, API or schema changes; security controls; new dependencies; destructive commands; scope expansion; pushing or publishing.

**Prompt card template**
```
Role / objective:
Repository context (files, current behavior):
Requirements and constraints:
In scope / out of scope:
Acceptance criteria:
Expected artifacts and validation commands:
Approval gates:
First inspect the repository and propose a scoped plan, impacted components,
alternatives and risks. Wait for approval on high-impact decisions. After
approval, implement, run validation and report actual results and limitations.
```

**Traceability, practical for one engineer**
- **One pull request per scenario**, with a review checklist in the description (scope, tests, security, data/schema impact, AI disposition). The completed checklist is the sign-off evidence; GitHub does not allow approving your own PR, so this is stated openly.
- **AI development log** (`docs/ai-development-log.md`), updated at each checkpoint: task ID, tool, prompt or sanitized summary, proposed output, disposition (accepted / edited / rejected), rationale, files and commit, validation evidence. Claude Code may draft entries; the human writes disposition and rationale.
- **Commit trailers** on AI-assisted commits: `AI-Assisted: generated | edited | reviewed`.
- Record real disagreements, corrections and rejections. Never fabricate prompts, reviews, sign-offs or results.

**Secure AI usage:** no secrets, credentials, customer data or confidential material in prompts. Claude Code permissions deny reading `.env` files and secrets. Do not commit the original assignment, email, employer name or raw transcripts; use sanitized, independently written requirements. Inspect diffs and Git history for secrets before making the repository public. Verify every AI-suggested dependency before adding it.

## 9. Quality gates and risk controls
| Gate | Tooling | Required evidence |
|---|---|---|
| QG-01 Design | Docs review | Approved requirements, decisions and risk list |
| QG-02 Build and code quality | `./mvnw verify`, Spotless (google-java-format), SpotBugs or Error Prone | Clean build, formatting and static-analysis results |
| QG-03 Functional correctness | JUnit 5, Testcontainers, JaCoCo | Unit, integration, regression, negative and boundary tests; 80%+ on core packages; all scenarios evidenced |
| QG-04 Security, reliability, performance | Trivy (dependencies), gitleaks (secrets), concurrency tests, k6 in Docker | Scan results with dispositions; concurrency results; measured p95 and workload |
| QG-05 Release | Clean clone, smoke script, CI badge | Documented startup works; persistence verified; human acceptance; public link checked |

CI (GitHub Actions) runs build, formatting check, static analysis, tests with coverage, Trivy and gitleaks on every push and PR.

**Risk controls:** unique constraint and bounded retry; atomic count updates; expiry check on redirect with `no-store`; Flyway migrations with baseline regression test; input validation and abuse controls with documented phishing limits; sanitized logging; dependency verification; human review of AI changes. **Documented limitations:** single database (availability and throughput limit), synchronous analytics on the redirect path, in-memory rate limiting per instance, no authentication, no production abuse controls. Report skipped or failed checks with reasons; never imply a pass.

## 10. Repository and deliverables
```
README.md                      reviewer entry point
AGENTS.md                      shared engineering rules (single source)
CLAUDE.md                      imports @AGENTS.md plus Claude-specific notes
pom.xml, mvnw                  Maven wrapper
Dockerfile, compose.yaml
.github/workflows/ci.yml
.github/pull_request_template.md
scripts/smoke.sh               end-to-end smoke test
perf/redirect.js               k6 workload
src/main/..., src/test/...
docs/requirements.md           requirements, benchmark paragraph, assumptions, decisions
docs/architecture.md           components, control flow, data model, key decisions
docs/scenarios.md              A, B, C: decomposition, execution, validation
docs/ai-development-log.md     traceable AI contributions and dispositions
docs/validation-and-summary.md test, scan and performance results; risks; trade-offs; limitations; engineering summary
```

**README contents:** overview, architecture summary, prerequisites, start/stop commands, sample `curl` calls, how to run tests and the smoke script, a **"Verified run"** section with the actual commands and output, CI badge, links to scenarios and evidence, limitations.

**Git milestones:** initial setup → `v0.1-greenfield` → `v0.2-brownfield` → `v0.3-abuse-controls` → `v1.0-submission`. Tag only verified milestones.

## 11. Definition of done
- [ ] Shortening, redirect, persistence, total and daily analytics, and expiration work.
- [ ] Every requirement and acceptance criterion maps to an actual test.
- [ ] Three scenarios show decomposition, execution and validation, each in its own PR.
- [ ] Architecture, API, schema and decisions documented.
- [ ] AI contributions and human dispositions traceable in the log and commit trailers.
- [ ] Build, formatting, static analysis, tests with coverage, Trivy, gitleaks and k6 results recorded.
- [ ] Concurrency, restart and post-migration baseline data validated.
- [ ] Limitations, risks and unmet targets disclosed.
- [ ] Clean clone starts with README commands; "Verified run" section filled with real output.
- [ ] Repository and history checked for secrets, employer references and confidential material.
- [ ] Engineering summary complete; public GitHub link verified by the human owner.

## 12. Immediate handoff to Claude Code
Planning approach agreed; requirements and design decisions in this plan are proposed for final approval. No implementation or validation has been done.

**First instruction to Claude Code:** read this plan. Run the Phase 0 environment check and report actual results (JDK, Docker, Testcontainers readiness, Maven wrapper, Git). Review the plan for feasibility within the timebox, flag contradictions or missing decisions, and propose any refinements to requirements, acceptance criteria and design decisions. Do not generate application code yet. Return recommendations for human review and wait for explicit approval before implementation. Keep changes small and do not expand scope.
