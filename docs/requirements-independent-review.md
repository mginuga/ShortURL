# Phase 1.2 — Independent requirements review and MVP prioritization

**Status: FOR HUMAN APPROVAL.** Review only; nothing here is approved, implemented or validated.
**Brief:** `docs/Phase_1_Independent_Requirements_Review.md`. **Baseline:** plan v0.4 (unchanged), with Java 25 as the approved deviation. Phase 1.1 functional scope was approved, per the human owner's statement in the brief; no separate approval record exists in the repository.

## 0. How the review was run (actual execution)

| Item | Fact |
|---|---|
| Mechanism | Claude Code launched **three subagents in parallel** (type `Plan`, which has read-only tools: it cannot write or edit). Each got the same base context and a role-specific lens copied from the brief. None saw the others' output; Claude Code consolidated only after all three had finished. |
| Inputs given to each | The brief, plan v0.4, `environment-check.md`, `ai-development-log.md`. Told **not** to read `docs/requirements.md` (Claude Code's earlier draft) so their view stayed independent. |
| Timing (machine clock, 2026-12-02 CST) | Launched about 04:57:30. Agent 1 took 71.5 s, Agent 3 93.5 s, Agent 2 98.2 s (durations reported by the harness). All finished before 04:59:49. |
| Tool use | 4 read-only tool calls each. No files changed by any agent. |
| **Independence limitation** | The AI log they read contains entry AI-010, which summarizes Claude Code's draft positions (separate analytics transaction, 3 attempts then 503, `410` only on redirect, `HEAD` not counted, in-memory rate-limit keys). Agent 2 cites "AI-010 contradictions". So **agreement on those specific points is not fully independent evidence.** Points not mentioned in AI-010 (FR-14 placement, NFR priorities, Hikari timeout, the `last_accessed_at` race, logging and actuator controls, k6 details) were reached independently. All three agents and the consolidator are the same underlying model (Claude), so they share blind spots. These are independent passes with different lenses, not independent people. |
| Sanitized prompts | Each prompt said: you are Agent N (role); read-only; read these four files, not `requirements.md`; budget facts (4–6 h, Phase 0 overrun); the role's evaluation lens from the brief (Agent 2 also asked to challenge moving FR-08 and FR-14 to brownfield; Agent 3 asked which controls must not be deferred); required output sections; use H/M/L; label estimates as estimates. |

## 1. Executive recommendation

1. **Accept the brief's MVP strategy with one change: keep FR-14 (daily analytics) in greenfield.** All three agents disagree with moving it, independently and for the same reason. It shares the redirect write path with FR-06. Adding it later means designing the analytics transaction twice and leaves links created before the migration with totals but no daily rows, so sum(daily) = total can never hold for them. Plan v0.4 §6A already has it in greenfield.
2. **Keep FR-08 (expiry) in brownfield.** All agree. A nullable `expires_at` added by a V2 migration over existing data is a real brownfield change and matches plan §6B step 4 and NFR-12.
3. **Resolve the §5 transaction contradiction before coding.** Analytics must run in its own transaction on a separate bean, with failures caught and counted. All agree; partly prompted by AI-010, as noted in §0.
4. **Build controls in on day one rather than deferring them.** Strict URL validation (including CR/LF and control characters), base URL from config with forwarded headers ignored, sanitized logging, only the health actuator exposed, a bounded DB connection timeout, Flyway from V1, a `Clock` seam and a code-generator seam, Testcontainers PostgreSQL, and secret scanning before the first public push.
5. **No optional FRs.** Contingency is effectively used up; all agents estimate about 345–375 minutes of remaining work against 360 planned, and Phase 0 already overran. Split NFR-13 so that Spotless on JDK 25 cannot block the v0.1 tag.

## 2. Individual agent findings

### Agent 1 — Product Owner / Business Value
- Keep FR-14 in greenfield. Moving it "is not real brownfield substance" and creates a data-consistency problem. Proposes making FR-14 a **pre-agreed fallback item**: if greenfield runs more than about 15 min over, move it to brownfield deliberately and document it.
- Brownfield is credible because of the inspect → impact → regression-first story, not the number of features. If inspection finds no material defect, accept a smaller honest finding and **never plant one**.
- Scenario C should not take credit for FR-05 validation that already exists. Focus it on rate limits, host rules, self-reference and phishing documentation.
- Conflict: "analytics failure must not block redirect" vs NFR-06 "no lost counts". Reword as "no lost counts when the DB is healthy; losses visible through a metric".
- Priority changes: NFR-12 P0 from brownfield onward; NFR-14 P0 for the final submission (not P1); **EPR-02 P0** (timestamps are cheap now and impossible to reconstruct later); NFR-13 split.
- Optional: drop all. If anything, FR-16 framed as an abuse takedown in scenario C.

### Agent 2 — Principal Solution Architect
- Agrees FR-08 goes to brownfield; disagrees with moving FR-14 (shared write path, unrecoverable daily history).
- **Transactions:** a failed statement in PostgreSQL aborts the whole transaction (`25P02`), so catching the exception inside it does not help. Use a separate `AnalyticsRecorder` bean (Spring proxies ignore calls within the same class) with `REQUIRES_NEW`, running both statements (atomic `UPDATE` plus `INSERT … ON CONFLICT DO UPDATE`). The caller catches the failure, increments a counter and still redirects. Total and daily commit together, so sum(daily) = total.
- Never use JPA read-modify-write for counters (lost updates). Use native `@Modifying` queries.
- **Code allocation:** `INSERT … ON CONFLICT (short_code) DO NOTHING RETURNING id`, up to 3 attempts. No exceptions and no poisoned persistence context.
- **503 kept narrow:** connection and resource failures plus collision exhaustion only; other errors → 500. Hikari `connection-timeout` about 2–3 s.
- Compute the UTC date in Java from `Clock`, not with `CURRENT_DATE`.
- Do **not** add `expires_at` to V1 "for later", because that turns the brownfield migration into theatre.
- Priority changes: **NFR-07 → P0** (cheap now, costly to retrofit); NFR-08 split; NFR-13 P1 gate for v0.1 and P0 for v1.0.
- Scenario C: hand-rolled fixed-window limiter (avoids the Bucket4j dependency); block literal IP hosts including decimal/hex IPv4 forms; **never call `InetAddress.getByName` on a hostname** (it does a DNS lookup).
- Proposed V1/V2 schema with `CHECK` constraints (§10).

### Agent 3 — Quality, Reliability and Security
- Keep FR-14 in greenfield; otherwise the brownfield regression test must be weakened.
- **Controls that must not be deferred:** listed in Executive recommendation item 4, plus the code-generator seam and the separate analytics transaction with a failure counter.
- The 503 behaviour is **not measurable as written.** It needs a generator seam (collision), a bounded connection timeout, and a time limit in the acceptance criterion (for example, a response in under 5 s).
- **New race:** concurrent `last_accessed_at = :now` writes can move the value backwards. Use `GREATEST(last_accessed_at, :now)`.
- Concurrency tests must assert **failure counter = 0**; otherwise the tolerated-failure rule could hide lost counts.
- Privacy: log the code and destination host only; turn off Hibernate SQL and bind-parameter logging; verify with an `OutputCaptureExtension` test using a sentinel path.
- `server.forward-headers-strategy=none`; test that a spoofed `Host` or `X-Forwarded-Host` does not change `shortUrl`.
- The k6 workload is under-specified (§9).
- FR-15, FR-16 and FR-18 are **unsafe without authentication** (link swapping, takedown by anyone, mass abuse), so drop them.
- Priority changes: NFR-08 split; NFR-09 failure metric P0; NFR-13 split (gitleaks P0; Spotless and SpotBugs P1).

## 3. FR matrix (consolidated)
H/M/L are qualitative judgements, not measurements. Where the agents differ, the consolidated value is the majority, with the dissent noted.

| ID | Value | Effort | Risk | Priority | Phase | Acceptance criteria (consolidated) |
|---|---|---|---|---|---|---|
| FR-01 Create | H | L | L–M | P0 | Greenfield | `201` + `Location`; `shortUrl` = configured base + `/r/` + 7-char Base62 code; a spoofed `Host`/`X-Forwarded-Host` has no effect |
| FR-02 Redirect | H | L | L–H¹ | P0 | Greenfield | `302`, `Location` = stored URL, `Cache-Control: no-store`; malformed or unknown code → `404` without a DB lookup for malformed codes |
| FR-03 Unique codes | H | M | M–H | P0 | Greenfield | 100 concurrent creates → 100 distinct rows; a forced collision (generator seam) → retry; 3 attempts exhausted → `503`, existing row unchanged |
| FR-04 Persistence | H | L | L–M | P0 | Greenfield | Links and counts survive app and DB container restarts on the named volume (smoke script with recorded output; not automated) |
| FR-05 Validation | H | L–M | M–H | P0 | Greenfield (C adds host rules) | Parameterized tests: non-http(s) schemes (`javascript:`, `data:`, `file:`), missing host, userinfo, CR/LF and control characters, 2,048 accepted / 2,049 rejected → `400` |
| FR-06 Total | H | L–M | M | P0 | Greenfield | 100 concurrent redirects → all `302`, total = 100, **failure counter = 0**; `404`/`410`/`HEAD` not counted |
| FR-07 Timestamps | M | L | L | P0 | Greenfield | `createdAt` in UTC from `Clock`; `lastAccessedAt` null until the first counted redirect; never moves backwards (`GREATEST`) |
| FR-08 Expiry | M–H | M | M | P0 (final) | **Brownfield (V2)** | Expiry at or before creation → `400`; `now ≥ expiresAt` → `410`, not counted; V1 rows never expire and still redirect after V2 |
| FR-09 Repeated destinations | M | L | L | P0 | Greenfield | Same URL twice → two codes with independent counts |
| FR-10 Errors | M–H | L | L | P0 | Greenfield (`410` in brownfield) | `400`/`404`/`503` (+`410`) as `application/problem+json` with `type`, `title`, `status`; no stack traces |
| FR-11 API docs | M–H | L | L | P0 | Greenfield, extended in brownfield | `/v3/api-docs` and Swagger UI list every endpoint; README `curl` examples run in the smoke script |
| FR-14 Daily | M–H | L (if designed in) | L–M | P0 | **Greenfield** (all 3 agents; against the brief) | Counts split at the UTC midnight boundary (fixed `Clock`); sum(daily) = total; concurrent test: today's count = 100 |
| FR-12 Alias | M–H | M | M | Optional | Not planned | Only if time is left after v1.0 gates |
| FR-13 QR | L | L | L | Optional | Not planned | — |
| FR-15 Edit | L–M | M | **H**² | Drop | Not planned | Link-swap phishing without authentication |
| FR-16 Deactivate | M | L | L–H³ | Drop (A1: P2) | Not planned | **Agents disagree** (§8) |
| FR-17 UI | L | M | L–M | Optional | Not planned | Adds XSS/CSRF surface |
| FR-18 Bulk | L | M | M | Drop | Not planned | Multiplies abuse; needs rate limits first |

¹ Agent 3 rates the redirect H risk (open redirect, header injection); Agents 1 and 2 rate it L. ² Agents 2 and 3. ³ Agent 3: anyone could deactivate any link without authentication.

## 4. NFR and EPR matrix (consolidated)

| ID | Value | Effort | Risk | Brief | Consolidated priority | MVP minimum (v0.1) | Final acceptance (v1.0) |
|---|---|---|---|---|---|---|---|
| NFR-01 Reliability | H | L | M–H | P0 | **P0** (all agree) | Unique index; up to 3 attempts; generator seam | Collision and exhaustion tests → `503` |
| NFR-02 Durability | H | L | L–M | P0 | **P0** | Named volume | Restart smoke evidence |
| NFR-03 Security | H | L–M | M–H | P0 | **P0** | FR-05 rules; config base URL; forwarded headers off; health-only actuator | Plus scenario C host rules; gitleaks clean |
| NFR-04 Privacy | H | L | L–M | P0 | **P0** | No IP/UA columns; log code + host only; SQL logging off | Log-capture test passes |
| NFR-05 Performance | M | M | L–M | P1 | **P1** | — | k6 thresholds reported as measured; 100 ms is a **target, not a gate** |
| NFR-06 Concurrency | H | M | M–H | P0 | **P0** | 100-thread create and redirect tests on PostgreSQL | Counts exact and failure counter = 0 |
| NFR-07 Maintainability | M–H | L | L | P1 | **P1** (A2: P0) | Controller → service → repository layering | Review checklist |
| NFR-08 Testability | H | M | L–M | P1 | **Split:** tests P0; 80% threshold P1 | Tests for every acceptance criterion; JaCoCo report | `jacoco:check` ≥80% on named packages (Phase 6) |
| NFR-09 Observability | M | L | L–M | P1 | **Split:** health + failure counter P0; the rest P1 | Health (with DB) + analytics-failure counter | Structured, sanitized logs |
| NFR-10 Scalability | L | L | L | P2 | **P2** (all agree) | Stateless app | Bottleneck explained (single DB; row lock serializes hot links) |
| NFR-11 Portability | H | L | M | P0 | **P0** | Compose + `mvnw` | Clean-clone run recorded |
| NFR-12 Safe change | H | L–M | L–M | P0 | **P0** (A1: from brownfield on) | Flyway V1, `ddl-auto=validate` | V1-data → V2 regression test |
| NFR-13 Quality | H | M | **H** (JDK 25 tooling) | P0 | **Split:** gitleaks P0 before the first push; Spotless/SpotBugs/Trivy P1 for v0.1, mandatory for v1.0 | gitleaks + `.gitignore` | All tools run, findings dispositioned; Spotless failure documented after a 15-min timebox |
| NFR-14 Abuse | M–H | M | M | P1 | **P1 for MVP; P0 for the final submission** (A1) | — | Scenario C tests |
| EPR-01 AI traceability | H | L | L–M | — | **P0** | Log entry per significant task | Human dispositions filled in |
| EPR-02 Efficiency evidence | M | L | L | — | **P0 for capturing timestamps** (A1); P1 for analysis (A3) | Start and end times per phase | Actual effort reported; no productivity percentages |

## 5. Recommended MVP scope (v0.1-greenfield)
FR-01–07, FR-09, FR-10 (`400`/`404`/`503`), FR-11, **FR-14**, together with these foundations:
- an injectable `Clock` and a `ShortCodeGenerator` seam
- `app.base-url`, with `forward-headers-strategy=none`
- Flyway V1 (`ddl-auto=validate`)
- a separate `AnalyticsRecorder` transaction with a failure counter
- ProblemDetail error handling, with `503` mapped narrowly and the Hikari connection timeout set to about 2–3 s
- health as the only exposed actuator endpoint, with sanitized logs
- Testcontainers PostgreSQL 18 integration tests, including the 100-thread concurrency tests
- a smoke script that includes a restart
- gitleaks before the first push; SpotBugs and Spotless attempted but not blocking v0.1

## 6. Recommended brownfield scope (v0.2-brownfield)
1. Inspection of v0.1: a findings list, which the human prioritizes. **The fix must be a genuine finding; no planted defects** (plan §6A).
2. Impact analysis, then the fix with a regression test that fails before and passes after.
3. FR-08 via V2 migration: nullable `expires_at`, `CHECK (expires_at IS NULL OR expires_at > created_at)`, no backfill; `410` ProblemDetail; boundary tests with `Clock`.
4. Post-migration test: V1 rows still redirect and keep their totals and daily counts.
5. Extend FR-10 (`410`) and FR-11 (the `expiresAt` field and `410` documented).

## 7. Recommended ambiguous-requirement scope (v0.3-abuse-controls)
Clarifying questions and assumptions, alternatives, and the decision, followed by:
- an in-memory fixed-window rate limit on `POST`, keyed by remote address only (`X-Forwarded-For` ignored), returning `429` + `Retry-After`, tested with `Clock`; no new dependency
- rejection of literal loopback, private, link-local and metadata IP hosts (including decimal and hex IPv4 forms), with **no DNS resolution**
- rejection of self-referencing links
- negative tests for each rule
- documented residual risks: phishing, DNS-named internal hosts, limits that apply per instance only

## 8. Agreement and disagreement matrix

| Topic | Agent 1 (PO) | Agent 2 (Architect) | Agent 3 (Quality) | Consolidated |
|---|---|---|---|---|
| FR-14 in greenfield (against the brief) | Yes, with fallback | Yes | Yes | **Agree (3/3)**; consider A1's fallback |
| FR-08 in brownfield | Yes | Yes | Yes | **Agree (3/3)** |
| Separate analytics transaction + failure counter | Yes | Yes (separate bean) | Yes | Agree (3/3)*; partly prompted by AI-010 |
| `503` on collision exhaustion | Yes | Yes | Yes | Agree*; DB-unavailable `503` + Hikari timeout from A2 and A3 independently |
| No optional FRs | Yes (FR-16 maybe) | Yes | Yes (drop 15/16/18 as unsafe) | **Agree on none planned** |
| FR-16 deactivate | P2 candidate as a scenario C takedown | P3, not planned | Drop: unsafe without authentication | **Disagree**; human decides |
| NFR-07 priority | P1 | **P0** | P1 | P1 (majority) |
| NFR-12 priority | P0 from brownfield | P0 | P0 | P0 |
| NFR-13 | Split (SpotBugs P0) | Split (all but gitleaks P1 for v0.1) | Split (SpotBugs P1) | **Agree on splitting**; disagree on SpotBugs: P1 (majority) |
| NFR-14 | **P0 final** | P1 | P1 | P1 for MVP, P0 for final |
| EPR-02 | **P0** | — | P1 | P0 for timestamps only |
| Coverage packages | Unspecified | `service`, `domain` | `service`, `domain`, `validation` | `service`, `domain`, `validation` |
| `503` DB-down test | — | Mocked repository; container-stop optional | Stop the Testcontainers DB; < 5 s | Mocked test required; container-stop optional |
| `last_accessed_at` race (`GREATEST`) | — | Skip the update on failure | Found the race | Adopt both |
| Code allocation | — | `INSERT … ON CONFLICT DO NOTHING` | Generator seam | Compatible: adopt both |
| Phase 3 estimate (plan 70 min) | 80–90 | 90–100 | 85–95 | 85–100 |

\* Not independent of AI-010 (see §0).

## 9. Gaps, ambiguities and conflicting acceptance criteria
1. **Plan §5 conflict:** counting "in the redirect transaction" vs "analytics failure still redirects" → separate transaction (§1 item 3).
2. **NFR-06 "no lost counts" vs tolerated analytics failure** → "no lost counts while the DB is healthy; losses are counted by a metric"; concurrency tests assert the failure counter = 0.
3. **Retry count:** "max 3" could mean 3 attempts or 3 retries → **3 attempts in total**.
4. **The `503` criterion is not measurable:** it needs a generator seam, Hikari timeout of about 2–3 s, and a response in under 5 s. Should a `Retry-After` header be sent? Undecided.
5. **`503` vs `500` split:** connection and resource failures → `503`; anything else → `500`.
6. **Which endpoints return `410`?** → redirect only; details and analytics return `200` with a `status` field (the brief's "retain expired mappings and historical analytics" supports this).
7. **Expiry boundary and format:** `now ≥ expiresAt` means expired. ISO-8601 with a **required offset**. Absolute instant vs TTL, and a maximum horizon, are undecided (A1).
8. **FR-06 wording:** "successful redirect responses" (plan) vs "recorded successful redirect decisions" (brief) → adopt the brief's. The count is recorded before the response is sent.
9. **`HEAD`, `404` and `410` are not counted.** Bots and link-preview requests inflate counts; document this.
10. **`lastAccessedAt`:** monotonic (`GREATEST`); not updated if the analytics write fails.
11. **URL details:** does the 2,048 limit count characters or bytes, and apply before or after normalization? IDN handling (store `toASCIIString`?) and trimming are undecided. Are codes case-sensitive? (Base62 implies yes.)
12. **Daily analytics response:** ascending dates, days with no redirects left out, no range parameters. Not yet stated in the brief.
13. **k6 workload is under-specified:** it needs a closed model with no think time; `redirects: 0`; warm-up as a separate scenario (`startTime`); tagged thresholds (`p(95)<100`, `checks>0.999`); a documented network path (k6 container → host over WSL 2); and the Hikari pool size (50 virtual users share about 10 connections, with 2 writes per redirect). Label results as provisional local measurements.
14. **Coverage scope:** name the JaCoCo `includes` packages.
15. **Public data exposure:** analytics are readable by anyone who knows the code (no authentication); document this.
16. **Self-reference rule:** aliases such as `localhost` vs `127.0.0.1` vs the configured host need a decision (scenario C).
17. **"Extend FR-11" in brownfield:** it most likely means documenting the new field and `410`; confirm.
18. **Phase 1.1 approval** is not recorded in the repository; please confirm which document is the approved functional scope.

## 10. Proposed changes from v0.4 and rationale (proposals only; the plan file is not modified)

| # | Change | Rationale |
|---|---|---|
| 1 | Java 25 instead of 21 | Already approved (Phase 0) |
| 2 | FR-08 delivered in brownfield (already implied by §6B); FR-14 **stays** in greenfield, against the brief | Shared write path; data-consistency problem if added later |
| 3 | Analytics in a separate transaction; total and daily recorded atomically together | Resolves the §5 conflict on PostgreSQL |
| 4 | Retry = 3 attempts; `503` on exhaustion and DB unavailability; others `500`; Hikari timeout about 2–3 s | Makes NFR-01 and the brief's `503` testable |
| 5 | Code allocation with `INSERT … ON CONFLICT DO NOTHING RETURNING id` (implements §5 "retry outside the failed transaction" without exceptions) | Simpler and safer than catching constraint exceptions in JPA |
| 6 | `last_accessed_at = GREATEST(...)`; UTC date computed from `Clock` in Java | Concurrency and deterministic boundaries |
| 7 | V1: `short_link` + `link_daily_stat`; V2: `expires_at` + `CHECK`; no V3 | Genuine migration; no "for later" columns |
| 8 | Day-one controls (§1 item 4) | Public repo; retrofitting costs more |
| 9 | NFR-13 split; NFR-08 split; NFR-09 failure counter P0; NFR-14 P0 for final; EPR-02 timestamps P0 | Protects the schedule without losing gates |
| 10 | Concurrency target raised from my draft's 50 to **100** concurrent redirects (the brief's figure) | Brief; agents agree it is measurable |
| 11 | k6 thresholds are a reported target, not a release gate; workload specified as in §9.13 | Honest measurement on Windows/WSL 2 |
| 12 | No optional FRs; FR-15, FR-16 and FR-18 dropped as unsafe without authentication (FR-16 disputed) | Budget and security |
| 13 | Scenario C: hand-rolled limiter, no DNS, literal-IP rules | No new dependency; no DNS lookups (which would be SSRF-adjacent) |

**Compared with Claude Code's earlier draft (`docs/requirements.md`):** the reviews agree with its D-15/16/17/18/20/21/24, with the independence caveat in §0. They add:
- the Hikari timeout and the `503`/`500` split
- `GREATEST` for `lastAccessedAt`
- CR/LF validation
- forwarded headers disabled and health-only actuator
- `ON CONFLICT DO NOTHING` code allocation
- the separate-bean requirement for the analytics transaction
- `CHECK` constraints
- the k6 workload detail
- the security-based exclusion of FR-15/16/18

They change the draft's 50 concurrent redirects to 100. The draft should be updated only after approval.

## 11. Revised phase time estimates (subjective estimates, not measurements)

| Phase | Plan (min) | A1 | A2 | A3 | Consolidated |
|---|---:|---|---|---|---|
| 0 Environment | 10 | — | 25+ (actual, approximately) | — | **25+ (actual, approximately)** |
| 1 Requirements | 25 | 35–45 | 35 | — | 35–45 (started 04:45 CST; still open) |
| 2 Repo and AI setup | 20 | 25–30 | 30 | 30 | 25–30 |
| 3 Greenfield (with FR-14) | 70 | 80–90 | 90–100 | 85–95 | **85–100** |
| 4 Brownfield (without FR-14) | 65 | 50–60 | 50–55 | 55 | 50–60 |
| 5 Ambiguous | 35 | 35–45 | 40 | 35 | 35–45 |
| 6 Quality | 40 | 40–50 | 40 | 35 | 35–50 |
| 7 Docs and submission | 40 | 30–40 | 35–40 | — | 30–40 |
| **Total** | 305 + 55 contingency | | ≈345–365 | | **≈310–395** |

The consolidated range already includes the overrun from Phase 0 and the expected one in Phase 1. **Contingency is effectively used up**, and the upper end exceeds the 6-hour budget. Fallbacks, in order: (1) no optional FRs; (2) shorter k6 run; (3) record Spotless as a documented gap after a 15-min timebox; (4) Agent 1's FR-14 fallback, if adopted.

## 12. Decisions requiring human approval

| # | Decision | Recommendation |
|---|---|---|
| H-01 | FR-14 placement | **Greenfield** (3/3 agents, against the brief) |
| H-02 | Adopt A1's fallback: FR-14 moves to brownfield if greenfield runs > 15 min over | Optional; adopt only if you want a fallback written down in advance |
| H-03 | FR-08 in brownfield via V2 (nullable, `CHECK`, no backfill) | Approve |
| H-04 | Separate-bean analytics transaction; total + daily atomic; failure counter; `lastAccessedAt` monotonic | Approve |
| H-05 | `503` for DB unavailable and collision exhaustion (3 attempts); other errors `500`; Hikari timeout about 2–3 s; `Retry-After` on `503`? | Approve; no `Retry-After` |
| H-06 | Expired links: `410` on redirect only; details/analytics `200` + `status`; `now ≥ expiresAt`; ISO-8601 with offset required; TTL input? maximum horizon? | Approve; absolute instant only; no maximum |
| H-07 | Day-one controls list (§5) | Approve |
| H-08 | NFR priorities as consolidated in §4 (including NFR-07 P1 vs Agent 2's P0) | Approve |
| H-09 | Coverage packages: `service`, `domain`, `validation`; threshold enforced in Phase 6 | Approve |
| H-10 | k6 workload as in §9.13; 100 ms / 99.9% are reported targets, not gates | Approve |
| H-11 | Optional FRs: none planned; FR-15/18 dropped; FR-16 (disputed): drop, or scenario C takedown if time is left | Drop |
| H-12 | Spotless: 15-min timebox on JDK 25, then a documented non-blocking gap | Approve |
| H-13 | Scenario C: in-memory fixed-window limiter, remote address key, literal-IP rules, no DNS, no new dependency | Approve |
| H-14 | Brownfield finding: if inspection finds nothing material, accept a smaller honest finding | Approve |
| H-15 | Confirm the Phase 1.1 approved scope document, and whether `docs/requirements.md` should be updated to reflect these decisions after approval | Confirm |
