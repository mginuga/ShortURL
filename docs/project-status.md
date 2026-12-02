# Project status

> **Where are we now?** A short handoff for the human, ChatGPT and Claude Code. Details live in the linked documents; this file does not repeat them. Updated at meaningful implementation and review checkpoints.

**Last updated:** 2026-12-02 (AI-022)

## Current position
| Item | Value |
|---|---|
| Phase / increment | Phase 3, **MVP 1 accepted**; MVP 2 not started (waiting for its implementation prompt) |
| Active branch | `feature/greenfield` (MVP 2 and MVP 3) |
| Last accepted baseline | `main` @ `e2b9564`: "chore: establish MVP 1 working baseline" |
| Pull request | None yet. The greenfield PR opens with the first MVP 2 push. |
| Repository | `mginuga/ShortURL`, private (anonymous access returns 404 as of 2026-12-02) |

## Completed
- Phase 0: environment check (`docs/environment-check.md`).
- Phase 1: requirements and architecture approved after independent three-agent reviews (`docs/requirements.md`, `docs/architecture.md`).
- Phase 2: repository setup (`AGENTS.md`, `CLAUDE.md`, hygiene files).
- Phase 3 MVP 1 walking skeleton: Boot 4.1.3 on Java 25, Flyway V1, real-PostgreSQL integration tests (23), runtime smoke. Evidence: `docs/validation-and-summary.md`. Accepted by the human after ChatGPT review.
- GitHub-based collaboration model adopted (AI-021).

## Next actions
1. Human and ChatGPT provide the MVP 2 implementation prompt (create, redirect, validation, collision handling, error mapping).
2. Claude Code implements MVP 2 on `feature/greenfield`, pushes it, and opens the greenfield PR.
3. ChatGPT reviews in GitHub; the human relays the decisions.

## Outstanding quality gates
| Gate | Status |
|---|---|
| `./mvnw verify`, Spotless, SpotBugs | Passing at MVP 1 |
| Secret scan | **Done for all pushed content** (AI-022: every remote ref and commit, plus each branch's files, clean). `scripts/secret-scan.sh` runs before each push. |
| JaCoCo ≥ 80% (`service`, `domain`, `validation`) | Not configured; enforced at final validation |
| Trivy image scan, k6 workload, clean-checkout run | Final phase |
| CI workflow | Not created |
| DB-outage 503 timing, concurrency, analytics CTE, privacy log test | MVP 3 |
| Mockito JDK 25 agent warning | Fix in MVP 2 (Surefire `-javaagent`) |
| Full-history confidentiality review | Required before any public release |

## Blockers and risks
- No blockers.
- `gh` CLI not installed, so creating PRs from Claude Code needs `gh` (installation requires human approval) or the human opens the PR in the browser.
- This Claude Code session needs the Docker path set manually (see `CLAUDE.md`).

## Independent review status
| Item | Reviewer | Result |
|---|---|---|
| MVP 1 baseline `e2b9564` | ChatGPT, via GitHub | No blocking issues in the walking-skeleton scope. Code, config, migration, tests and docs inspected; test results taken from committed evidence, not re-executed. |
| AI-021 operating-model docs | ChatGPT | Pending |

## Human decisions pending
- Dispositions for AI-020 and AI-021.
- Whether to install `gh` for PR creation, or open PRs manually.

## References
Requirements: `docs/requirements.md` · Architecture: `docs/architecture.md` · Evidence: `docs/validation-and-summary.md` · History: `docs/ai-development-log.md` · Agent rules: `AGENTS.md`
