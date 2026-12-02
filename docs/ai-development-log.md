# AI development log

Traceable record of AI contributions and human decisions (execution plan v0.4, §8).

**Conventions**
- AI tools may draft entries. **Only the human engineering owner sets the disposition and rationale.** Until then they stay `Pending`.
- Disposition values: `Accepted` | `Modified` | `Rejected` | `Pending`.
- "Not recorded" means the information was not captured at the time and has not been reconstructed. Prompts, timestamps, results and commits are never invented.
- Prompts are summarized and sanitized: no secrets, credentials, employer names or raw transcripts.
- Context hand-offs between ChatGPT and Claude Code are made by the human and noted in the entry.

**Entry template**

```
### AI-NNN — <short title>
| Field | Value |
|---|---|
| Date / time | |
| Phase / task | |
| AI tool | |
| Prompt (sanitized summary) | |
| AI recommendation / contribution | |
| Human disposition | Accepted / Modified / Rejected / Pending |
| Human decision rationale | |
| Artifacts created / modified | |
| Validation evidence | |
| Git commit | |
| Next action | |
```

---

### AI-001 — Assignment analysis and initial execution roadmap
| Field | Value |
|---|---|
| Date / time | Not recorded |
| Phase / task | Pre-Phase 0 planning: assignment analysis |
| AI tool | ChatGPT |
| Prompt (sanitized summary) | Not recorded. The human asked ChatGPT to analyze the assignment. |
| AI recommendation / contribution | Analyzed the assignment and proposed the initial execution roadmap. |
| Human disposition | Pending |
| Human decision rationale | Pending (human to provide) |
| Artifacts created / modified | Earlier plan versions (not in this repository) |
| Validation evidence | Not applicable (planning activity) |
| Git commit | Not available (no repository yet) |
| Next action | Superseded by later planning iterations (AI-002 to AI-005). |

### AI-002 — Requirements, architecture and AI operating model
| Field | Value |
|---|---|
| Date / time | Not recorded |
| Phase / task | Pre-Phase 0 planning: requirements and architecture |
| AI tool | ChatGPT |
| Prompt (sanitized summary) | Not recorded |
| AI recommendation / contribution | Proposed market-informed requirements, an architecture and an AI-assisted operating model. These appear in plan v0.4 as reference products (§3), FR/NFR tables (§3–4), the modular-monolith architecture and stack (§5), and the operating model (§2). |
| Human disposition | Pending |
| Human decision rationale | Pending (human to provide) |
| Artifacts created / modified | Earlier plan versions (not in this repository); content carried into `docs/URL_Shortener_Execution_Plan_v0.4.md` |
| Validation evidence | Not applicable (planning activity). Plan v0.4 §1 states requirements and decisions are "proposed for final approval". |
| Git commit | Not available |
| Next action | Final approval of requirements and design decisions in Phase 1. |

### AI-003 — Selection of two AI tools
| Field | Value |
|---|---|
| Date / time | Not recorded |
| Phase / task | Pre-Phase 0 planning: operating model |
| AI tool | Not applicable (human decision) |
| Prompt (sanitized summary) | Not applicable |
| AI recommendation / contribution | Not applicable. This is a human decision. |
| Human disposition | Decision by the human engineering owner: use ChatGPT and Claude Code as the two AI tools, to simplify coordination. |
| Human decision rationale | Simplify coordination (as stated by the human owner). Further rationale: Pending. |
| Artifacts created / modified | Reflected in plan v0.4 §2 (Claude Code is the only implementation agent; ChatGPT does review and planning). |
| Validation evidence | Not applicable |
| Git commit | Not available |
| Next action | None |

### AI-004 — Claude review of plan v0.3 resulting in v0.4
| Field | Value |
|---|---|
| Date / time | Not recorded |
| Phase / task | Pre-Phase 0 planning: plan review |
| AI tool | Claude |
| Prompt (sanitized summary) | Not recorded. Review of Execution Plan v0.3. |
| AI recommendation / contribution | Contributed improvements that led to v0.4. According to the "Changes from v0.3" note in the plan, v0.4 changes were: environment check moved first; planning and documentation trimmed to fit the timebox; ambiguous scenario changed to abuse prevention; brownfield scenario requires a real fix found by inspection; key design decisions proposed up front; quick-setup quality-gate tools named; practical sign-off and AI-logging approach for a single engineer; FR-14 daily counts made mandatory. **Which of these came from Claude and which from other participants is not recorded.** |
| Human disposition | Pending |
| Human decision rationale | Pending (human to provide) |
| Artifacts created / modified | `docs/URL_Shortener_Execution_Plan_v0.4.md` |
| Validation evidence | Not applicable (planning activity) |
| Git commit | Not available |
| Next action | See AI-005. |

### AI-005 — Adoption of v0.4 as the execution baseline
| Field | Value |
|---|---|
| Date / time | Not recorded |
| Phase / task | Pre-Phase 0 planning: baseline agreement |
| AI tool | ChatGPT (with the human engineering owner) |
| Prompt (sanitized summary) | Not recorded |
| AI recommendation / contribution | Agreement with the human owner to adopt v0.4 as the execution baseline. |
| Human disposition | Agreed to adopt v0.4 as the execution baseline (stated by the human owner). Plan v0.4 notes that its requirements, decisions and scenarios are still "proposed for final approval". |
| Human decision rationale | Pending (human to provide) |
| Artifacts created / modified | `docs/URL_Shortener_Execution_Plan_v0.4.md` (baseline; not modified by Claude Code) |
| Validation evidence | Not applicable |
| Git commit | Not available |
| Next action | Phase 0 environment check (AI-006). |

### AI-006 — Phase 0 environment verification
| Field | Value |
|---|---|
| Date / time | 2026-12-02, started 04:09:50 CST (local machine clock); end not captured. *Correction: the first version of this entry gave the end as 04:15, which was not measured.* |
| Phase / task | Phase 0: environment check, plus setup of this log |
| AI tool | Claude Code 2.1.334 (model: Claude Opus 5.5) |
| Prompt (sanitized summary) | The human gave the Phase 0 initialization brief: read plan v0.4; create this log with entries AI-001 to AI-006; run non-destructive checks of OS, shell, JDK/JAVA_HOME (target 21), Maven, Git, GitHub CLI/auth, Docker/engine/Compose, PostgreSQL/Testcontainers readiness, Claude Code, and project files; write `docs/environment-check.md`. Guardrails: no code, no scaffolding, no installs, no system or config changes, no `git init`, no secrets, do not modify the plan, stop after Phase 0. |
| AI recommendation / contribution | Ran read-only checks and recorded the actual results. **Overall: NOT READY.** PASS: Windows 11 Home 10.0.26200, Git Bash 5.3.15 / PowerShell 5.1, Git 2.56.1 (GCM 2.9.1), Claude Code 2.1.334, IntelliJ-bundled Maven 3.9.16. WARNING: only JDK 25.0.5 installed (plan targets 21); no Maven on PATH; `gh` not installed and GitHub auth unverified; Git identity not set; `autocrlf=true`; IntelliJ SDK set to 25. **FAIL (blocking):** Docker, Docker Compose and WSL 2 not installed, so the engine, PostgreSQL and Testcontainers readiness checks fail. DEFERRED: `./mvnw` (no project yet), application Testcontainers tests. Recommendations: human installs WSL 2 and Docker Desktop; human chooses JDK 21 vs JDK 25 with `--release 21` (recommend installing JDK 21); optionally install `gh`; set Git identity; add `.gitattributes` in Phase 2. |
| Human disposition | Pending |
| Human decision rationale | Pending (human to provide) |
| Artifacts created / modified | Created `docs/ai-development-log.md` and `docs/environment-check.md`. No other files were changed. |
| Validation evidence | Command output recorded in `docs/environment-check.md` §1 (for example `java -version` → 25.0.5.0.3; `docker: command not found`; `wsl --status` → not installed; `claude --version` → 2.1.334). |
| Git commit | Not available (repository not initialized, per guardrail) |
| Next action | Human reviews the results and decides on the Docker/WSL installation and the JDK version. After remediation, Claude Code re-runs the Docker, Compose and PostgreSQL checks. Phase 1 starts only after explicit human approval. |

### AI-007 — Independent review of the Phase 0 results
| Field | Value |
|---|---|
| Date / time | Not recorded (between 04:09:50 and 04:32:25 CST on 2026-12-02) |
| Phase / task | Phase 0: independent review |
| AI tool | ChatGPT |
| Prompt (sanitized summary) | Not recorded. The human passed Claude Code's Phase 0 summary (AI-006) to ChatGPT for review. |
| AI recommendation / contribution | Not recorded in detail. The human reports that the review fed into the decisions recorded in AI-008. |
| Human disposition | Pending |
| Human decision rationale | Pending (human to provide) |
| Artifacts created / modified | None in the repository |
| Validation evidence | Not applicable |
| Git commit | Not available |
| Next action | Decisions recorded in AI-008. |

### AI-008 — Human decisions and environment remediation
| Field | Value |
|---|---|
| Date / time | Not recorded; at most about 22 min wall-clock (04:09:50 → 04:32:25 CST), including the AI-006 run and the AI-007 review |
| Phase / task | Phase 0: remediation |
| AI tool | Not applicable (human decisions and actions, informed by AI-006 and AI-007) |
| Prompt (sanitized summary) | Not applicable |
| AI recommendation / contribution | AI-006 had recommended installing JDK 21. **The human chose instead to keep JDK 25.** The WSL 2 + Docker Desktop recommendation was followed. |
| Human disposition | **Modified**: AI-006's JDK recommendation was not followed; its Docker/WSL recommendation was accepted. Decisions: (1) keep Java 25 LTS instead of 21, as an approved deviation from plan v0.4; (2) keep Docker, PostgreSQL and Testcontainers as planned; (3) install WSL 2 without a separate Ubuntu distribution; (4) keep plan v0.4 as the baseline. |
| Human decision rationale | Java 25: avoids unnecessary installation and configuration (stated by the human owner). Other rationale: Pending. |
| Artifacts created / modified | None in the repository. System changes made by the human: WSL 2 and Docker Desktop installed. |
| Validation evidence | As reported by the human: Docker CLI 29.10.1, Compose 5.8.1, Engine 29.10.1. **The first Docker daemon connectivity test failed** (cause and error text not recorded); a later test passed. `hello-world` was pulled and ran; Linux containers on the WSL 2 backend. Confirmed independently in AI-009. |
| Git commit | Not available |
| Next action | Independent revalidation by Claude Code (AI-009). |

### AI-009 — Independent revalidation and Java 25 compatibility review
| Field | Value |
|---|---|
| Date / time | 2026-12-02 04:32:25 – 04:35:51 CST (machine clock): checks 04:32:25–04:34:11, then version research and documentation. The final log edits came a few minutes after 04:35:51 and were not separately timed. |
| Phase / task | Phase 0: revalidation, compatibility review, readiness assessment |
| AI tool | Claude Code 2.1.334 (model: Claude Opus 5.5) |
| Prompt (sanitized summary) | The human recorded the decisions and remediation (AI-008) and asked Claude Code to: independently revalidate the environment, including running a PostgreSQL container; check Java 25 compatibility of Spring Boot, Maven, JUnit, Testcontainers, JaCoCo and static analysis; recommend stable versions; update both docs with before-and-after results; sanitize personal identifiers; give a readiness assessment. Constraints: no plan change, no code, no `git init`, no installs, stop before Phase 1. |
| AI recommendation / contribution | **Revalidation (all PASS):** WSL 2 (`docker-desktop` only); Docker CLI and Engine 29.10.1 (API 1.57, min 1.40, Linux on WSL 2); Compose v5.8.1; `hello-world` ran; PostgreSQL 18.7 container accepted connections and ran SQL; data survived a container restart and a recreate on a named volume; container and volume cleaned up. **Finding:** the Docker CLI is installed per user and was not on this session's PATH, which predates the install; a restart fixes it. **Versions (from Maven Central):** recommend Spring Boot 4.1.3 (4.2.0 as an alternative), the Boot-managed Testcontainers 2.0.5, JUnit 6.0.3, Flyway 12.4.0 and pgjdbc 42.7.14; PostgreSQL 18; Maven 3.9.16 wrapper; JaCoCo 0.8.16; SpotBugs 4.10.5 **instead of Error Prone** (javac-internals coupling on JDK 25); Spotless 3.12.0 with google-java-format pinned and checked early (highest JDK 25 risk); springdoc 3.1.1. **Readiness: READY for Phase 1.** Deferred: `./mvnw`, a real Testcontainers test, Spotless/SpotBugs runs, GitHub access. Also corrected the unmeasured end time in AI-006 and environment-check §A. |
| Human disposition | **Accepted** for the Phase 0 readiness assessment: the human owner approved Phase 0 and moved to Phase 1 (2026-12-02, before 04:45 CST). The proposed version baseline is carried into Phase 1 for approval (AI-010, D-12 to D-14). |
| Human decision rationale | Pending (human to provide) |
| Artifacts created / modified | Modified `docs/environment-check.md` (restructured: §A original kept, §B revalidation, §C before/after, §D compatibility and versions, §E readiness; paths sanitized). Modified `docs/ai-development-log.md` (AI-006 correction; AI-007 to AI-009 added). No other files changed. A throwaway container and volume were created and removed. The `postgres:18-alpine` image stays cached. |
| Validation evidence | `docs/environment-check.md` §B.3. Key outputs: `Server=29.10.1 API=1.57`; `Docker Compose version v5.8.1`; `Hello from Docker!`; `PostgreSQL 18.7 on x86_64-pc-linux-musl…`; `persisted` read back after restart and recreate; cleanup filters returned 0. Version data comes from Maven Central metadata and the Boot 4.1.3/4.2.0 BOMs. Java 25 compatibility of the full stack has **not** been executed; that comes with the first build. |
| Git commit | Not available (repository not initialized, per guardrail) |
| Next action | Human approves Phase 0 exit and the proposed version baseline (or changes it) in Phase 1. Restart Claude Code so `docker` is on PATH. Set the Git identity before Phase 2. |

### AI-010 — Phase 1 plan review and draft requirements
| Field | Value |
|---|---|
| Date / time | 2026-12-02 04:45:37 – about 04:47 CST (machine clock) |
| Phase / task | Phase 1: requirements and decisions |
| AI tool | Claude Code 2.1.334 (model: Claude Opus 5.5) |
| Prompt (sanitized summary) | "I approved Phase 0 and moving onto Phase 1." Claude Code took on the Phase 1 task described in plan §12: review the plan for feasibility, flag contradictions and missing decisions, and propose refinements to requirements, acceptance criteria and design decisions, for human review. |
| AI recommendation / contribution | Drafted `docs/requirements.md`: testable acceptance criteria for FR-01 to FR-11 and FR-14, each tagged with its scenario; NFR evidence; API contract; data model; decisions D-01 to D-24, with plan decisions kept as "Proposed (plan)" and 14 new ones; assumptions; 8 open questions with recommendations. Contradictions found and proposed resolutions: (1) Java 21 vs 25 → D-11; (2) analytics failure must not fail the redirect, yet the plan counts inside the redirect transaction → separate transactions (D-15); (3) "max 3 retries" is ambiguous and has no exhaustion outcome → 3 attempts then `503` (D-16); (4) which endpoints return `410` → only the redirect (D-17); (5) `HEAD` counting → not counted (D-20); (6) NFR-04 vs rate-limit keys → in memory only (D-24). Feasibility: Phase 0 overran by about 15+ min; Phase 3 is the tightest; Spotless on JDK 25 is the main tooling risk; recommend no optional features. |
| Human disposition | Pending |
| Human decision rationale | Pending (human to provide) |
| Artifacts created / modified | Created `docs/requirements.md` (DRAFT). Modified `docs/ai-development-log.md` (AI-009 disposition, AI-010). |
| Validation evidence | Not applicable (document review). The acceptance criteria are written to be checked by tests from Phase 3 onward. |
| Git commit | Not available (repository not initialized) |
| Next action | Human (and ChatGPT for independent review) answers Q-01 to Q-08 and approves or changes D-01 to D-24. Claude Code then marks the approved items and sets the document status to Approved. Phase 2 starts only after explicit approval. |

### AI-011 — Requirements and MVP strategy work with ChatGPT (Phase 1.1 / 1.2 brief)
| Field | Value |
|---|---|
| Date / time | Not recorded. It happened between about 04:47 and 04:55 CST on 2026-12-02 (the brief file is timestamped 04:55). |
| Phase / task | Phase 1.1 functional scope and Phase 1.2 review preparation |
| AI tool | ChatGPT (with the human owner) |
| Prompt (sanitized summary) | Not recorded |
| AI recommendation / contribution | As captured in `docs/Phase_1_Independent_Requirements_Review.md`: a proposed MVP strategy (FR-08 **and FR-14** moved to brownfield), requirement refinements (2,048-character limit, `503` for DB unavailable and collision exhaustion, k6 workload of 50 VUs / 100 links / 15 s + 60 s, 100 concurrent creations and redirects, ≥80% coverage), NFR P0/P1/P2 priorities, and EPR-01/02. The authorship split between the human and ChatGPT is not recorded. |
| Human disposition | The human owner states that Phase 1.1 functional scope is **approved**. No separate approval record exists in the repository. Phase 1.2: Pending. *Update (AI-013): the human owner has explicitly confirmed **Phase 1.1 approved and closed**. The approved content is consolidated in `docs/requirements.md` §2–3.* |
| Human decision rationale | Pending (human to provide) |
| Artifacts created / modified | `docs/Phase_1_Independent_Requirements_Review.md` (provided by the human; not modified by Claude Code) |
| Validation evidence | Not applicable |
| Git commit | Not available |
| Next action | Independent review (AI-012). |

### AI-012 — Phase 1.2 independent review by three parallel subagents
| Field | Value |
|---|---|
| Date / time | 2026-12-02 04:57:14 – 05:01:25 CST (machine clock). Agents launched about 04:57:30; durations: Agent 1 71.5 s, Agent 3 93.5 s, Agent 2 98.2 s. Consolidation and documentation ended 05:01:25. |
| Phase / task | Phase 1.2: independent requirements validation and MVP prioritization |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) with three `Plan`-type subagents (read-only tools; same underlying model) |
| Prompt (sanitized summary) | The human asked Claude Code to execute `docs/Phase_1_Independent_Requirements_Review.md`: run three independent reviews in parallel (Product Owner, Solution Architect, Quality/Security), challenge the proposals, consolidate into 12 sections, update the log, and stop for approval. Each subagent received the same context files (brief, plan, environment check, AI log), was told not to read `docs/requirements.md`, and received its role lens from the brief. |
| AI recommendation / contribution | **Agents ran for real; findings were not fabricated. All three independently disagreed with moving FR-14 to brownfield** (shared write path; sum(daily) ≠ total for links created before the migration). All agreed FR-08 belongs in brownfield. Other consensus: separate-bean analytics transaction with a failure counter; `503` for collision exhaustion and DB unavailable, with a Hikari timeout of about 2–3 s; no optional FRs; NFR-13 split so Spotless cannot block v0.1. New findings: `last_accessed_at` race (`GREATEST`); CR/LF validation; forwarded headers off; health-only actuator; `ON CONFLICT DO NOTHING` code allocation; `CHECK` constraints; k6 workload gaps; FR-15/16/18 unsafe without authentication. Disagreements: FR-16, NFR-07 (A2 wants P0), NFR-14 (A1 wants P0 for final), EPR-02, whether SpotBugs is P0. Revised total estimate ≈310–395 min; contingency effectively used up. 15 decisions listed (H-01 to H-15). **Independence limitation:** the agents read the AI log, whose entry AI-010 summarizes Claude Code's draft positions, so agreement on those points is not fully independent; and all agents are the same model. |
| Human disposition | **Accepted, then modified** through ChatGPT's refinement (AI-013). The human owner explicitly approved the independent review and ChatGPT's later recommendations. H-01 to H-15 were decided as recorded in AI-013 (13 accepted, some with safeguards; H-02 rejected; H-08 modified). |
| Human decision rationale | Stated approach: "Speed to value → Incremental enhancement → Risk mitigation → Validated quality." Rationale for individual decisions: not recorded beyond the decision text. |
| Artifacts created / modified | Created `docs/requirements-independent-review.md`. Modified `docs/ai-development-log.md` (AI-011, AI-012). `docs/requirements.md` deliberately **not** updated pending approval. The plan and the brief are unchanged. |
| Validation evidence | Not applicable (review). Agent execution is shown by the harness completion records (durations and tool-call counts as above). |
| Git commit | Not available (repository not initialized) |
| Next action | The human (and ChatGPT) decide H-01 to H-15. After approval, Claude Code updates `docs/requirements.md` to the approved state. Phase 2 does not start without explicit approval. |

### AI-013 — ChatGPT review and refinement; human approval and closure of Phase 1.1 and 1.2
| Field | Value |
|---|---|
| Date / time | Not recorded. It took place between 05:01:25 and 05:10:11 CST on 2026-12-02 (end of AI-012 → start of AI-014). |
| Phase / task | Phase 1.2: approval and closure |
| AI tool | ChatGPT (with the human engineering owner) |
| Prompt (sanitized summary) | Not recorded. The human shared the consolidated independent review (AI-012) with ChatGPT for review and refinement. |
| AI recommendation / contribution | ChatGPT reviewed and refined the consolidated recommendations. Its contributions, as stated in the human's closure brief: (1) **revised the NFR priority matrix** with separate MVP and final priorities (NFR-07 P0 foundation / P1 review; NFR-08 P0 critical tests / P1 coverage; NFR-09 P0 health and metric / P1 advanced logging; NFR-13 P0 build, tests and secrets / P0 final; NFR-14 P1 / P0); (2) **additional safeguards**: bounded analytics transaction or statement time that does not rely on the Hikari timeout alone, and no unnecessary outer transaction; rate limiter with bounded storage, cleanup and self-exhaustion protection; quality-gate exception handling that requires human acceptance; privacy-safe logging that excludes destination **hostnames**; (3) **incremental greenfield delivery** in three steps, MVP 1 skeleton 20 min, MVP 2 core 25 min, MVP 3 analytics and quality 25 min; (4) a **revised budget** (Phase 0 25, Phase 1 40, Phase 2 20, Phase 3 70, Phase 4 55, Phase 5 35, Phase 6 45, Phase 7 40, contingency 30 = 360 min); (5) FR priorities (P0: FR-01–05, 09, 10; P1: FR-06–08, 11, 14). The split between the human's and ChatGPT's authorship is not recorded beyond the brief's wording. |
| Human disposition | **Accepted.** The human owner explicitly approved the independent review and ChatGPT's recommendations. **Phase 1.1 (functional requirements): approved and closed. Phase 1.2 (NFRs, independent validation, MVP prioritization): approved and closed.** H-01 to H-15 dispositions: H-01 Accepted (daily analytics in greenfield); H-02 **Rejected** (no automatic daily-analytics fallback); H-03 Accepted (expiry through a genuine V2 migration); H-04 Accepted with safeguards (separate transaction, total and daily atomic, monotonic last access, failure metric); H-05 Accepted (3 attempts; `503` for exhaustion or DB unavailable; bounded connection timeout; others `500`; no `Retry-After`); H-06 Accepted (`410` on redirect only; details and analytics stay accessible with a status; absolute ISO-8601 with offset; no TTL or maximum); H-07 Accepted (day-one controls); H-08 **Modified** (ChatGPT's revised NFR matrix); H-09 Accepted (≥80% on service, domain and validation, enforced in final validation); H-10 Accepted (k6 thresholds are targets, not gates or SLAs); H-11 Accepted (no optional features); H-12 Accepted with safeguards (15-min Spotless timebox; gaps need human acceptance); H-13 Accepted with safeguards (in-memory fixed window, remote-address key, literal-IP rules, self-reference protection, no DNS, bounded storage and cleanup); H-14 Accepted (genuine finding only; never plant defects); H-15 Accepted (`docs/requirements.md` is the source of truth). Also kept: all 12 mandatory FRs, 14 NFRs, 2 EPRs; Java 25; two AI tools; human ownership; Claude Code as the only implementation agent; all optional features excluded. |
| Human decision rationale | Approach: "Speed to value → Incremental enhancement → Risk mitigation → Validated quality." The human wants to move fast and deliver high-value capabilities first. The independent agents' longer greenfield estimate (85–100 min) is **kept as a schedule risk**, not replaced. Other rationale: not recorded. |
| Artifacts created / modified | None by ChatGPT in the repository. The decisions were applied to `docs/requirements.md` by Claude Code in AI-014. |
| Validation evidence | Not applicable (decision) |
| Git commit | Not available |
| Next action | Claude Code consolidates `docs/requirements.md` (AI-014). Then the Phase 1.3–1.5 architecture and design review. |

### AI-014 — Consolidation of approved requirements; Phase 1.2 documentation closure
| Field | Value |
|---|---|
| Date / time | 2026-12-02 05:10:11 – 05:12:28 CST (machine clock), so about 2 min 17 s elapsed for Claude Code. Focused human effort was not recorded. |
| Phase / task | Phase 1.2 closure: documentation consolidation |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | The human gave the "Phase 1.2 — Human Approval, Requirements Consolidation and Closure" brief. It asked Claude Code to: record the approvals; consolidate the approved FR and NFR priorities, values, acceptance criteria, EPRs, H-01 to H-15, safeguards, delivery strategy, budget, traceability and limitations into `docs/requirements.md`; mark the FR/NFR sections approved and keep design items pending; keep D-01 to D-24 and Q-01 to Q-08 with their resolution status; identify contradictions; leave the review evidence and plan v0.4 untouched; no implementation. |
| AI recommendation / contribution | Rewrote `docs/requirements.md` as the source of truth, with a per-section status table: §1–9 **Approved**; §10 mixed; §11–14 **Pending**. Mapped D-01 to D-24: 18 approved fully or at the requirement level, with mechanisms still pending for D-04, D-05, D-10, D-22 and D-24; D-12, D-13 and D-23 pending; D-19 partly approved. Added pending decisions D-25 to D-32, and questions Q-09 to Q-15 for the design review. Of Q-01 to Q-08: 6 resolved, 1 partly resolved, Q-01 open. **Contradictions found:** X-01 privacy logging (review said log the host; the approved safeguard says no hostnames; the stricter rule was applied and needs confirmation); X-02 bounded analytics time vs zero failures under 100-way row-lock contention; X-03/X-04 budget risk for Phases 1 and 2. EPR-02 note: only Claude Code machine-clock times are captured; focused effort and human/ChatGPT time are not. |
| Human disposition | **Accepted** (consolidation accepted as part of the Phase 1 approval recorded in AI-017). |
| Human decision rationale | Pending (human to provide) |
| Artifacts created / modified | Rewrote `docs/requirements.md` (draft v0.1 replaced by the consolidated source of truth; the draft's history is in AI-010). Modified `docs/ai-development-log.md` (AI-011 update, AI-012 disposition, AI-013, AI-014). **Not modified:** `docs/requirements-independent-review.md` (pre-approval evidence), `docs/URL_Shortener_Execution_Plan_v0.4.md` (checksum unchanged), `docs/Phase_1_Independent_Requirements_Review.md`, `docs/environment-check.md`. |
| Validation evidence | Plan v0.4 MD5 `5c483659b48341df58f11e7c8fae704b`, checked at the start of this task. Budget table sums to 360. MVP increments 20 + 25 + 25 = 70 = Phase 3 budget. |
| Git commit | Not available (repository not initialized) |
| Next action | The human confirms X-01 and passes `docs/requirements.md` §10–14 to ChatGPT for the consolidated Phase 1.3–1.5 design review. No implementation until the design is approved. |

### AI-015 — ChatGPT architecture and design proposal (Phase 1.3–1.5)
| Field | Value |
|---|---|
| Date / time | Not recorded. The proposal file and the review brief are both timestamped 05:23 CST on 2026-12-02. |
| Phase / task | Phase 1.3–1.5: architecture and design proposal |
| AI tool | ChatGPT (with the human owner) |
| Prompt (sanitized summary) | Not recorded |
| AI recommendation / contribution | `docs/Phase_1_Proposed_Architecture_and_Design.md`: AD-01 to AD-12. Key points: layered monolith; **Spring JDBC/`JdbcClient` instead of JPA** (a proposed deviation from v0.4); `ON CONFLICT DO NOTHING` code allocation; synchronous atomic analytics in a separate transaction with bounded execution; two-table V1, V2 adds expiry; API and schema proposal; Hikari pool 10 with 2 s acquisition, 2 s statement and 1 s lock timeouts; a 5 s DB-down target; a preliminary NFR fitness table; a six-ADR plan. Also `docs/Phase_1_Independent_Architecture_Review.md`, the review instructions. |
| Human disposition | **Accepted with refinements**: the human approved the architecture after the independent review (AI-016) and ChatGPT refinement (AI-017). |
| Human decision rationale | Pending |
| Artifacts created / modified | The two `Phase_1_*Architecture*` files (provided by the human; not modified by Claude Code) |
| Validation evidence | Not applicable |
| Git commit | Not available |
| Next action | Independent review (AI-016) |

### AI-016 — Independent architecture review by three parallel subagents
| Field | Value |
|---|---|
| Date / time | 2026-12-02 05:24:30 – 05:29:11 CST (machine clock), **4 min 41 s elapsed**, within the 5–7 min target. Agents launched about 05:25. Durations: Solution Architect 117.6 s, Senior Engineer 118.4 s, Quality/Security 127.6 s. All finished by 05:27:22. Consolidation and logging took 05:27:22 – 05:29:11. |
| Phase / task | Phase 1.3–1.5: independent architecture review |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) and three `Plan`-type subagents (read-only tools; same model) |
| Prompt (sanitized summary) | The human asked for the brief to be carried out with three parallel read-only subagents. Goals: simplicity; fast incremental delivery; all 14 NFRs met without redesign; challenge complexity, and in particular ChatGPT's JDBC vs JPA choice, analytics consistency, transactions, concurrency, performance and security; produce an NFR traceability matrix; consolidate into `docs/architecture-independent-review.md`; do not modify the requirements; stop for review. Each agent received the same input files and a role lens (Architect, Senior Engineer, Quality/Security), with a length cap and an instruction to label estimates. |
| AI recommendation / contribution | **Agents ran for real.** Tool calls: 4, 6 and 5, all read-only. **Consensus:** the architecture fits and no NFR needs a significant change; **JDBC/`JdbcClient` over JPA (3/3)**; analytics read with one statement (total equals the sum of daily counts); no separate `lock_timeout`; microsecond timestamp truncation; reject rather than trim; ON CONFLICT allocation; 503/500 mapping; an explicit HEAD-not-counted test (Spring sends HEAD to `@GetMapping`). **Disagreements:** analytics write as one CTE (Agents 2 and 3) or a two-statement `@Transactional` bean (Agent 1); server-side `statement_timeout` (Agent 3) or Spring `query-timeout` (Agents 1 and 2; Agent 2 unsure it applies to `JdbcClient`); whether to run a stopped-DB test automatically or in the smoke script; ASCII-only destinations (Agent 3, `Location` header safety) or deferring that (Agents 1 and 2). **New contradictions:** X-06 (`ddl-auto=validate` has no meaning under JDBC), X-07 (trim vs whitespace returns 400), X-08 (DB-down bound not numeric), X-09 (D-27 uses JPA terms). **Additional findings from Agent 3:** database and Jackson error text can leak destinations into logs; the request host must not be used to build `Location`; public-repository hygiene (`.env.example`, `${POSTGRES_PASSWORD}`, 127.0.0.1 binding, gitleaks over full history, CI `contents: read`). **Schedule:** Agent 2 estimates greenfield at 95–125 min against a 70 min target. Six ADRs proposed; 3 blockers before MVP1 (B-1 JDBC plus the ddl-auto replacement, B-2 timeouts, B-3 Boot 4.1.3 and PG 18) and decisions H-A to H-H. |
| Limitations | Same model for all agents and the consolidator. Agents could read earlier recommendations in `requirements.md` and the review. **Agent 1 grep-searched the plan, the requirements review and the environment check rather than reading them in full.** Nothing was built or measured; all estimates are subjective. |
| Human disposition | **Accepted with refinements**: findings were incorporated into the 12 approved architecture items (AI-017). The CTE (2/3 agents) was adopted with the two-statement fallback. The server-side `statement_timeout` (Agent 3 and the consolidator view) was adopted, as were an ASCII-safe `Location` (option b) and ASCII/punycode hosts (Agent 3), combined. |
| Human decision rationale | Pending |
| Artifacts created / modified | Created `docs/architecture-independent-review.md`. Updated `docs/ai-development-log.md` (AI-015, AI-016). **Not modified:** `docs/requirements.md` (MD5 `37417350ab2becbc4d34bc585f11d639`, unchanged since AI-014), plan v0.4 (MD5 `5c483659b48341df58f11e7c8fae704b`), the proposal and brief files, and the other docs. |
| Validation evidence | Agent completion records from the harness (durations and tool-call counts above). No code or test results exist. |
| Git commit | Not available (repository not initialized) |
| Next action | ChatGPT synthesis and human approval of B-1 to B-3 and H-A to H-H. After approval, Claude Code records the approved design (in `docs/architecture.md` and the requirements status updates) and starts Phase 2 only on explicit instruction. |

### AI-017 — Human approval of the architecture and design (Phase 1 closure)
| Field | Value |
|---|---|
| Date / time | Not recorded. It happened between 05:29:11 and 05:36:50 CST on 2026-12-02 (AI-016 end → AI-018 start). |
| Phase / task | Phase 1.3–1.5: approval |
| AI tool | ChatGPT (synthesis of AI-016) with the human engineering owner |
| Prompt (sanitized summary) | Not recorded |
| AI recommendation / contribution | ChatGPT presented 12 final architecture approval items after the independent review, with refinements as stated in the human's Phase 1 closure brief: the daily upsert is driven by the updated parent row returned by the CTE; the timeout values are starting values, not guarantees, verified in MVP 1 and tuned using test evidence; DB-outage validation is a scripted real outage with recorded timing and health; the `Location` header is ASCII-safe while valid submitted URLs are preserved, with ASCII or punycode hostnames required; the length semantics are documented and tested. |
| Human disposition | **Accepted.** The human explicitly approved all 12 final architecture items. **Phase 1 (FRs, NFRs, EPRs, architecture and design) is approved.** Approved decisions: <ul><li>single layered monolith; Java 25; Boot 4.1.3 (provisional); **Spring JDBC/`JdbcClient` instead of JPA (approved deviation from v0.4)**; PostgreSQL 18 with a pinned image; five packages</li><li>`ON CONFLICT DO NOTHING RETURNING id`, 3 attempts then `503`</li><li>**single atomic CTE for total and daily counts, with the two-statement transaction as the approved fallback**; no outer transaction; monotonic last access; µs-truncated UTC; single-statement analytics read; HEAD not counted; failure metric</li><li>Hikari pool 10, connection timeout 2 s, `connectTimeout` 2 s, `statement_timeout` 2 s, `socketTimeout` 5 s, no lock timeout (starting values); 5 s local outage target, measured</li><li>validation: reject whitespace (no trim); ASCII/punycode hosts; ASCII-safe `Location`; 2,048 limit with documented semantics</li><li>sanitized logs and errors; health-only Actuator; ProblemDetail; `503`/`500` mapping</li><li>`ddl-auto=validate` replaced by Flyway validation, immutable migrations, real-PostgreSQL SQL tests and V1→V2 regression (approved deviation)</li><li>testing: error-mapping tests, scripted outage, forced timeout and rollback, 100× create, 100× redirect, consistent reads under writes, privacy sentinel tests</li></ul> Scenario C detailed policy stays deferred. **The greenfield schedule risk (estimated 95–125 min against a 70-min target) is accepted as a risk.** The human asked that no further broad planning or architecture review take place. |
| Human decision rationale | Approach: "Speed to value → Incremental enhancement → Risk mitigation → Validated quality. Keep the solution simple." Further rationale: not recorded. |
| Artifacts created / modified | None by ChatGPT in the repository |
| Validation evidence | Not applicable (decision). NFR fitness from AI-016: no NFR needs significant architectural change; compliance has to be shown by implementation tests. Independence limitation (AI-016): same model, shared prior context, and Agent 1 grep-searched three background documents. |
| Git commit | Not available |
| Next action | Phase 1 documentation closure and Phase 2 repository setup (AI-018) |

### AI-018 — Phase 1 documentation closure and Phase 2 repository setup
| Field | Value |
|---|---|
| Date / time | 2026-12-02 05:36:50 – 05:40:16 CST (machine clock): **3 min 26 s elapsed** for Claude Code, plus a final status check. Focused human effort not recorded. |
| Phase / task | Phase 1 closure; Phase 2 repository and AI setup |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | "Phase 1 Closure and Phase 2 — Repository Setup" brief: record the approvals; resolve D-01–D-32, Q-01–Q-15 and X-01–X-09 in `requirements.md`; mark Phase 1 closed; create a concise `docs/architecture.md` (6 ADRs, API, schema, flows, NFR traceability, increments); create `AGENTS.md` and a minimal `CLAUDE.md` importing it; inspect for and initialize a local Git repository on `main`; verify Git identity without inventing one; create `.gitignore`, `.gitattributes` (LF), a PR template and a minimal README; check GitHub authentication without installing anything. No commit, push, remote, scaffolding, dependencies or CI workflow. 20-min target. |
| AI recommendation / contribution | <ul><li>**`docs/requirements.md`:** status table records §10–14 approved and **Phase 1 CLOSED**; D-01 to D-32 resolved (approved, approved starting values to validate, or Scenario C deferred: D-24 detail, D-32); Q-01 to Q-15 resolved (Q-13 and Q-15 deferred); X-01 to X-09 resolved; §14.3 lists the implementation-dependent validations not yet evidenced. Wording corrected: AC-05.1/05.2/05.3 (no trim, ASCII/punycode host, as-submitted storage, `String.length()` semantics); AC-10.4 (5 s target measured by script); NFR-12 and §7.1 (`ddl-auto` replacement); §7 (sanitize DB/JSON messages); §9a ("unguessable" → "random… not a security control"). All 12 FRs, 14 NFRs and 2 EPRs preserved.</li><li>**`docs/architecture.md`** created.</li><li>**`AGENTS.md`** and **`CLAUDE.md`** (imports `@AGENTS.md` plus two Claude-specific notes).</li><li>**Git:** no repository existed before; `git init -b main` was run. `.gitignore`, `.gitattributes`, `.github/pull_request_template.md` and `README.md` created.</li></ul> |
| Human disposition | Pending |
| Human decision rationale | Pending |
| Artifacts created / modified | **Created:** `.gitignore`, `.gitattributes`, `.github/pull_request_template.md`, `README.md`, `AGENTS.md`, `CLAUDE.md`, `docs/architecture.md`, `.git/` (empty repository, no commits). **Modified:** `docs/requirements.md`, `docs/ai-development-log.md` (dispositions for AI-014, AI-015 and AI-016; AI-017; AI-018). **Not modified:** plan v0.4, both independent review files, the `Phase_1_*` files, `docs/environment-check.md`. |
| Validation evidence | <ul><li>`git rev-parse` before init → "not a git repository"; `git init -b main` → "Initialized empty Git repository"; `git status` → `## No commits yet on main`, 16 untracked files.</li><li>`.idea/` excluded by `.gitignore` (no longer listed).</li><li>No CR characters in the 8 new or edited text files.</li><li>`git check-attr eol` → `lf` for `mvnw`, `*.sh`, `*.java`.</li><li>A scan of the `*.md` files to be committed for personal or confidential terms found no personal identifiers or employer names; only generic policy wording matched.</li><li>Git identity: `user.name` and `user.email` **NOT SET**.</li><li>GitHub: `gh` not installed; Git Credential Manager `github list` returned no stored accounts; anonymous `git ls-remote https://github.com/git/git.git` succeeded (network reachable). **GitHub authentication not verified.**</li></ul> |
| Git commit | None (commits need human authorization; identity not set) |
| Next action | The human provides the Git identity values, decides whether the `Phase_1_*` ChatGPT prompt files should be committed, and authorizes the first commit. Then Phase 3 MVP 1. A GitHub remote or push needs separate authorization and authentication. |

### AI-019 — Phase 3 MVP 1: walking skeleton
| Field | Value |
|---|---|
| Date / time | 2026-12-02 05:45:55 – 05:53:33 CST (machine clock), **7 min 38 s elapsed** against a 20-min target. Focused human effort not recorded. |
| Phase / task | Phase 3, MVP 1 (walking skeleton), plus ChatGPT review corrections to the docs |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | "Phase 3 — MVP 1: Walking Skeleton" brief. Read the context; apply six ChatGPT doc corrections; give a brief task plan. Create a minimal Boot 4.1.3 / Java 25 / JDBC / Flyway / Actuator / Testcontainers project with the wrapper; Compose with PostgreSQL only; Flyway V1; timeouts and exposure config; a real-PostgreSQL integration test; verify; runtime smoke; evidence docs. No MVP 2 features, commit, tag or push. |
| AI recommendation / contribution | **Doc corrections (ChatGPT review):** <ul><li>AGENTS.md: the create `Location` is the relative resource URI, the redirect `Location` is the ASCII-safe stored destination, and `shortUrl` comes from `app.base-url`.</li><li>AGENTS.md: expected 400/404/405/415/410/429/503 mappings are kept; only unexpected errors return 500.</li><li>AGENTS.md: approved dependencies need compatibility verification only; new ones need approval.</li><li>AGENTS.md: the two-statement fallback is kept.</li><li>ADR-1: horizontal scaling of the core, with the single-database and per-instance limiter limits.</li><li>AC-02.1: ASCII-safe redirect `Location`.</li></ul> **Task decomposition:** T1 wrapper; T2 pom (NFR-07/11); T3 Compose and `.env.example` (FR-04, NFR-02/11); T4 Flyway V1 (FR-03 foundation, NFR-12); T5 `application.yml` (NFR-03/04/09, D-26/28/30); T6 Testcontainers integration test (NFR-08/12); T7 smoke and evidence. **Implementation:** see artifacts. Timeouts are set through Hikari `data-source-properties` (`connectTimeout`, `socketTimeout`, `options=-c statement_timeout=2000`), so they also apply to the Testcontainers `@ServiceConnection` URL. Local secrets come from `.env` through `spring.config.import=optional:file:.env[.properties]`, the same file Compose reads. Actuator discovery is disabled. |
| Human disposition | Pending |
| Human decision rationale | Pending |
| Artifacts created / modified | **Created:** `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, `compose.yaml`, `.env.example`, `src/main/java/dev/shortener/UrlShortenerApplication.java`, `src/main/resources/application.yml`, `src/main/resources/db/migration/V1__create_short_link_and_daily_stat.sql`, `src/test/java/dev/shortener/TestcontainersConfiguration.java`, `src/test/java/dev/shortener/WalkingSkeletonIntegrationTests.java`, `docs/validation-and-summary.md`. Local only and git-ignored: `.env` (random password, never printed), `target/`. **Modified:** `AGENTS.md`, `docs/architecture.md` (ADR-1), `docs/requirements.md` (AC-02.1), `README.md` (run instructions), `docs/ai-development-log.md` (this entry). |
| Validation evidence | <ul><li>**Dependency compatibility:** Boot 4.1.3 resolved as provisioned; Spring 7.0.11, Flyway 12.4.0, pgJDBC 42.7.14, HikariCP 7.0.2, Tomcat 11.0.27, Jackson 3.1.8, JUnit 6.0.3, Testcontainers 2.0.5. **No version corrections needed.** Testcontainers 2 class `org.testcontainers.postgresql.PostgreSQLContainer` used.</li><li>**Build:** `./mvnw verify` → 23 tests, 0 failures, BUILD SUCCESS (first run 05:48:49–05:49:34). With quality gates → 23 tests, `spotless:check` clean, SpotBugs `BugInstance size is 0`, BUILD SUCCESS (05:51:39–05:52:23).</li><li>**Spotless (gjf 2.0.0) runs on JDK 25 without a compatibility error.** It found real format violations in the test file, which `spotless:apply` fixed. **No H-12 exception needed.**</li><li>**Runtime smoke:** PostgreSQL 18.7 healthy on `127.0.0.1:5432`, digest `sha256:0115267a…7e71`, volume `shorturl_pgdata`. Flyway "Successfully applied 1 migration … v1". "Started UrlShortenerApplication in 4.242 seconds". `/actuator/health` → HTTP 200 `{"groups":["liveness","readiness"],"status":"UP"}`. `/actuator`, `env`, `beans`, `metrics`, `info` → 404. Both tables present. `statement_timeout`: server default `0`, JDBC session with the app's options `2s`, integration test on the app DataSource `2s`, and `pg_sleep(3)` cancelled. Full table in `docs/validation-and-summary.md`.</li></ul> |
| Rework | One cycle: Spotless reformatted the test file (formatting only). No dependency or design rework. |
| Blockers / risks | <ul><li>Git identity still NOT SET, so no commit is possible yet (not blocking development).</li><li>The Mockito/Byte Buddy dynamic-agent warning on JDK 25 is deferred to MVP 2 (configure `-javaagent`).</li><li>This Claude Code session still needs the Docker path set manually; a session restart is recommended.</li></ul> |
| Deferred checks | DB-outage 503 timing (MVP 3); concurrency, CTE and sentinel tests (MVP 3); gitleaks before the first push; Trivy, JaCoCo and k6 (final); CI workflow (once the human authorizes the first commit and push setup); clean-checkout run (final) |
| Git commit | None. Git status: 14 untracked entries on `main`, no commits. `.env` and `target/` are ignored. |
| Next action | ChatGPT review and human acceptance of MVP 1. The human provides the Git identity and authorizes the first commit. Then MVP 2. |

### AI-020 — MVP 1 acceptance and GitHub repository integration (pre-commit)
| Field | Value |
|---|---|
| Date / time | 2026-12-02 06:04:14 – 06:06:59 CST (machine clock), **2 min 45 s elapsed**, excluding human approval time |
| Phase / task | Phase 3: MVP 1 acceptance; repository integration |
| AI tool | ChatGPT (review of MVP 1 and verification that the GitHub repository was public and empty, as reported by the human); Claude Code 2.1.334 (Claude Opus 5.5) for integration |
| Prompt (sanitized summary) | "MVP 1 Acceptance and GitHub Repository Integration": verify the workspace and identity; check digest pinning and volume coverage; connect `origin` to the human-created public GitHub repository; inspect every staged file; run confidentiality and secret scans; update the log; stop before commit or push. |
| AI recommendation / contribution | <ul><li>**ChatGPT** reviewed the MVP 1 report, recommended acceptance, and verified that the GitHub repository was publicly accessible and empty (human-reported; not independently re-verified by Claude Code beyond `git ls-remote`).</li><li>**Claude Code** found that the PostgreSQL image was **not digest-pinned** (tag only in both Compose and Testcontainers, short of D-13). It pinned both to `postgres:18-alpine@sha256:0115267a…7e71`. Testcontainers 2.0.5 rejected the `name:tag@digest` form, treating `postgres:18-alpine` as the repository and failing its compatibility check, so all 23 tests errored. The fix uses Testcontainers' documented `asCompatibleSubstituteFor("postgres")`, and the build was re-verified.</li><li>Confirmed the named volume covers PGDATA.</li><li>Connected `origin`.</li><li>Staged the 28 files and scanned them.</li></ul> |
| Human disposition | **MVP 1: Accepted** by the human engineering owner, after ChatGPT recommended acceptance. AI-019 is therefore Accepted. Integration (this entry): **Accepted** (human, in the MVP 2 brief; see AI-023). Commit and push were approved and done. |
| Human decision rationale | Not recorded beyond the acceptance statement |
| Artifacts created / modified | **Modified:** `compose.yaml` (digest pin), `src/test/java/dev/shortener/TestcontainersConfiguration.java` (digest pin and compatible-substitute), `docs/ai-development-log.md`. **Git:** remote `origin` → `https://github.com/mginuga/ShortURL.git` (fetch and push); 28 files staged; **no commit**. |
| Validation evidence | <ul><li>Before: branch `main`, no commits, no remotes, identity unset (local and effective).</li><li>Image refs before: `postgres:18-alpine` (tag) in both places.</li><li>Image `PGDATA=/var/lib/postgresql/18/docker`; Compose mount `volume shorturl_pgdata -> /var/lib/postgresql`, which covers PGDATA.</li><li>`docker compose config --images` → `postgres:18-alpine@sha256:0115267a…7e71`.</li><li>`./mvnw verify` after the pin: **23 errors** (`IllegalStateException: Failed to verify that image … is a compatible substitute for 'postgres'`). After the fix: **23 tests, 0 failures, SpotBugs 0, BUILD SUCCESS** (06:04:59–06:05:45); the Testcontainers log shows "Creating container for image: postgres:18-alpine@sha256:0115267a…".</li><li>`git ls-remote origin` → no refs, exit 0, so the **remote is empty**.</li><li>Staged list: 28 files. `.env`, `target/`, `.idea/` and logs are not staged.</li><li>Confidentiality grep: no personal or machine identifiers (the one path match is already sanitized as `%USERPROFILE%`), no employer or assignment-source content (policy wording only), no credentials beyond the `.env.example` placeholder, and no transcript markers. The real `.env` password is absent from every candidate (checked without printing it).</li><li>**gitleaks v8.30.1** (Docker, digest `sha256:c00b6bd0…7f`) `dir` scan of the exported index: "scanned ~244 KB … **no leaks found**", exit 0.</li><li>**Positive control:** a fake `ghp_` token → "leaks found: 1", exit 1, so the scanner is effective.</li><li>Git history scan: not applicable (no commits). To be run with `gitleaks git` after the first commit and before pushing.</li></ul> |
| Rework | One cycle: the digest-pin syntax was incompatible with Testcontainers 2 and was fixed with `asCompatibleSubstituteFor`. |
| Blockers | Git identity: **resolved**. The human provided the name and the GitHub noreply email, and they are set repo-local only (global config untouched). **Explicit approval** is needed for the initial commit and for the push. GitHub push authentication has not been verified: no `gh`, and no stored GitHub credential in Git Credential Manager, so the first push will prompt through Git Credential Manager. |
| Git commit | `e2b9564` (`e2b95649223dd9b96c481486f7544a0bd2110ba7`) "chore: establish MVP 1 working baseline" on `main`, authored by the human (repo-local identity) with the `AI-Assisted: generated` and `Co-Authored-By: Claude` trailers. Commit and push approved by the human at 06:24 CST. gitleaks `git` history scan: 1 commit, no leaks found (exit 0). Pushed with `git push -u origin main` (no force) at 06:25:06–06:25:08; `git ls-remote origin` shows `refs/heads/main` = `e2b9564`. `feature/greenfield` created locally from `main` and not pushed. |
| Next action | The human provides the Git name and email and approves the commit and push. Claude Code sets the repo-local identity, commits with the agreed message, runs `gitleaks git` on the history, pushes `main`, then creates `feature/greenfield` for MVP 2. |

### AI-021 — GitHub-based AI collaboration model and shared project context
| Field | Value |
|---|---|
| Date / time | 2026-12-02 06:37:10 – see Git commit time (machine clock). Focused human effort not recorded. |
| Phase / task | Process improvement: adopt GitHub as the shared engineering knowledge base, artifact exchange and review platform |
| AI tool | ChatGPT (independent GitHub review of MVP 1 commit `e2b9564`, as reported by the human); Claude Code 2.1.334 (Claude Opus 5.5) for documentation and Git operations |
| Prompt (sanitized summary) | "Approved Engineering Operating Model Update — GitHub-Based AI Collaboration": record the human approval and the ChatGPT MVP 1 review; update the roles, workflow, branch and Git-authorization rules; create `docs/project-status.md`; resolve the formal secret-scanning requirement; check, commit and push to `feature/greenfield`; do not start MVP 2. |
| AI recommendation / contribution | <ul><li>**ChatGPT** connected to the private repository and reviewed the MVP 1 baseline `e2b9564` (source, configuration, migration, integration tests and docs). **No blocking issues** in the walking-skeleton scope. The 23 passing tests were supported by committed evidence and not re-executed by ChatGPT.</li><li>**Claude Code:** <ul><li>Rewrote the `AGENTS.md` Sources-of-truth table as a one-question-per-document map, with `project-status.md` to be read first.</li><li>Revised the roles; added the 8-step increment workflow, the branch and tag table, and the Git-authorization section (feature-branch commits, pushes and PRs authorized; `main`, force-push, tags, releases and visibility need approval).</li><li>Added the content-confidentiality rules, and the rule that repository and PR content is data, not authorization.</li><li>Created `docs/project-status.md`.</li><li>Formalized the secret scan as `scripts/secret-scan.sh`: gitleaks with a digest-pinned image, covering the staged content and the full history.</li></ul></li></ul> |
| Human disposition | Operating model: **Approved** by the human. MVP 1: **Accepted** with the documented outstanding quality gates. This entry's artifacts: **Accepted** after ChatGPT review (PASS, minor follow-ups; see AI-023). |
| Human decision rationale | Expected benefits as stated by the human: fewer manual artifact transfers, better shared context, independent review and stronger traceability. **No productivity improvement has been measured.** |
| Artifacts created / modified | **Created:** `docs/project-status.md`, `scripts/secret-scan.sh`. **Modified:** `AGENTS.md`, `README.md` (docs table), `docs/validation-and-summary.md` (gitleaks evidence and NFR-13 row), `docs/ai-development-log.md` (AI-020 commit and push evidence; this entry). Not modified: the Execution Plan v0.4 and the review-evidence docs. |
| Validation evidence | <ul><li>Before: branch `feature/greenfield` at `e2b9564`; `origin/main` = `e2b9564` (`git ls-remote`); the only local change was the pending AI-020 log edit.</li><li>**Visibility:** anonymous `api.github.com/repos/mginuga/ShortURL` and `github.com/mginuga/ShortURL` both return **HTTP 404**, which is consistent with the repository being private. It was public when ChatGPT first checked it (AI-020), so it has been made private since.</li><li>Secret-scan script result, confidentiality check and push: recorded in the Git commit and in the exit report. No application or configuration file changed, so no build re-run was required.</li></ul> |
| Rework | One cycle on `scripts/secret-scan.sh`. First run: exit 0 but "scanned ~0 bytes" for the staged content, because Git Bash's `/tmp` export path is not a Docker host path, so gitleaks scanned an empty mount (a false clean). Second run: setting `MSYS_NO_PATHCONV` before the export sent `git checkout-index` to `C:	mp`; the new guard caught it ("0 files … nothing staged to scan", exit 2). The two stray exports, including the control's fake token, were deleted. Fix: one `cygpath -m` host path for both the export and the mount, plus guards that fail on an empty export or a 0-byte scan. Final run: staged 30 files, ~263 KB scanned, no leaks; history 1 commit, no leaks; the fake-token positive control was detected (exit 1). The executable bit was set with `git update-index --chmod=+x`. |
| Blockers / risks | No blockers. `gh` is not installed, so creating PRs from Claude Code needs `gh` (installing it requires human approval) or the human opens the PR manually. |
| Git commit | The commit that adds this entry, on `feature/greenfield` |
| Next action | ChatGPT reviews this commit in GitHub. The human provides the MVP 2 implementation prompt. |

### AI-022 — Post-push secret scan of the published repository
| Field | Value |
|---|---|
| Date / time | 2026-12-02 06:45:38 – 06:45:45 CST (scan); recorded at about 06:47 |
| Phase / task | Quality gate: close out secret scanning for everything pushed so far |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | "Complete outstanding secret scanning if you have not done yet." |
| AI recommendation / contribution | The earlier pre-push scans covered the staged content and local history, but none had run against what GitHub actually holds after `7e2486f`. Scanned a fresh `--mirror` clone of `origin`, then deleted it. |
| Human disposition | **Accepted** (human, in the MVP 2 brief; see AI-023). ChatGPT considered secret scanning complete for this checkpoint. |
| Human decision rationale | Not recorded beyond the acceptance statement |
| Artifacts created / modified | `docs/ai-development-log.md` (this entry), `docs/project-status.md` (secret-scan gate row) |
| Validation evidence | Remote refs: `main` `e2b9564`, `feature/greenfield` `7e2486f`; 2 commits in total. <ul><li>(1) gitleaks v8.30.1 (digest-pinned) `git --log-opts="--all --full-history"` on the mirror: 2 commits, ~285 KB, **no leaks found**.</li><li>(2) `dir` scan of each branch's files: `main` 28 files and `feature/greenfield` 30 files, **no leaks found**.</li><li>(3) No `.env`, keys, credentials, `.idea/`, `target/` or `.log` path in any commit (only `.env.example`).</li><li>(4) The real local `.env` password appears in 0 commits (checked without printing it).</li><li>(5) No personal or machine identifiers in any commit's content.</li><li>(6) Every author and committer is the human's repository-local GitHub noreply identity.</li></ul> |
| Rework | None |
| Blockers / risks | None. Scope limit: gitleaks finds secrets; confidentiality of the prose was checked by the targeted greps above and by the per-file review in AI-020 and AI-021. The full-history confidentiality review before any public release remains open. |
| Git commit | The commit that adds this entry, on `feature/greenfield` |
| Next action | Wait for the MVP 2 implementation prompt |

### AI-023 — ChatGPT operating-model review; human acceptances; scanner follow-up
| Field | Value |
|---|---|
| Date / time | 2026-12-02. Scanner change and validation: 06:52–07:04 CST, inside the MVP 2 session (AI-024). Not separately timed. |
| Phase / task | Process checkpoint |
| AI tool | ChatGPT (independent GitHub review, as reported by the human); Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | ChatGPT's review of the operating-model updates through `482c3e3`: PASS with minor follow-ups, no blocking findings. The MVP 2 brief then accepted MVP 1, the operating model and the secret-scan checkpoint, and asked to fold the follow-ups into MVP 2. |
| AI recommendation / contribution | <ul><li>**ChatGPT** reviewed `AGENTS.md`, `project-status.md`, the AI log, `validation-and-summary.md`, `README.md` and `secret-scan.sh`. It inspected the script and the evidence but did not run the scanner. Recommendations: (1) explicit `--log-opts="--all --full-history"`; (2) record the review and get dispositions; (3) keep scanning before pushes; (4) keep the full-history confidentiality review as a release gate.</li><li>**Claude Code** added the explicit log options and validated them with a throwaway clone that had a fake token only on a branch HEAD cannot reach. **Finding:** the scan caught it **with and without** the new option (exit 1 both times), because gitleaks v8.30.1 already scans all refs by default. The change makes the behaviour explicit and protects it against a future default change; it does not alter today's results. Real-repo run: 3 commits scanned (all refs), no leaks.</li></ul> |
| Human disposition | AI-020, AI-021 and AI-022: **Accepted** (recorded in those entries). This entry: **Accepted** (MVP 3 brief, recorded in AI-025). |
| Human decision rationale | Not recorded beyond the acceptance statement |
| Artifacts created / modified | `scripts/secret-scan.sh` (explicit all-refs history scan); dispositions in AI-020 to AI-022; `docs/project-status.md` |
| Validation evidence | Side-branch control: new script exit 1, "4 commits scanned … leaks found: 1"; old script exit 1, same result. Real repository: "3 commits scanned … no leaks found", exit 0. |
| Rework | None |
| Git commit | Included in the MVP 2 commit (AI-024) |
| Next action | Recommendations (3) and (4) are ongoing: listed in `AGENTS.md` and `project-status.md` |

### AI-024 — Phase 3 MVP 2: core URL creation and redirect
| Field | Value |
|---|---|
| Date / time | 2026-12-02 06:49:46 – about 07:08 CST (machine clock), against a 25-minute target; the commit time in Git is authoritative. Focused human effort not recorded. |
| Phase / task | Phase 3, MVP 2: FR-01, FR-02, FR-03, FR-04, FR-05, FR-07 (`createdAt`), FR-09, FR-10 |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | "Phase 3 — MVP 2: Core URL-Shortening Functionality". Tasks T01–T05: validator; generator and repository with 3-attempt allocation; create API with config-based `shortUrl`; redirect GET/HEAD with ProblemDetail errors; unit and real-PostgreSQL tests, verify, Spotless, SpotBugs, secret scan, smoke; docs; commit and push to `feature/greenfield`; PR if available. No V1 changes, no new migrations, no analytics, no MVP 3. |
| AI recommendation / contribution | **Design, within the approved architecture:** <ul><li>`validation.UrlValidator`: checks length first, rejects illegal code points (whitespace, ISO controls, Unicode format characters such as bidi overrides and zero-width characters, and lone surrogates), parses strictly with `java.net.URI`, checks user info on the raw authority, requires an LDH or punycode host or an IPv6 literal, and accepts ports 1–65535. Never trims or fetches.</li><li>`domain`: `ShortCode`; `ShortCodeGenerator`, an interface **only** as the approved test seam; `SecureRandomShortCodeGenerator`; `Link.redirectUri()` built with `URI#toASCIIString`.</li><li>`persistence.LinkRepository` on `JdbcClient` with `INSERT … ON CONFLICT (short_code) DO NOTHING RETURNING id`.</li><li>`service.LinkService` (3 attempts, `Clock` truncated to µs) and `RedirectService` (regex check before any lookup).</li><li>`api`: two controllers, with HEAD mapped explicitly next to GET; `ApiExceptionHandler` extends `ResponseEntityExceptionHandler` for the framework-native 400/404/405/415 and adds 400 (invalid URL), 404, 503 (the 4 approved exceptions plus exhaustion) and 500, with fixed detail strings and category-only logs.</li><li>Root: `AppProperties`, which checks `app.base-url` at startup, and a `Clock` bean.</li></ul> **Tests:** `IntegrationTest` base class so every integration test shares one context and container; `ScriptedShortCodeGenerator` seam; fixed `Clock` in a non-UTC zone; `@MockitoSpyBean LinkRepository` to verify no lookup and inject database failures; raw-socket request for the spoofed `Host`. **Mockito JDK 25 warning fixed** with `-javaagent` (Boot-managed dependency and Surefire plugins). |
| Human disposition | **Accepted** (ChatGPT: no blocking defects; merged via PR #1 as `2721529`; HD-01 and HD-02 accepted; see AI-025) |
| Human decision rationale | Pending |
| Artifacts created / modified | **Main (created):** `AppProperties`, `api/{ApiExceptionHandler, CreateLinkRequest, CreateLinkResponse, LinkController, RedirectController}`, `domain/{Link, LinkNotFoundException, SecureRandomShortCodeGenerator, ShortCode, ShortCodeExhaustedException, ShortCodeGenerator}`, `persistence/LinkRepository`, `service/{LinkService, RedirectService}`, `validation/{InvalidUrlException, UrlValidator}`. **Main (modified):** `UrlShortenerApplication` (Clock bean, properties scan), `application.yml` (Tomcat response-header size). **Test (created):** `IntegrationTest`, `IntegrationTestBeans`, `ScriptedShortCodeGenerator`, `LinkApiIntegrationTests`, `AppPropertiesTests`, `domain/DomainTests`, `service/{LinkServiceTests, RedirectServiceTests}`, `validation/UrlValidatorTests`. **Test (modified):** `WalkingSkeletonIntegrationTests` (extends the shared base; all 23 test methods unchanged). **Build:** `pom.xml` (Mockito agent, SpotBugs filter), `spotbugs-exclude.xml`. **Docs:** `README.md`, `docs/project-status.md`, `docs/validation-and-summary.md`, this log. V1 migration unchanged; no new migration; no new dependency. |
| Validation evidence | <ul><li>`./mvnw verify` (07:02:21–07:03:04): **166 tests, 0 failures, 0 errors, 0 skipped**: 98 unit + 68 integration (45 API + 23 MVP 1). `spotless:check` clean. SpotBugs `BugInstance size is 0` after one narrow suppression. BUILD SUCCESS. 0 Mockito or JVM agent warnings in the log.</li><li>Runtime smoke (07:03–07:04): health UP; create 201 with relative `Location`; redirect 302 with `no-store`; repeated destination gives distinct codes; invalid URL 400; unknown and malformed codes 404; HEAD 302; spoofed `Host` ignored; non-ASCII destination stored unchanged and redirected ASCII-safe; 405, 415 and malformed JSON 400. The log has no destinations. Full table in `docs/validation-and-summary.md`.</li><li>Secret scan before commit: see the Git commit.</li></ul> |
| Rework | <ol><li>**Defect found by the tests:** a 2,048-character non-ASCII URL → about 12 KB `Location` → Tomcat 8 KB header buffer → **500**. Fixed with a 24 KB limit plus a worst-case test. **The first fix used `server.max-http-response-header-size`, which Boot 4 silently ignores;** the tests still failed, and the correct key is `server.tomcat.max-http-response-header-size`.</li><li>Spring 7 omits a null `ProblemDetail.type`; AC-10.1 requires it, so it is now set explicitly to `about:blank`, including on framework-generated errors.</li><li>Test bugs: a multiline `\r$` regex (Java's `$` matches before the whole `\r\n`) and two scripted edits that did not apply; fixed with the editor.</li><li>SpotBugs found 2 `EI_EXPOSE_REP2` (injected singleton repository), suppressed narrowly; **needs human acceptance (H-12)**.</li><li>Smoke: the first non-ASCII request returned no code because the JSON was passed as a Git Bash argument; resent as a UTF-8 file, pass.</li><li>Docs: two AC-matrix counts were wrong (53→51, 9→8) and were corrected against the Surefire XML reports.</li></ol> |
| Deviations from the approved design | <ul><li>`server.tomcat.max-http-response-header-size: 24KB`: a configuration addition so AC-02.1 (ASCII-safe `Location`) and AC-05.3 (2,048 accepted) hold together. **Needs human acceptance.**</li><li>Unicode format characters (category Cf) and lone surrogates are rejected as "control characters": a stricter reading of AC-05.1.</li><li>Hosts with a trailing dot (`example.com.`) are rejected (empty label).</li><li>Nothing else deviates. No new dependency: the dependency and Surefire plugins are Boot-managed.</li></ul> |
| Limitations | No analytics (redirects are not counted). Smoke data is disposable. The real DB-outage timing, 100-way concurrency and the privacy sentinel test are in MVP 3. Proxies with 8 KB header limits may reject the largest redirects. |
| Git commit | The `feat: implement core URL creation and redirect functionality` commit on `feature/greenfield` |
| Next action | ChatGPT GitHub review; human acceptance including the two flagged items; then the MVP 3 prompt |

### AI-025 — MVP 2 acceptance, PR #1 merge and the AI-DLC assurance refinement
| Field | Value |
|---|---|
| Date / time | 2026-12-02. PR #1 was merged by the human at 07:10:23 CST (GitHub). Recorded during MVP 3 (AI-026). |
| Phase / task | Process checkpoint between MVP 2 and MVP 3 |
| AI tool | ChatGPT (independent review, as reported by the human); Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | <ul><li>The MVP 3 brief records ChatGPT's MVP 2 review: no blocking implementation defects.</li><li>Human decisions: **HD-01** accepts the 24 KB Tomcat response-header setting, with the documented proxy/header compatibility risk. **HD-02** accepts the narrow `EI_EXPOSE_REP2` SpotBugs suppression.</li><li>A separate process brief refines AI-DLC assurance: ChatGPT as independent assurance agent across AV-01 to AV-06; ChatGPT-authored tests with attribution; JUnit/Testcontainers only; never weaken assertions; classify material events; the testing cadence; the 5-minute / 3-attempt rule; time categories; a manual acceptance suite of about 10 scenarios. These are to be folded into the docs at the next checkpoint.</li></ul> |
| AI recommendation / contribution | <ul><li>Claude Code synced the repository: `origin/main` = `2721529`, the merge of PR #1, with parents `e2b9564` and `81f4111`. Local `main` and `feature/greenfield` were fast-forwarded to it, with the same tree as `81f4111`. No history rewrite.</li><li>The assurance refinement was added to `AGENTS.md` as a new "Independent assurance (AI-DLC)" section, with no other rule changes, and applied in MVP 3: mutation checks, an event classification and a manual suite.</li></ul> |
| Human disposition | MVP 2 (AI-024): **Accepted** and merged via PR #1, with HD-01 and HD-02. AI-023: **Accepted**. This entry: **Accepted** (closure brief, AI-027). |
| Human decision rationale | HD-01: the 24 KB header keeps AC-02.1 and AC-05.3 compatible; the proxy risk is documented. HD-02: the suppression is narrow (injected singleton repository). |
| Artifacts created / modified | `AGENTS.md` (assurance section); `docs/project-status.md` |
| Validation evidence | `git log` shows merge `2721529` on `origin/main` (PR #1). No ChatGPT review document is committed; the findings are as relayed by the human. |
| Rework | None |
| Git commit | Included in the MVP 3 commit (AI-026) |
| Next action | MVP 3 |

### AI-026 — Phase 3 MVP 3: analytics, read APIs, OpenAPI and container runtime
| Field | Value |
|---|---|
| Date / time | 2026-12-02 07:13:22 CST until the commit (machine clock), against a 25-minute target. **Active session: 07:13:22–about 07:27** (code, tests, runtime, exit verify, most docs; about 14 min, within target), then an **idle gap of about 2 h 39 min** while the human was on a break (the session waited for them; no work was done), then **10:05–the commit** (finishing the docs, the confidentiality check, the secret scan at 10:06:18–10:06:30, the commit). Wall-clock total from start to commit is about 2 h 55 min, dominated by the break; it is not effort. The Git commit time is authoritative. Focused human effort: not recorded. |
| Phase / task | Phase 3, MVP 3: FR-06, FR-07 (`lastAccessedAt`), FR-14, FR-11, AC-03.4, AC-04.1, AC-10.4, NFR-04 |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | "Phase 3 — MVP 3: Analytics and Greenfield Completion". <ul><li>T02: atomic analytics with the CTE.</li><li>T03: details and analytics read APIs.</li><li>T04: tests for analytics correctness, concurrency, failure isolation, real DB outage and privacy.</li><li>T05: OpenAPI, docs, Dockerfile/Compose, smoke and persistence.</li></ul> Then the gates, a commit and push to `feature/greenfield`, and a PR or compare link. No expiry, no V2, no abuse controls; never delete the volume; no extra Actuator exposure. |
| AI recommendation / contribution | <ul><li>**Analytics** (`LinkRepository.recordRedirect`): one CTE statement, `UPDATE short_link … total+1, GREATEST(last_accessed_at, :ts) … RETURNING id` followed by an `INSERT … ON CONFLICT DO UPDATE` on `link_daily_stat`. No outer transaction. The time comes from one `Clock` instant truncated to µs, and the UTC date is derived from that same instant in Java.</li><li>**`RedirectService`:** counts only when the controller passes `GET`, so HEAD is never counted. Unknown and malformed codes throw before recording. Any recording exception is caught: the redirect is still returned, the `shortener.analytics.failures` counter is incremented, and the warning carries only the code and a category (`timeout`, `data_access` or `internal`).</li><li>**Reads:** the details and analytics queries are single statements (the analytics query is a `LEFT JOIN`, ascending by date). Malformed codes return 404 without a lookup. `status` is always `ACTIVE` until brownfield.</li><li>**OpenAPI:** springdoc 3.1.1 (approved stack, architecture §2), with explicit `springdoc` settings and `show-actuator: false`. Controllers are annotated with counting semantics and error responses.</li><li>**Runtime:** a multi-stage `Dockerfile` (digest-pinned Temurin 25, non-root user, healthcheck), `.dockerignore` (excludes `.env`), and a Compose `app` service under an opt-in profile so the existing database-only workflow is unchanged. `scripts/smoke.sh` covers the endpoints, app restart, DB recreate with the volume kept, and DB stop/start timing.</li><li>**Tests:** a `MutableClock` replaces the fixed test clock (reset before each test); concurrency uses virtual threads behind a start latch; failure isolation uses a real `SELECT … FOR UPDATE` lock from a second connection plus the 2 s `statement_timeout`; the outage test uses a real container pause through the Testcontainers Docker client, with unpause in `finally`; privacy uses `OutputCaptureExtension` with synthetic sentinels.</li></ul> |
| Human disposition | **Accepted** (closure brief, AI-027): ChatGPT PASS with documented limitations; HD-03, HD-04 and HD-05; merged via PR #2 as `fe7370a9`, tagged `v0.1-greenfield` |
| Human decision rationale | Pending |
| Artifacts created / modified | **Main (created):** `domain/{LinkStatus, LinkDetails, LinkAnalytics}`, `api/LinkResponses`. **Main (modified):** `persistence/LinkRepository`, `service/{LinkService, RedirectService}`, `api/{LinkController, RedirectController}`, `application.yml` (springdoc). **Test (created):** `MutableClock`, `AnalyticsIntegrationTests`, `ResilienceIntegrationTests`, `PrivacyIntegrationTests`, `OpenApiIntegrationTests`. **Test (modified):** `IntegrationTest` (helpers, clock reset), `IntegrationTestBeans` (mutable clock), `service/RedirectServiceTests`. **Build/runtime:** `pom.xml` (springdoc 3.1.1), `Dockerfile`, `.dockerignore`, `compose.yaml` (`app` profile), `scripts/smoke.sh`. **Docs:** `README.md`, `AGENTS.md` (AI-025), `docs/project-status.md`, `docs/validation-and-summary.md`, this log. No migration changes; V1 untouched. |
| Validation evidence | <ul><li>Targeted runs: service unit tests 07:16:17–07:16:33 (18 tests, pass); new integration classes 07:19:07–07:20:07 (18 tests, pass, first attempt).</li><li>Mutation checks (reverted, grep-verified): counting HEAD fails the not-counted test; logging the exception message fails the privacy test.</li><li>Image build 07:21:55–07:22:52; Compose up and `scripts/smoke.sh` 07:22:58–07:23:38, exit 0.</li><li>**Exit regression run** `./mvnw verify` 07:24:05–07:25:14: **187 tests, 0 failures/errors/skipped**; Spotless clean; SpotBugs 0. The 166-test baseline is kept.</li><li>Measurements: lock timeout → 302 in 2,024–2,045 ms. Paused DB → 503 in 5,011–5,049 ms. Stopped DB → 503 in 2,100–2,169 ms. Recovery after a pause: 9–13 ms; after a stop: 115 ms.</li><li>The container log has 0 destination mentions. Full detail: `docs/validation-and-summary.md` § MVP 3.</li><li>Secret scan (`scripts/secret-scan.sh`, 10:06:18–10:06:30): staged content 69 files, about 422 KB scanned, no leaks; history 4 commits (all refs), no leaks; exit 0. Confidentiality grep of the added lines: 2 benign hits (an env-variable reference and the phrase "confidentiality review").</li></ul> |
| Time breakdown (machine clock, approximate from command timestamps) | <ul><li>Implementation (main code, tests, Docker files, docs): most of the session, not separated per minute.</li><li>Test execution: 16 s unit, 60 s integration, about 25 s for the 2 mutation runs, 69 s for the exit verify.</li><li>Image build: 57 s. Smoke: 40 s.</li><li>Debugging and rework: about 0 for code; doc tooling issues below.</li><li>Environment overhead: Temurin image pull 18 s.</li><li>Human intervention: none during implementation.</li><li>Independent review: not yet.</li><li>Total elapsed: see the date/time row (wall clock dominated by a human break).</li></ul> |
| AI-DLC event classification | <ul><li>**Ambiguous requirement / human decision:** paused-DB 503 latency of about 5.02 s is marginally above the 5 s local target (AC-10.4 is a target to measure, not a guarantee). Not tuned, because changing `socketTimeout` is a configuration decision. Flagged for the human.</li><li>**Test-design correction (before the first run):** the privacy test first included a malformed-code 404 body among the "error bodies". RFC 9457 `instance` echoes the request path, which is the caller's own input, so that body is now checked only for the logs. This is documented in the test and is not a weakened assertion on stored destinations.</li><li>**Environmental (tooling):** one shell heredoc with quotes failed to parse (nothing written); redone through a file. Same class as earlier entries.</li><li>No confirmed AI hallucination this increment. springdoc 3.1.1 resolved and worked with Boot 4.1.3 on the first build. The predicted SpotBugs `EI_EXPOSE_REP2` on the new `Clock`/`Counter` fields did **not** occur, and no new suppression was added.</li></ul> |
| Deviations from the approved design | <ul><li>Compose `app` service is behind an opt-in profile, keeping `docker compose up` database-only.</li><li>Swagger UI and `/v3/api-docs` are public on the app port (FR-11).</li><li>AC-07.3 is proven deterministically (out-of-order timestamps), not by a timing race.</li></ul> |
| Limitations | Single instance; analytics failures lose that count. The paused-DB latency is about the 5 s target. JaCoCo, Trivy, k6, CI and a clean-checkout run are outstanding. Smoke data is disposable. |
| Git commit | The `feat: complete greenfield analytics, API docs and runtime` commit on `feature/greenfield` |
| Next action | ChatGPT AI-DLC review (AV-01 to AV-06); human acceptance, merge decision and `v0.1-greenfield` tag decision |

### AI-027 — Greenfield acceptance, independent review record and `v0.1-greenfield` tag
| Field | Value |
|---|---|
| Date / time | 2026-12-02 10:14:30 CST until the closure commit (machine clock); 5-minute timebox where practical |
| Phase / task | Phase 3 closure: greenfield acceptance (MVP 1–3) |
| AI tool | ChatGPT (independent GitHub AI-DLC review, as reported by the human); Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | "Phase 3 — Greenfield Acceptance and Closure". <ul><li>The human accepts MVP 3 at `39ab204`, accepts AI-025 and AI-026, and records HD-03, HD-04 and HD-05.</li><li>The human relays ChatGPT's review.</li><li>Tasks: record the actual review and merge sequence; update the docs; record the PR #2 checklist equivalent; compare MVP 1–3 times; add the final-validation follow-ups; scan; tag `v0.1-greenfield` after verifying the baseline; report.</li><li>Constraints: no new functionality, no schema changes, no full regression for doc-only changes, repository stays private, no Scenario B.</li></ul> |
| **Actual sequence (from Git and the brief)** | <ol><li>10:06:55: Claude Code commits `39ab204` and pushes it to `feature/greenfield`.</li><li>10:11:17: the human (`mginuga`) merges PR #2 into `main` as `fe7370a9` (parents `2721529` and `39ab204`).</li><li>Then the human relays ChatGPT's review and the acceptance decisions in the closure brief, received by Claude Code by 10:14:30.</li></ol> **The merge preceded the recorded acceptance.** The time ChatGPT ran its review is **not recorded**, so this log does **not** claim the review came before the merge. ChatGPT reviewed the source, configuration, PR and committed evidence but **did not execute the tests** (AV-05 qualification). |
| Independent review (ChatGPT) | **PASS with documented limitations.** <ul><li>AV-01 requirements fidelity: PASS.</li><li>AV-02 AI assumptions and hallucinations: PASS.</li><li>AV-03 test effectiveness: PASS.</li><li>AV-04 security and privacy: PASS with documented limitations.</li><li>AV-05 evidence integrity: PASS with qualifications (no independent test execution).</li><li>AV-06 human accountability: decisions below.</li></ul> No blocking implementation defects. |
| Human decisions | <ul><li>**HD-03:** the paused-database 503 time of 5,011–5,049 ms is accepted as a documented limitation against the provisional 5 s target. The connection and socket timeouts stay unchanged.</li><li>**HD-04:** unauthenticated Swagger UI and OpenAPI docs are accepted for the local-only prototype.</li><li>**HD-05:** deterministic out-of-order timestamp testing is sufficient evidence for AC-07.3.</li><li>AI-025 and AI-026 are accepted.</li><li>The `v0.1-greenfield` tag is approved after baseline verification.</li></ul> |
| AI recommendation / contribution | <ul><li>**Baseline verification:**<ul><li>`origin/main` = `fe7370a9`, and its tree `2f2f7aa…` is **identical** to the reviewed `39ab204`.</li><li>69 tracked files. No `.env`, keys, logs, build output or IDE files. `.env.example` holds only a placeholder password.</li><li>The documents flagged by the name check are the approved baseline and review documents, committed since `e2b9564`.</li><li>The secret scan of this tree and of all history passed at 10:06 (4 commits, no leaks).</li></ul></li><li>**Tag:** the annotated tag `v0.1-greenfield` (tag object `1a0ef36d`) points to **commit `fe7370a9c0f13c0e679241e384428753f225eeb0`** and was pushed to `origin`. It was created before this closure-docs commit, so the tagged tree does not contain this entry; that is deliberate, because the tag marks the reviewed and accepted code.</li><li>**PR #2 checklist:** recorded retrospectively in `docs/validation-and-summary.md` § Greenfield acceptance. `gh` is not installed, so the PR body could not be edited.</li><li>**Follow-ups** FV-01 to FV-04 were added to the final-validation gates.</li></ul> |
| Correction to AI-026 | AI-026 gives the 2 mutation runs as "about 25 s". That was **not a measured wall time**: the command recorded no timestamps, and the only measured figure is the Surefire class time (15.33 s for `AnalyticsIntegrationTests` in that run). Correct value: **not recorded**. Classification: unsupported timing statement, corrected by Claude Code. |
| Human disposition | MVP 3, AI-025 and AI-026: **Accepted** (this brief). This entry: Pending. |
| Human decision rationale | As stated in HD-03 to HD-05 |
| Artifacts created / modified | Tag `v0.1-greenfield`; `docs/ai-development-log.md`, `docs/project-status.md`, `docs/validation-and-summary.md`, `README.md` |
| Validation evidence | <ul><li>`git rev-parse v0.1-greenfield^{commit}` = `fe7370a9…`.</li><li>`git ls-remote --tags origin` shows `refs/tags/v0.1-greenfield^{}` at `fe7370a9…`.</li><li>Tree equality checked with `git rev-parse`.</li><li>No regression run: doc-only change, per the brief.</li><li>Secret scan before the docs push: see the closure commit.</li></ul> |
| Rework | None |
| Git commit | The `docs: record greenfield acceptance and v0.1-greenfield closure` commit on `feature/greenfield` (needs a PR to reach `main`) |
| Next action | Scenario B only when separately instructed |

#### Execution-time comparison, MVP 1–3 (machine clock; no productivity claim)
| | MVP 1 | MVP 2 | MVP 3 |
|---|---|---|---|
| Target | 20 min | 25 min | 25 min |
| Claude Code active session (start → implementation complete) | 05:45:55–05:53:33: **7 min 38 s** | 06:49:46–07:07:19 (commit): **about 17 min 33 s** | 07:13:22–about 07:27, plus 10:05–10:06:55: **about 16 min** |
| Idle (waiting on the human) inside the session | None recorded | None recorded | **About 2 h 38 min** (human break) |
| Wall clock, start → commit | Not comparable: MVP 1 was committed later, at 06:24:54, in the GitHub-integration step | About 17 min 33 s | About 2 h 53 min 33 s |
| Machine execution: full `./mvnw verify` runs | 2 (45 s, 44 s) | 4 (51 s, 40 s, 44 s, 43 s) | 1 exit run (69 s) + 4 targeted (16 s, 60 s, 2 mutation runs not recorded) |
| Other machine time | Not recorded | Not recorded | Image build 57 s; smoke 40 s; secret scans about 12 s × 2; image pull 18 s |
| Tests at exit | 23 | 166 | 187 |
| Debugging / rework | 1 formatting cycle | 6 items (AI-024) | No code defects; 1 test-design correction before the first run; 1 doc tooling retry |
| Human effort | Not recorded | Not recorded | Not recorded |
| Independent review (ChatGPT) | Not recorded | Not recorded | Not recorded (ran no tests) |
| Human merge | No PR (direct baseline commit, approved) | PR #1 at 07:10:23 | PR #2 at 10:11:17 |

Notes:
- These are single observations of different scopes, so they show no trend and **support no productivity claim**.
- MVP 3's active time is the gap between command timestamps; its end is approximate.
- Wall-clock figures include human waiting and are not effort.

### AI-028 — Scenario B: brownfield assessment and behaviour-preserving refactor
| Field | Value |
|---|---|
| Date / time | 2026-12-02 10:30:33 CST until the refactor commit (machine clock); part of the 35-minute Scenario B timebox |
| Phase / task | Scenario B, B-T01 (assessment and traceability) and B-T02 (refactor) |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5); ChatGPT independently reviewed the assessment (as reported by the human) |
| Prompt (sanitized summary) | "Scenario B — Brownfield Enhancement: Link Expiry". Accept the read-only assessment: B01–B08, B10 and B11 accepted, B09 deferred. Record the assessment, then refactor with no behaviour change before any expiry work, in a separate commit. |
| Baseline verification | <ul><li>`v0.1-greenfield^{commit}` = `fe7370a9` = `origin/main`. Tree `2f2f7aa…` is identical to the reviewed `39ab204`.</li><li>187-test baseline evidence is in `docs/validation-and-summary.md` (MVP 3).</li><li>`feature/brownfield` was created from `26ea4ea` (the tag plus 4 closure doc files, no code change) so that the AI log stays in order.</li></ul> |
| AI recommendation / contribution | <ul><li>**B-T01:** `docs/scenarios.md` (new): baseline, the 11 findings with dispositions, impacted components, migration and compatibility risks, the refactor/feature split, scope and deferrals. The findings are classified as **prospective change-impact findings**: not defects in the greenfield baseline and not AI hallucinations.</li><li>**B01:** `RedirectService.redirect` reads the `Clock` once (µs) and passes that decision instant to analytics recording. `resolve` became private (no other callers).</li><li>**B04:** status is computed in one place (`LinkService.statusAt`, still always `ACTIVE`). The details and analytics service methods return `WithStatus<T>`, and the controller no longer hard-codes `ACTIVE`. `create` uses the same `now()` helper.</li><li>**B05:** `LinkRepository.LINK_COLUMNS` is shared by the redirect lookup and the details read.</li><li>**B07:** test `HttpClient` connect timeout of 10 s; a 30 s timeout on every helper request; `runConcurrently` waits are bounded (60 s); the concurrent reader stops in `finally` with a bounded join (30 s), is interrupted otherwise, and the test asserts it terminated.</li><li>**B06/B08:** `MigrationRegressionTests` creates a throwaway database per test in the shared container (dropped `WITH (FORCE)` afterwards) and migrates it with the Flyway API to an exact target. The V1-only evidence is in place.</li><li>**B11 / FV-04:** a new real-database test. With the row lock held, `recordRedirect` raises **`org.springframework.dao.QueryTimeoutException` with SQLSTATE 57014**, and the redirect logs `category=timeout`. FV-04 is closed.</li></ul> |
| Human disposition | Pending |
| Human decision rationale | Pending |
| Artifacts created / modified | `docs/scenarios.md` (new); main: `service/{RedirectService, LinkService, WithStatus (new)}`, `api/LinkController`, `persistence/LinkRepository`; test: `IntegrationTest`, `AnalyticsIntegrationTests`, `ResilienceIntegrationTests`, `MigrationRegressionTests` (new) |
| Validation evidence | <ul><li>Targeted run 10:34:33–10:35:37: 35 tests pass. Evidence lines: lock timeout → 302 in 2,029 ms; `QueryTimeoutException sqlState=57014`; paused DB → 503 in 5,007–5,046 ms.</li><li>**Refactoring checkpoint** `./mvnw verify` 10:35:42–10:36:54: **189 tests, 0 failures/errors/skipped**. Spotless clean; SpotBugs 0; BUILD SUCCESS.</li><li>No baseline assertion was weakened or changed. The only edits to baseline tests are structural: reader cleanup, bounded waits, the shared lock helper, and removing a now-redundant explicit timeout.</li></ul> |
| Rework | None |
| Git commit | `refactor: prepare existing URL shortener for expiry and improve test reliability` on `feature/brownfield` |
| Next action | B-T03: V2 and expiry |

### AI-029 — Scenario B: Flyway V2 and backward-compatible link expiry
| Field | Value |
|---|---|
| Date / time | 2026-12-02 10:37:23 (after the refactor commit) until the feature commit, CST machine clock. The whole of Scenario B started at 10:30:33, against a 35-minute timebox. |
| Phase / task | Scenario B, B-T03 (V2 and FR-08), B-T04 (assurance), B-T05 (gates and handoff) |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | Implement FR-08 (AC-08.1 to AC-08.6) with an additive V2. Normalize to UTC µs before comparing. 400 for malformed or not-later expiry; unexpected constraint violations stay 500. One expiry rule (`now >= expiresAt`). Expired GET and HEAD → 410, not counted; details and analytics 200 with `EXPIRED`. Same instant for expiry and analytics. A migration regression in an isolated database; boundary tests on the clock; a mutation; docs; a separate feature commit; push; no merge or tag. |
| AI recommendation / contribution | <ul><li>**V2** `V2__add_link_expiry.sql`: `ADD COLUMN expires_at TIMESTAMPTZ NULL` plus the named CHECK `ck_short_link_expires_after_created`. No default, backfill, index or stored status. V1 is untouched.</li><li>**Domain:** `LinkStatus.EXPIRED` and `LinkStatus.at(expiresAt, decisionInstant)`, the single rule used by the redirect, details and analytics paths. `expiresAt` was added to `Link`, `LinkDetails` and `LinkAnalytics`. New `LinkExpiredException` → 410.</li><li>**Validation:** `ExpiryParser` (`ISO_OFFSET_DATE_TIME`, never trimmed, UTC, truncated to µs, upper bound at the PostgreSQL storable maximum) and `InvalidExpiryException` with fixed details.</li><li>**Service:** `create(url, expiresAt)` compares the truncated expiry with the truncated `createdAt`. `RedirectService` checks expiry with the decision instant before any recording, so HEAD is also 410.</li><li>**Persistence:** `expires_at` in the insert, in `LINK_COLUMNS` (redirect and details reads) and in the analytics read. B09 is still deferred: the analytics row map gained only an explicit `Timestamp`/`OffsetDateTime` conversion.</li><li>**API:** nullable `expiresAt` on the create request and response and on details; a 410 handler; OpenAPI 410 on GET and HEAD; schema descriptions.</li><li>**Tests:** see `docs/validation-and-summary.md` § Scenario B.</li></ul> |
| Human disposition | Pending (ChatGPT AV-01 to AV-06 review, then human acceptance) |
| Human decision rationale | Pending |
| Artifacts created / modified | **Main (new):** `db/migration/V2__add_link_expiry.sql`, `domain/LinkExpiredException`, `validation/{ExpiryParser, InvalidExpiryException}`. **Main (modified):** `domain/{Link, LinkDetails, LinkAnalytics, LinkStatus}`, `persistence/LinkRepository`, `service/{LinkService, RedirectService}`, `api/{ApiExceptionHandler, CreateLinkRequest, CreateLinkResponse, LinkController, LinkResponses, RedirectController}`. **Test (new):** `ExpiryIntegrationTests`, `validation/ExpiryParserTests`, `domain/LinkStatusTests`. **Test (modified):** `MigrationRegressionTests` (V1 → V2), `WalkingSkeletonIntegrationTests` (V2-aware), `RedirectServiceTests` (+3), plus mechanical signature updates. **Docs:** `README.md`, `docs/architecture.md` (as-built notes), `docs/scenarios.md`, `docs/project-status.md`, `docs/validation-and-summary.md`, this log. |
| Validation evidence | <ul><li>Targeted run 10:41:22–10:42:00: 86 of 87 pass. The 1 failure was a test-design defect (below). After the fix, the migration tests pass (10:42:46).</li><li>Mutations at 10:42:53–10:43:26 (boundary: 4 failures) and about 10:43:30 (truncation: 2 failures). Both reverted and grep-verified.</li><li>**Final regression** `./mvnw verify` 10:44:28–10:45:45: **230 tests, 0 failures/errors/skipped**; Spotless clean; SpotBugs 0. Evidence lines unchanged from greenfield: lock timeout → 302 in 2,011 ms; paused DB → 503 in 5,009–5,034 ms (HD-03).</li><li>Secret scan before the push: see the commit.</li></ul> |
| AI-DLC event classification | <ul><li>**Prospective change-impact findings (B01–B11):** addressed as recorded in `docs/scenarios.md`. None is a greenfield defect.</li><li>**Test-design defect (caught on the first run, fixed):** the migration test compared `last_accessed_at::text` with a UTC string. The isolated connection inherits the JVM zone (America/Chicago), so it rendered `07:00:00-05`, which is the same instant. Fixed by comparing instants in SQL; the assertion is not weakened.</li><li>**Test-design correction (before the first run):** the MALFORMED detail text contained an example timestamp that matched a test input, which would have made the "never echo the input" check fail falsely. Fixed in the message (no example), not in the test.</li><li>**Environment / tooling:** a `perl` replacement wrote a literal `\n` into a README example; fixed with the editor.</li><li>**Confirmed AI hallucinations:** none. Assumptions that held: Flyway's `target()` API; pgJDBC returns `Timestamp` for `timestamptz` in column maps (handled for both types anyway); Jackson rejects or coerces a numeric `expiresAt` to a 400 (tested).</li></ul> |
| Assumptions and decisions for the human | <ol><li>**Additive response fields:** create and details now include a nullable `expiresAt` (always present, null when unset). The architecture listed it only on the request; this was inferred from "include expiry in applicable response contracts". Analytics carries only `status`.</li><li>**Storable upper bound:** `expiresAt` later than PostgreSQL's maximum `timestamptz` (294276 AD) returns 400 (`OUT_OF_RANGE`) rather than a database 500. This is a representability limit, not a business horizon (H-06 is unchanged).</li><li>**Empty string** `""` is rejected as malformed; only an omitted or JSON-null `expiresAt` means "no expiry".</li><li>**Lower-case `t`/`z`** is accepted, because the JDK ISO parser is case-insensitive (RFC 3339 allows it).</li><li>**Branch base:** `26ea4ea` (the tag plus closure docs, no code change) rather than the bare tag, to keep the AI log in order.</li></ol> |
| Rejected alternatives | <ul><li>Typing `expiresAt` as `OffsetDateTime` in the request: Jackson would accept epoch numbers and produce framework parse errors.</li><li>Storing a status column (forbidden by ADR-5).</li><li>An index on `expires_at` (no query needs it; YAGNI).</li><li>Mapping a CHECK violation to 400 (it would disguise a programming defect, B03).</li><li>A second Testcontainers container for migrations (slower; a database per test in the shared container is isolated enough).</li></ul> |
| Time (machine clock) | <ul><li>Scenario B: 10:30:33 → feature commit; see the Git time. Within the 35-minute timebox if committed by 11:05.</li><li>Refactor phase: 10:30:33–10:37:22 (about 6 min 50 s, including 2 test runs: 64 s targeted and 72 s verify).</li><li>Feature phase: 10:37:23 onward: targeted 38 s, migration re-run about 40 s, mutation runs 33 s and about 30 s, final verify 77 s.</li><li>Debugging and rework: 1 test-design fix (about 1 min).</li><li>Human intervention: none.</li><li>Independent review: pending.</li><li>Focused human effort: not recorded.</li></ul> |
| Limitations | <ul><li>Runtime smoke against Compose was not re-run. The local `pgdata` volume (smoke data only) will be migrated to V2 the first time the app starts from this branch; this is additive, and the volume must still never be deleted.</li><li>Expired links stay readable indefinitely (no cleanup; in scope).</li><li>FV-01, FV-02 and the final gates (JaCoCo, Trivy, k6, CI, clean checkout, full-history confidentiality review) remain open. FV-03 and FV-04 were closed in AI-028.</li></ul> |
| Git commit | `feat: add backward-compatible link expiry with Flyway V2 migration` on `feature/brownfield` |
| Next action | ChatGPT AI-DLC review (AV-01 to AV-06) of `e29f447` and the feature commit; human acceptance; then the merge and `v0.2-brownfield` decisions |

### AI-030 — Scenario B independent assurance follow-up (BR-01 to BR-04)
| Field | Value |
|---|---|
| Date / time | 2026-12-02 10:53:23 CST until the follow-up commit (machine clock); 5–8 minute timebox where practical |
| Phase / task | Scenario B assurance remediation |
| AI tool | ChatGPT (independent GitHub review of `e29f447` and `2f944eb`, as reported by the human); Claude Code 2.1.334 (Claude Opus 5.5) |
| Independent review (ChatGPT) | **Conditional PASS.** No major architectural or migration defects. ChatGPT reviewed the committed implementation and validation evidence in GitHub; it **did not execute the tests**. Findings: <ul><li>**BR-01:** verify the real PostgreSQL/pgJDBC upper timestamp boundary.</li><li>**BR-02:** run a Compose runtime check with V2 on the existing volume.</li><li>**BR-03:** take the decision instant after a successful lookup, not before.</li><li>**BR-04:** qualify the migration evidence as service- and repository-level.</li></ul> |
| Classification | <ul><li>**BR-03: independent-AI correction of an implementation-design choice.** Taking the instant before the lookup was a deliberate reading of B01 by Claude Code ("one instant"). It allowed a link that expires during the lookup to be redirected and counted on a stale instant. This was an incorrect design assumption, not a hallucination. The new tests failed on the old order, proving the gap.</li><li>**BR-01:** an evidence gap; the bound was asserted but not verified in the database. It is now verified with no behaviour change.</li><li>**BR-02:** an evidence gap (no runtime check on V2). Now closed.</li><li>**BR-04:** an overstatement risk in the documentation. Now qualified.</li></ul> |
| AI recommendation / contribution | <ul><li>**BR-03:** `RedirectService.redirect` now resolves first and then reads the `Clock` once. That instant drives expiry, `lastAccessedAt` and the UTC day. Two deterministic tests use `MutableClock`, advanced inside the mocked lookup.</li><li>**BR-01:** 6 real-database tests: exact round-trip at years 9999, 10000 and 294276 (the PostgreSQL maximum, µs); sanitized 400 just past it and at the JDK maximum; PostgreSQL's own acceptance and rejection of the bound.</li><li>**BR-02:** `scripts/smoke-expiry.sh`, with hard failures, read-only psql checks and no data deletion, run on the real volume.</li><li>**BR-04:** wording in `docs/validation-and-summary.md` and `docs/scenarios.md`.</li></ul> |
| Human disposition | Pending |
| Human decision rationale | Pending |
| Artifacts created / modified | `service/RedirectService`; `test/service/RedirectServiceTests` (+2); `test/ExpiryIntegrationTests` (+6); `scripts/smoke-expiry.sh` (new); `docs/validation-and-summary.md`, `docs/scenarios.md`, `docs/project-status.md`, this log |
| Validation evidence | <ul><li>BR-03 tests before the fix: 2 failures (10:53); after: 18/18 pass.</li><li>BR-01: `ExpiryIntegrationTests` 23/23 pass (10:55). Evidence lines show stored = submitted for all three extremes.</li><li>BR-02 runtime 10:56:10–10:57:04, exit 0: Flyway `1` → `1,2` on the existing volume, data checksums unchanged, the expiry lifecycle verified at runtime. The image was built from the working tree, including the BR-03 change.</li><li>**Full regression** 10:57:13–10:58:39: **238 tests, 0 failures/errors/skipped**; Spotless clean; SpotBugs 0. The 230 earlier tests are unchanged.</li><li>Secret scan before the push: see the commit.</li></ul> |
| Rework | None beyond the findings |
| Limitations | The local `pgdata` volume is now at V2 (additive; intended by BR-02). The runtime expiry check uses a real 6 s wait (runtime only; the automated tests use the clock). FV-01, FV-02 and the final gates remain open. |
| Git commit | `fix: address Scenario B assurance findings BR-01 to BR-04` on `feature/brownfield` |
| Next action | Human acceptance of Scenario B; merge and `v0.2-brownfield` decisions |

### AI-031 — Brownfield closure: `v0.2-brownfield` tag
| Field | Value |
|---|---|
| Date / time | 2026-12-02 11:10:39 CST (machine clock) |
| Phase / task | Scenario B closure, which the human authorized in the Scenario C implementation brief |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | Complete the approved brownfield closure, verify the `main` merge `176c697c` and the `v0.2-brownfield` tag, then create `feature/abuse-controls` from the accepted baseline. |
| Human decisions (as relayed) | The human merged Scenario B (PR #3, `176c697c`) and accepted it, including the discovery assessment that followed. The brief does not give dispositions for the individual entries AI-028 to AI-030 or the AI-029 assumptions, so those stay recorded as Pending. |
| AI contribution | <ul><li>Verified that the tree of `origin/main` `176c697c` is identical to the reviewed `89311a0`.</li><li>Created the annotated tag `v0.2-brownfield` → `176c697c69cc02d18dde39c723a8dec15dbe65a3` (tag object `87c6fbbe`) and pushed it.</li><li>Branched `feature/abuse-controls` from `176c697c`.</li><li>Closure docs (`docs/scenarios.md` status table, this entry) are committed with the Scenario C commit, not as a separate commit to `main`.</li></ul> |
| Validation evidence | `git ls-remote --tags origin` shows `refs/tags/v0.2-brownfield^{}` = `176c697c69cc02d18dde39c723a8dec15dbe65a3` |
| Human disposition | Pending |
| Human decision rationale | Pending |
| Git reference | Tag `v0.2-brownfield`; the docs are in the Scenario C commit on `feature/abuse-controls` |

### AI-032 — Scenario C: ambiguous requirement → creation rate limiting and destination rules
| Field | Value |
|---|---|
| Date / time | 2026-12-02 11:10:39 CST until the feature commit (machine clock); 20-minute timebox |
| Phase / task | Scenario C, C-T01 to C-T05 |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5); ChatGPT (independent review of the discovery assessment, as reported by the human) |
| Prompt (sanitized summary) | Original requirement: "Make the URL shortener safe from abuse." Implement the human-approved interpretation Q1–Q11: <ul><li>429 with `Retry-After`;</li><li>creation-only rate limit (10 per 60 s per remote address);</li><li>reject IP-literal, `localhost` and self-referencing destinations;</li><li>a 10,000-key bound with new keys refused at capacity;</li><li>IPv6 grouped by /64;</li><li>no denylist;</li><li>body-size limit deferred;</li><li>`app.abuse.*` configuration.</li></ul> No dependency, schema or authentication. |
| Discovery → decision trail | The discovery assessment (A1–A10, O1–O8, Q1–Q11, draft criteria C-01..C-11) is summarized in `docs/scenarios.md`. The human-approved scope and the final AC-14.C1–C10 and AC-05.C1–C2 are in `docs/requirements.md` §15. **Human corrections to the discovery recommendations:**<ul><li>Q2 narrowed to creation only.</li><li>Q6 changed to refusing new keys at capacity.</li><li>Q10 deferred.</li><li>Q7: the "about 1 MB" footprint was an **unmeasured estimate**, classified as an unsupported AI assumption. It is withdrawn; no footprint claim is made.</li></ul> |
| AI recommendation / contribution | <ul><li>**`service/CreationRateLimiter`:**<ul><li>a fixed window per key, started at the first attempt;</li><li>one lock over a `HashMap`, so the capacity bound is strict;</li><li>expired entries removed only at capacity, with the scan skipped until the earliest window can have expired;</li><li>`Retry-After` = whole seconds rounded up, at least 1;</li><li>`shortener.ratelimit.rejections{reason=quota\|capacity}`, internal only.</li></ul></li><li>**`api/CreationRateLimitInterceptor`:** a `HandlerInterceptor` registered by `WebConfig` on `/api/v1/urls` for POST. It runs before the body is read. The key is `getRemoteAddr()` via `InetAddress.ofLiteral` (no DNS); IPv4-mapped → IPv4; IPv6 → /64. Errors propagate (fail closed, 500).</li><li>**`RateLimitExceededException`:** → 429 problem+json with `Retry-After` in `ApiExceptionHandler`.</li><li>**`AbuseProperties`** (`app.abuse.*`, validated); defaults in `application.yml`.</li><li>**`UrlValidator`:** new reasons `IP_LITERAL`, `LOCALHOST` and `SELF_REFERENCE`. The numeric-last-label rule (WHATWG) catches every IPv4 form without parsing. Bracketed hosts are rejected. The shortener host is matched exactly, ignoring case and port. The checks run on the raw host when `java.net.URI` cannot parse a hostname.</li><li>**OpenAPI:** 429 on create.</li></ul> |
| Human disposition | Pending |
| Human decision rationale | Pending |
| Artifacts created / modified | **Main (new):** `AbuseProperties`, `WebConfig`, `api/CreationRateLimitInterceptor`, `service/{CreationRateLimiter, RateLimitExceededException}`. **Main (modified):** `validation/{UrlValidator, InvalidUrlException}`, `api/{ApiExceptionHandler, LinkController}`, `application.yml`, `spotbugs-exclude.xml`. **Tests (new):** `CreationRateLimiterTests`, `ClientKeyTests`, `RateLimitIntegrationTests`, `DestinationRulesIntegrationTests`. **Tests (modified):** `UrlValidatorTests`, `LinkServiceTests`, `IntegrationTest`. **Docs:** README, requirements §15, architecture §10, scenarios, validation summary, project status, this log (AI-031, AI-032). |
| Validation evidence | <ul><li>Targeted run 11:15:52–11:16:43: 145/145 passed on the first run.</li><li>Mutation `>=` → `>` (limiter boundary): 7 tests failed; reverted.</li><li>`./mvnw verify` 11:17:33–11:18:55: 306/306 passed, but SpotBugs found 1 issue, so the build failed.</li><li>After the fix, `./mvnw verify` 11:19:15–11:20:34: 306/306 passed, Spotless clean, SpotBugs 0, BUILD SUCCESS.</li><li>Secret scan before the push (see Git commit).</li><li>Full AC matrix in `docs/validation-and-summary.md`.</li></ul> |
| AI-DLC event classification | <ul><li>**Static-analysis finding (SpotBugs EI_EXPOSE_REP2):** on the interceptor storing the injected limiter singleton. This is the same pattern as the existing AI-023 suppression. Corrective action: a narrow class-and-field match was added to `spotbugs-exclude.xml`. Re-validated by the final `verify` (0 bugs). Not a product defect.</li><li>**Unsupported AI assumption (discovery):** the unmeasured memory estimate, corrected by the human (Q7).</li><li>**Human correction of scope:** Q2, Q6 and Q10, as above.</li><li>No AI hallucination of an API, dependency or configuration was observed during implementation. `InetAddress.ofLiteral` (JDK 22+) and `HandlerInterceptor` compiled and behaved as expected.</li></ul> |
| Assumptions for the human | <ol><li>The window starts at the key's first attempt (per-key fixed window), not on wall-clock minute boundaries.</li><li>Requests rejected by MVC before the create handler is chosen (405, 415) are not counted. Every request that reaches the handler is counted, including malformed JSON.</li><li>A refused (429) attempt does not extend or reset the window.</li><li>At capacity, `Retry-After` for a refused new key is the time until the earliest tracked window ends.</li><li>The self-reference check matches the exact configured host. Subdomains of it (for example `sub.short.example`) are accepted.</li><li>A host whose last label is all digits or `0x…` (for example `example.123`) is rejected as an IP literal. Browsers treat such a host as IPv4.</li><li>A limiter failure returns 500, not 503 (fails closed; unexpected error mapping unchanged).</li><li>There is no per-rejection log line, to avoid log flooding. The metric is the only signal.</li></ol> |
| Rejected alternatives | Token bucket or sliding window; Bucket4j, Redis or a gateway; a denylist; a reputation API; CAPTCHA or API keys; per-address count deduplication; a servlet filter, rejected because an MVC interceptor reuses `ApiExceptionHandler` for a consistent problem+json response; a `ConcurrentHashMap` without a global lock, rejected because the capacity bound could be exceeded under racing inserts. |
| Residual risks | <ul><li>Phishing.</li><li>Private DNS resolution.</li><li>Distributed abuse and IPv6 rotation beyond /64.</li><li>Shared NAT or proxy limits.</li><li>Fixed-window bursts (2N at a boundary).</li><li>Restart resets and per-instance limits.</li><li>Public analytics.</li><li>Oversized request bodies (unverified).</li><li>Unthrottled redirect, details and analytics traffic.</li></ul> The production path is in `docs/architecture.md` §10 (not implemented). |
| Time (machine clock) | <ul><li>Brief started at 11:10:39.</li><li>Implementation through the targeted green run at 11:16:43 (about 6 min).</li><li>Mutation 11:16:48–11:17:22.</li><li>Regression and rework (SpotBugs) 11:17:33–11:20:34.</li><li>Documentation, overlapping with the regression, through the commit.</li></ul> Total: see the commit time. Human intervention and independent review time are not recorded. |
| Git commit | `feat: add bounded creation rate limiting and destination abuse controls` on `feature/abuse-controls` |
| Next action | ChatGPT AI-DLC review (AV-01 to AV-06); human acceptance; merge and `v0.3-abuse-controls` decisions |

### AI-033 — Evaluator quick start (runtime-verified)
| Field | Value |
|---|---|
| Date / time | 2026-12-02, about 11:26–11:31 CST (machine clock), then the docs commit |
| Phase / task | Submission preparation: an evaluator guide covering 8 steps |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | Write an evaluator quick start covering prerequisites, clone, configure and start, health, Swagger UI, the three scenario demos, automated validation and safe shutdown, using exact verified commands. The human approved committing it to `feature/abuse-controls`. |
| AI contribution | `docs/evaluator-quick-start.md` and a README link. The README status line was also updated, because it was stale (it still described Scenario B as awaiting review). |
| Validation evidence | <ul><li>Commands run against `18b6085` on the local Compose stack: `up --build --wait` took 39 s (warm cache) and both containers were healthy; health `UP`; Swagger UI 200.</li><li>A: 201, 302 and 302, details and analytics with total 2.</li><li>B: a 10 s expiry gave 302 then 410, and the status became `EXPIRED`; a past expiry gave 400.</li><li>C: IP literal, integer IP and `localhost` gave 400; the burst gave 201×3 then 429 with `Retry-After: 40`; a spoofed `X-Forwarded-For` still gave 429; redirects stayed 302.</li><li>Stop and restart kept `totalRedirects` (3); the existing `pgdata` volume was kept.</li><li>The Step 7 figures come from AI-032's `verify` run and were not re-run.</li></ul> |
| Limitations and open items | <ul><li>The repository is private, so evaluators cannot clone it without access.</li><li>`v1.0-submission` does not exist yet.</li><li>Step 7 requires JDK 25, which conflicts with "no local Java".</li><li>The first-build time on a clean machine was not measured.</li><li>`down` without `-v` was not exercised.</li><li>Self-reference cannot be demonstrated with the default base URL.</li></ul> |
| Human disposition | Commit approved; content acceptance Pending |
| Human decision rationale | Pending |
| Git commit | `docs: add runtime-verified evaluator quick start` on `feature/abuse-controls` |

### AI-034 — Final submission readiness
| Field | Value |
|---|---|
| Date / time | 2026-12-02 11:40 CST (P0 review) until the readiness commit (machine clock); 25–30 minute timebox |
| Phase / task | Release readiness: P0 public-repository safety, P1 evaluator experience, P2 Scenario C assurance, P3 final validation, P4 engineering summary |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | The human merged PR #4 and made the repository public. ChatGPT reviewed the public repository. Functional scope frozen. Tasks: <ul><li>P0: full-history confidentiality review, no history rewrite;</li><li>P1: README and status corrections, the quick-start fixes, the `mvnw` executable bit, Docker-only prerequisites, a Quick Start link;</li><li>P2: address SC-01 to SC-04;</li><li>P3: JaCoCo, Trivy, k6, CI, FV-01, FV-02, clean checkout;</li><li>P4: `docs/engineering-summary.md`;</li><li>then a release-readiness branch for human review, and the `v1.0-submission` tag after merge.</li></ul> |
| Human decisions (actual) | <ul><li>Scenario C approved and merged (PR #4, `46923b2d`).</li><li>Repository made public.</li><li>The evaluator quick start commit was approved (AI-033).</li></ul> No per-entry dispositions were given for AI-028 to AI-033, so they stay Pending. |
| AI contribution | <ul><li>**P0:** see `docs/validation-and-summary.md` (Final validation). No findings needing remediation; 2 human-judgment items.</li><li>**P1:**<ul><li>README status, Quick Start and summary links, Docker-only versus JDK prerequisites;</li><li>`mvnw` set to `100755`;</li><li>quick start: automatic `shortCode` capture replaces the invalid `E=<shortCode>`; portable GNU/BSD `date`; `sleep 21` in the expiry demo; a Docker-only route to the CI evidence;</li><li>project status updated: merged and public.</li></ul></li><li>**P2:** **SC-01 to SC-04 were not received.** Claude Code asked for them. The human re-sent the brief without them, so they are recorded as not addressed. No findings were invented.</li><li>**P3:**<ul><li>JaCoCo 0.8.14 with a per-package ≥ 80% line rule;</li><li>`.github/workflows/ci.yml` (verify and secret scan);</li><li>`perf/redirect.js` and `scripts/perf.sh` (k6, digest-pinned);</li><li>`scripts/smoke.sh` hardened with assertions and a non-zero exit.</li></ul></li><li>**P4:** `docs/engineering-summary.md`.</li></ul> |
| Validation evidence | Full table in `docs/validation-and-summary.md` (Final validation): <ul><li>verify: 306/306, JaCoCo met;</li><li>FV-01: 3× green;</li><li>smoke: 22 PASS, plus a negative check;</li><li>Trivy: jar 0, OS 9 HIGH;</li><li>k6: p95 90.36 ms, 99.92%;</li><li>CI run 46935088818 green;</li><li>clean public checkout executed verbatim.</li></ul> |
| AI-DLC event classification | <ul><li>**Ineffective test selection (corrected):** the first FV-01 `-Dtest` pattern used `+` across classes, so `RateLimitIntegrationTests` was silently not selected. It was detected by inspecting the surefire XML and re-run separately three times.</li><li>**Missing evidence (corrected):** `-q` hid the test counts, so the counts were taken from the surefire XML instead.</li><li>**Process gap:** CI did not trigger on the release-branch push, because the workflow was initially `main` and PR only. Fixed in `f0fa317`, and the run was verified via the public API.</li><li>**Requirement conflict:** the k6 workload (100 links created in advance) conflicts with the creation rate limit (Scenario C). Resolved by seeding with SQL and recorded as a deviation.</li><li>**Environmental:** 40 client-side k6 dial timeouts on the Docker Desktop host path; not investigated.</li><li>**Security finding:** 9 HIGH Alpine CVEs in the runtime base image (fixable). Not remediated; this needs a human decision, because it changes pinned image digests.</li></ul> |
| Assumptions for the human | <ol><li>The JaCoCo gate uses LINE coverage per package; branch coverage is reported only.</li><li>CI uses major-version action tags, not commit SHAs.</li><li>`APP_BASE_URL` and the password default from `.env.example` are acceptable for evaluators; the quick start now marks the password edit as optional.</li></ol> |
| Rejected alternatives | <ul><li>Bypassing the rate limit with an app setting for k6: it would need a compose change to the evaluated runtime.</li><li>Running the tests in a Maven container for Docker-only evaluators: Testcontainers inside a container needs socket configuration that was not verified. The public CI was offered instead.</li></ul> |
| Time (machine clock) | <ul><li>P0 11:40–11:44.</li><li>Release work from 11:44:42.</li><li>verify 11:45:57–11:49:04.</li><li>Trivy 11:46:10–11:49:42.</li><li>FV-01 11:50:00–11:53:36.</li><li>k6 11:53:42–11:55:20.</li><li>Clean checkout 11:56:05–11:57:20.</li><li>Docs until the commit (see Git).</li></ul> Human and ChatGPT time not recorded. |
| Human disposition | Pending |
| Human decision rationale | Pending |
| Git commit | `release/readiness`: `4177991` (gates and evaluator fixes), `f0fa317` (CI trigger), then the docs commit |
| Next action | Human review and merge; Trivy decision; SC-01 to SC-04 if they still apply; then the `v1.0-submission` tag |

### AI-035 — End-to-end retrospective
| Field | Value |
|---|---|
| Date / time | 2026-12-02, after the readiness commit `3ab140f` (machine clock) |
| Phase / task | Release readiness: retrospective |
| AI tool | Claude Code 2.1.334 (Claude Opus 5.5) |
| Prompt (sanitized summary) | Review the operations end to end at a high level; give key takeaways, learnings and recommended changes. The human then approved committing it. |
| AI contribution | `docs/retrospective.md`, linked from the README and the engineering summary. It draws only on the recorded evidence (AI log, validation summary, Git history). |
| Validation evidence | Documentation only. It introduces no new measurements. |
| Human disposition | Commit approved; content acceptance Pending |
| Human decision rationale | Pending |
| Git commit | `docs: add end-to-end retrospective` on `release/readiness` |
