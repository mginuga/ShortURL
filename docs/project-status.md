# Project status

> **Where are we now?** A short handoff for the human, ChatGPT and Claude Code. Details live in the linked documents; this file does not repeat them. Updated at meaningful implementation and review checkpoints.

**Last updated:** 2026-12-02 (AI-027)

## Current position
| Item | Value |
|---|---|
| Phase / increment | **Greenfield accepted and closed** (MVP 1–3). Scenario B (brownfield) **not started**; it waits for a separate instruction. |
| Accepted baseline | `main` @ `fe7370a9`, the merge of PR #2. Its tree is identical to the reviewed MVP 3 commit `39ab204`. |
| Release tag | **`v0.1-greenfield` → `fe7370a9c0f13c0e679241e384428753f225eeb0`** (annotated; pushed) |
| Active branch | `feature/greenfield`: carries the closure-docs commit only, which needs a docs PR to reach `main` |
| Next branch | `feature/brownfield`, created from `main` when Scenario B starts |
| Repository visibility | Private (unchanged) |

## Completed
- Phases 0–2.
- MVP 1 (AI-019).
- Operating model (AI-021).
- MVP 2 (AI-024, PR #1).
- MVP 3 (AI-026, PR #2).
- Greenfield acceptance and tag (AI-027).

Evidence: `docs/validation-and-summary.md`.

## Next actions
1. The human merges the closure-docs PR (`feature/greenfield` → `main`).
2. Scenario B (brownfield: Flyway V2 expiry, 410) once it is separately instructed.

## Outstanding final-validation gates
| Gate | Status |
|---|---|
| JaCoCo ≥ 80% (`service`, `domain`, `validation`) | Not configured |
| Trivy (images), k6 workload, CI workflow, clean-checkout run | Not run |
| Full-history confidentiality review | Required before any public release |
| FV-01 repeat the 100-concurrent-redirect test | Open |
| FV-02 `scripts/smoke.sh` fails (non-zero exit) on a wrong status or count | Open |
| FV-03 bounded HTTP timeouts and reader-thread cleanup in the concurrency tests | Open |
| FV-04 verify the real PostgreSQL timeout exception translation | Open |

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

## Human decisions pending
- AI-027 disposition.
- The Scenario B start instruction.

## References
Requirements: `docs/requirements.md` · Architecture: `docs/architecture.md` · Evidence: `docs/validation-and-summary.md` · History: `docs/ai-development-log.md` · Agent rules: `AGENTS.md`
