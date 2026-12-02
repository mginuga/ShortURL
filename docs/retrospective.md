# Retrospective: from the environment check to release readiness
Covers 2026-12-02, 04:09–12:00 CST (machine clock). It was written by Claude Code at the human's request (AI-035) and draws only on the recorded evidence: `docs/ai-development-log.md`, `docs/validation-and-summary.md` and the Git history.

## Arc
| Phase | Outcome |
|---|---|
| Phases 0–2: environment, requirements, architecture | Independent reviews (parallel subagents and ChatGPT), then human approval, all before any code |
| Greenfield, MVP 1–3 | Three runnable increments, PRs #1 and #2, `v0.1-greenfield` |
| Brownfield, Scenario B | A read-only impact assessment (B01–B11); the refactor separated from the feature; an additive V2 migration proven on the real volume; PR #3 |
| Ambiguous requirement, Scenario C | Discovery, then the human's decisions Q1–Q11, then acceptance criteria, then implementation; PR #4 |
| Release readiness | Public-repository safety review, CI, JaCoCo, Trivy, k6, repeated concurrency runs, a hardened smoke script, a clean public checkout, the engineering summary |

The result is 306 tests, 92–100% line coverage on the core packages, and both k6 targets met locally. Every claim traces to a log entry or a commit.

## What worked
1. **Approval gates kept the scope tight.** No optional features crept in. In Scenario C, a one-line requirement became 12 testable acceptance criteria, and the human narrowed the AI's broader proposal.
2. **Independent review found a real defect.** ChatGPT's BR-03: the redirect read the clock before the database lookup. The implementer's tests had missed it, because they encoded the implementer's own reading of the requirement.
3. **Mutation checks proved the tests can fail.** All five deliberate defects were caught, so the boundary tests are not decorative.
4. **The injected `Clock`** made the expiry and rate-limit windows deterministic: no sleeps, no flaky timing.
5. **The honesty rules held.** Skipped checks were reported as skipped. "Tests not executed by the reviewer" stayed on the record. Unmeasured numbers were corrected.
6. **The secret scan before every push** is why the full-history review after the repository went public found nothing.

## What didn't go well
1. **Unmeasured numbers entered the docs three times:** a "~25 s" run time, a "~1 MB" memory estimate and an uncaptured end time. All three were caught and corrected. The pattern is real, though: under time pressure, the AI fills gaps with plausible estimates.
2. **Test runs that looked green but proved less than they appeared to.**
   - The FV-01 test pattern silently skipped one test class.
   - The `-q` flag hid the test counts.
   - Both were caught only by reading the surefire XML. An exit code of 0 is not evidence of what ran.
3. **The quality gates came late.**
   - CI, JaCoCo, Trivy and k6 were all deferred to final validation.
   - Trivy found 9 fixable HIGH vulnerabilities in the base image on release day.
   - CI at first did not trigger on the release branch.
4. **Review findings lived outside the repository.** SC-01 to SC-04 never reached the implementation agent, and are recorded as "not received". Relaying findings through the human loses information.
5. **Reviews landed after merges.** MVP 3 and Scenario C were reviewed after merging, which weakens independent assurance before acceptance.
6. **Cross-cutting controls conflicted with existing workloads.** The rate limit broke the tests, which all share one client address, and it blocked seeding the k6 links. Neither conflict was caught in discovery. Both were fixed during implementation; the k6 change is recorded as a deviation.
7. **The repository went public before the confidentiality review.** The review was clean, but the order was backwards.
8. **Human dispositions accumulated.** AI-028 onward are still Pending, so the accountability trail has a gap even though the merges happened.
9. **Effort measurement was weak.**
   - Only machine-clock time was recorded, plus one idle gap of about 2 h 39 min.
   - There is no data on human or review effort.
   - So no productivity claim is possible. That is correctly stated, but it is a missed opportunity.
10. **Environment friction:** Windows PATH problems, heredoc quoting, no `gh` for PRs, and docs edited with regex scripts.

## Recommendations
**Before tagging `v1.0-submission`:**
1. Confirm that CI is green on the final release commit.
2. Decide on the Trivy findings. Recommended: refresh the pinned Temurin JRE digest, then re-run Trivy and the smoke script.
3. Provide SC-01 to SC-04, or confirm they are superseded.
4. Give one batch of dispositions for the open AI log entries.
5. Pin the GitHub Actions to commit SHAs, in line with the digest-pinning policy.

**For the next project:**
1. **Put CI and every gate in place at MVP 1:** coverage, image scanning and a performance smoke test. Final validation should confirm the gates, not introduce them.
2. **Make review a merge precondition.** The reviewer posts findings as PR comments, and the PR merges after they are dispositioned. No hand relay.
3. **Evidence first.** Every reported number links to raw output. No `-q` on evidence runs. Check test counts after every targeted run.
4. **Dispositions at merge.** The merge step includes the human's disposition for each open AI log entry.
5. **Impact analysis for cross-cutting controls.** During discovery, check the change against the test harness, the performance workload and the smoke scripts.
6. **An ordered release checklist:** confidentiality review, then going public, then the tag.
7. **Time tracking per increment:** AI time, focused human time, review time and idle time, recorded separately. This makes an honest effort comparison possible.
8. **Leaner documentation.** The status, validation and AI log files overlap heavily. One-page increment records that link to the evidence would be cheaper to write and to review.
9. **Tooling.** Install `gh` (PRs, CI status, review comments). Provide a containerized test runner for Docker-only evaluators.

## Key takeaway
The model worked: the human decides, one AI implements, another reviews, and the repository records everything. Its value came from independent review catching real defects, and from evidence discipline catching the AI's own overconfident claims. The main improvements are structural:
- gates from day one;
- findings recorded in the repository, not relayed;
- review before merge;
- dispositions recorded at each merge.
