# Project status

> **Where are we now?** A short handoff for the human, ChatGPT and Claude Code. Details live in the linked documents; this file does not repeat them. Updated at meaningful implementation and review checkpoints.

**Last updated:** 2026-12-02 (AI-030)

## Current position
| Item | Value |
|---|---|
| Phase / increment | Greenfield accepted (`v0.1-greenfield`). **Scenario B (brownfield expiry, Flyway V2) implemented**: awaiting ChatGPT AI-DLC review and human acceptance. Scenario C not started. |
| Accepted baseline | `main` @ `fe7370a9`, the merge of PR #2. Its tree is identical to the reviewed MVP 3 commit `39ab204`. |
| Release tag | **`v0.1-greenfield` → `fe7370a9c0f13c0e679241e384428753f225eeb0`** (annotated; pushed) |
| Active branch | `feature/brownfield`, based on `26ea4ea` (the tag plus the closure docs). Commits: refactor `e29f447`, then the feature commit. The greenfield closure docs reach `main` with this PR or with a separate docs PR. |
| Next branch | `feature/abuse-controls` (Scenario C), only when instructed |
| Repository visibility | Private (unchanged) |

## Completed
- Phases 0–2.
- MVP 1 (AI-019).
- Operating model (AI-021).
- MVP 2 (AI-024, PR #1).
- MVP 3 (AI-026, PR #2).
- Greenfield acceptance and tag (AI-027).
- Scenario B: assessment and refactor (AI-028), V2 and expiry (AI-029), assurance follow-up BR-01 to BR-04 (AI-030). 238 tests green.

Evidence: `docs/validation-and-summary.md`.

## Next actions
1. Human acceptance of Scenario B, including the BR follow-up (AI-030) and the AI-029 assumptions; ChatGPT may re-check the follow-up commit.
2. Merge and `v0.2-brownfield` decisions (human).
3. Scenario C only when separately instructed.

## Outstanding final-validation gates
| Gate | Status |
|---|---|
| JaCoCo ≥ 80% (`service`, `domain`, `validation`) | Not configured |
| Trivy (images), k6 workload, CI workflow, clean-checkout run | Not run |
| Full-history confidentiality review | Required before any public release |
| FV-01 repeat the 100-concurrent-redirect test | Open |
| FV-02 `scripts/smoke.sh` fails (non-zero exit) on a wrong status or count | Open |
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

## Human decisions pending
- AI-027 to AI-030 dispositions; the AI-029 assumptions.
- Scenario B acceptance, merge and `v0.2-brownfield` tag.

## References
Requirements: `docs/requirements.md` · Architecture: `docs/architecture.md` · Evidence: `docs/validation-and-summary.md` · History: `docs/ai-development-log.md` · Agent rules: `AGENTS.md`
