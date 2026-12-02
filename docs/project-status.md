# Project status

> **Where are we now?** A short handoff for the human, ChatGPT and Claude Code. Details live in the linked documents; this file does not repeat them. Updated at meaningful implementation and review checkpoints.

**Last updated:** 2026-12-02 (AI-034)

## Current position
| Item | Value |
|---|---|
| Phase / increment | All three scenarios accepted and merged (PR #4, `46923b2d`). **Release readiness** on `release/readiness`: awaiting human review, merge and the `v1.0-submission` tag. |
| Accepted baseline | `main` @ `46923b2d`, the merge of PR #4. Its tree is identical to the reviewed `bb7d807`. |
| Release tags | `v0.1-greenfield` → `fe7370a9`; **`v0.2-brownfield` → `176c697c69cc02d18dde39c723a8dec15dbe65a3`** (annotated; pushed, AI-031) |
| Active branch | `release/readiness`, from `46923b2d` (final validation gates, evaluator fixes, engineering summary) |
| Next | Human acceptance and merge; then the annotated `v1.0-submission` tag on the accepted merge commit |
| Repository visibility | **Public** (changed by the human after the PR #4 merge; anonymous clone verified 2026-12-02) |

## Completed
- Phases 0–2.
- MVP 1 (AI-019).
- Operating model (AI-021).
- MVP 2 (AI-024, PR #1).
- MVP 3 (AI-026, PR #2).
- Greenfield acceptance and tag (AI-027).
- Scenario B: assessment and refactor (AI-028), V2 and expiry (AI-029), assurance follow-up BR-01 to BR-04 (AI-030), closure and tag (AI-031).
- Scenario C: discovery, human decisions Q1–Q11, creation rate limiting and destination host rules (AI-032).
- Scenario C acceptance and merge (PR #4) by the human; the evaluator quick start (AI-033).
- Release readiness: full-history confidentiality review, JaCoCo, CI, Trivy, k6, FV-01, FV-02, clean checkout, engineering summary (AI-034).

Evidence: `docs/validation-and-summary.md`.

## Next actions
1. Human review of `release/readiness`; ChatGPT review if wanted. Provide SC-01 to SC-04 if they are still to be addressed.
2. Human decision on the Trivy base-image findings (refresh the pinned digests, or accept).
3. Merge, then `v1.0-submission` on the accepted merge commit (Claude Code creates it after approval).

## Outstanding final-validation gates
| Gate | Status |
|---|---|
| JaCoCo ≥ 80% (`service`, `domain`, `validation`) | **Met** (100% / 98.1% / 92.6% lines), enforced in `verify` (AI-034) |
| GitHub Actions CI | **Green**: run 46935088818 (verify and secret scan) |
| Trivy (HIGH/CRITICAL) | **Run**: jar 0; Alpine base 9 HIGH, all fixable. **Open: base-image refresh decision.** |
| k6 redirect workload | **Run**: p95 90.36 ms, 99.92% 302 (both targets met, local); 40 client-side dial timeouts on the Docker Desktop path |
| Clean public checkout | **Done**: quick start Steps 3–6 and 8 executed verbatim |
| Full-history confidentiality review | **Done**: no findings; 2 human-judgment items (AI-034) |
| FV-01 repeat the concurrency tests | **Closed**: 3 repeated runs, all green |
| FV-02 `scripts/smoke.sh` fails (non-zero exit) on a wrong status or count | **Closed**: 22 asserted checks; negative check exits non-zero |
| SC-01 to SC-04 (ChatGPT Scenario C review) | **Not received**: not addressed |
| FV-03 bounded HTTP timeouts and reader-thread cleanup in the concurrency tests | **Closed** (AI-028) |
| FV-04 verify the real PostgreSQL timeout exception translation | **Closed** (AI-028: `QueryTimeoutException`, 57014) |
| Compose runtime check on V2 | **Done** (BR-02, `scripts/smoke-expiry.sh`; the local volume migrated from V1 to V2 with data unchanged) |

## Accepted limitations and risks
- HD-01: `Location` headers up to about 18 KB.
- HD-03: a paused (hung) database returns 503 in about 5.0 s (5,011–5,049 ms), marginally above the provisional 5 s target. A stopped database returns 503 in about 2.1 s.
- HD-04: Swagger UI and OpenAPI are unauthenticated (local prototype).
- HD-05: AC-07.3 is proven by deterministic out-of-order testing.
- `gh` is not installed, so the human opens and merges PRs.

## Independent review status
| Item | Reviewer | Result |
|---|---|---|
| MVP 1 `e2b9564` | ChatGPT | No blocking issues |
| Operating model `482c3e3` | ChatGPT | PASS with minor follow-ups (AI-023) |
| MVP 2 `81f4111` | ChatGPT | No blocking defects (AI-025) |
| MVP 3 `39ab204` | ChatGPT AI-DLC (AV-01 to AV-06) | PASS with documented limitations; tests not independently executed; recorded after the merge (AI-027) |
| Brownfield assessment | ChatGPT | Agreed, subject to the human scope (AI-028) |
| Scenario B `e29f447`, `2f944eb` | ChatGPT AI-DLC | Conditional PASS; BR-01 to BR-04 addressed (AI-030); tests not independently executed |
| Scenario C discovery assessment | ChatGPT | Reviewed; human decisions Q1–Q11 (AI-032) |
| Public repository, quick start, Scenario C evidence | ChatGPT | Reviewed (per the release brief). Findings SC-01 to SC-04 were not relayed to Claude Code. |

## Human decisions pending
- AI log dispositions recorded as Pending: AI-028 to AI-034 (the AI-029 and AI-032 assumptions included). The human has accepted and merged Scenarios B (PR #3) and C (PR #4), but has not given per-entry dispositions.
- Trivy base-image remediation.
- The two P0 human-judgment items (author name in commit metadata; paraphrased assignment content in the planning docs).
- Merge of `release/readiness` and the `v1.0-submission` tag.

## References
Requirements: `docs/requirements.md` · Architecture: `docs/architecture.md` · Evidence: `docs/validation-and-summary.md` · History: `docs/ai-development-log.md` · Agent rules: `AGENTS.md`
