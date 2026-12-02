# Project status

> **Where are we now?** A short handoff for the human, ChatGPT and Claude Code. Details live in the linked documents; this file does not repeat them. Updated at meaningful implementation and review checkpoints.

**Last updated:** 2026-12-02 (AI-024)

## Current position
| Item | Value |
|---|---|
| Phase / increment | Phase 3, **MVP 2 implemented**: awaiting ChatGPT review and human acceptance. MVP 3 not started. |
| Active branch | `feature/greenfield` (MVP 2 and MVP 3) |
| Last accepted baseline | `main` @ `e2b9564` (MVP 1). Process checkpoint accepted: `482c3e3`. |
| MVP 2 commit | The `feat: implement core URL creation and redirect functionality` commit on `feature/greenfield` (SHA in AI-024 and the PR) |
| Pull request | Greenfield PR to `main`: opened by the human through the compare link (`gh` not installed) |
| Repository | `mginuga/ShortURL`, private |

## Completed
- Phase 0–2: environment, approved requirements and architecture, repository setup.
- MVP 1 walking skeleton: accepted (AI-019, AI-020).
- GitHub-based operating model and secret-scan checkpoint: accepted (AI-021, AI-022); ChatGPT review PASS (AI-023).
- **MVP 2:** `POST /api/v1/urls`, `GET`/`HEAD /r/{shortCode}`, strict URL validation, SecureRandom Base62 codes with 3-attempt collision handling, RFC 9457 errors. 166 tests pass. Evidence: `docs/validation-and-summary.md` § MVP 2.

## Next actions
1. ChatGPT reviews the MVP 2 commit in GitHub; the human relays the findings.
2. The human decides on the pending items below.
3. Then the MVP 3 prompt: analytics (FR-06, FR-14), details, `lastAccessedAt`, concurrency, DB-outage timing, privacy sentinel test, OpenAPI (FR-11), app container.

## Outstanding quality gates
| Gate | Status |
|---|---|
| `./mvnw verify`, Spotless, SpotBugs | Passing at MVP 2 (one narrow SpotBugs suppression awaiting acceptance) |
| Secret scan | `scripts/secret-scan.sh` before each push; the history scan explicitly covers all refs |
| Mockito JDK 25 agent warning | **Resolved** in MVP 2 |
| JaCoCo ≥ 80% (`service`, `domain`, `validation`) | Not configured; enforced at final validation |
| Concurrency (AC-03.4, AC-06.4), DB-outage timing (AC-10.4), privacy sentinel (NFR-04) | MVP 3 |
| Trivy, k6, clean-checkout run, CI | Final phase |
| Full-history confidentiality review | Required before any public release |

## Blockers and risks
- No blockers.
- `gh` is not installed, so the human opens the PR, or approves installing `gh`.
- A `Location` header of up to about 18 KB for maximum-length non-ASCII URLs; intermediaries limited to 8 KB may reject it (documented).

## Independent review status
| Item | Reviewer | Result |
|---|---|---|
| MVP 1 baseline `e2b9564` | ChatGPT | No blocking issues |
| Operating model through `482c3e3` | ChatGPT | PASS with minor follow-ups (addressed in AI-023) |
| MVP 2 | ChatGPT | **Pending** |

## Human decisions pending
- MVP 2 acceptance (AI-023, AI-024).
- SpotBugs `EI_EXPOSE_REP2` suppression for injected beans (`spotbugs-exclude.xml`), under H-12.
- The 24 KB Tomcat response-header limit (a configuration change needed so AC-02.1 and AC-05.3 hold together).

## References
Requirements: `docs/requirements.md` · Architecture: `docs/architecture.md` · Evidence: `docs/validation-and-summary.md` · History: `docs/ai-development-log.md` · Agent rules: `AGENTS.md`
