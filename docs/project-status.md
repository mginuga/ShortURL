# Project status

> **Where are we now?** A short handoff for the human, ChatGPT and Claude Code. Details live in the linked documents; this file does not repeat them. Updated at meaningful implementation and review checkpoints.

**Last updated:** 2026-12-02 (AI-026)

## Current position
| Item | Value |
|---|---|
| Phase / increment | Phase 3, **MVP 3 implemented** (greenfield completion): awaiting ChatGPT AI-DLC assurance review and human acceptance. Scenario B not started. |
| Active branch | `feature/greenfield` |
| Last accepted baseline | `main` @ `2721529`, the merge of PR #1 (MVP 2, reviewed commit `81f4111`). An intermediate checkpoint, not the greenfield release. |
| MVP 3 commit | The `feat: complete greenfield analytics, API docs and runtime` commit on `feature/greenfield` (SHA in the exit report and the PR) |
| Pull request | Greenfield completion PR to `main`: opened by the human through the compare link (`gh` not installed) |
| Release tag | `v0.1-greenfield`: **not created**; it waits for review and human approval |

## Completed
- Phases 0–2; MVP 1 (AI-019); operating model (AI-021); MVP 2 (AI-024, accepted, PR #1 merged).
- **MVP 3:**
  - analytics recorded atomically (CTE) with failure isolation and a failure metric;
  - details and analytics endpoints;
  - concurrency, UTC-boundary, monotonic, lock-timeout, DB-outage and privacy sentinel tests;
  - OpenAPI (springdoc) and Swagger UI;
  - Dockerfile and the Compose `app` profile;
  - `scripts/smoke.sh` (persistence and outage);
  - AI-DLC assurance rules in `AGENTS.md`.

  Evidence: `docs/validation-and-summary.md` § MVP 3.

## Next actions
1. ChatGPT AI-DLC assurance review (AV-01 to AV-06) of the MVP 3 commit in GitHub.
2. The human accepts and merges, and decides on tagging `v0.1-greenfield`.
3. Then the Scenario B (brownfield, Flyway V2 expiry) prompt on `feature/brownfield`.

## Outstanding quality gates
| Gate | Status |
|---|---|
| `./mvnw verify`, Spotless, SpotBugs, secret scan | Passing at MVP 3 (see the evidence) |
| JaCoCo ≥ 80% (`service`, `domain`, `validation`) | **Not configured**: final validation |
| Trivy (images), k6 workload, CI workflow, clean-checkout run | **Not run**: final phase |
| Full-history confidentiality review | Required before any public release |

## Blockers and risks
- No blockers. `gh` is not installed, so the human opens PRs.
- `Location` headers up to about 18 KB (HD-01, accepted).
- Measured outage responses: about 2.1 s with the database stopped (connection refused) and about 5.0 s with it paused (hanging): 5,011–5,049 ms, **marginally above the 5 s local target (AC-10.4)**, which needs a human decision. These are local measurements, not guarantees.
- Swagger UI and `/v3/api-docs` are public on the app port (FR-11 scope; no authentication by design).

## Independent review status
| Item | Reviewer | Result |
|---|---|---|
| MVP 1 `e2b9564` | ChatGPT | No blocking issues |
| Operating model `482c3e3` | ChatGPT | PASS with minor follow-ups (AI-023) |
| MVP 2 `81f4111` | ChatGPT | No blocking defects; accepted with HD-01 and HD-02 (AI-025) |
| MVP 3 | ChatGPT (AV-01 to AV-06) | **Pending** |

## Human decisions pending
- MVP 3 acceptance (AI-025, AI-026); merge to `main`; `v0.1-greenfield` tag.

## References
Requirements: `docs/requirements.md` · Architecture: `docs/architecture.md` · Evidence: `docs/validation-and-summary.md` · History: `docs/ai-development-log.md` · Agent rules: `AGENTS.md`
