# Phase 1.3–1.5 — Independent architecture review instructions

## Objective
Challenge the proposed design for simplicity, rapid incremental delivery and architectural fitness against every approved NFR. Avoid another broad planning cycle. Target 5–7 minutes for parallel review and consolidation; report actual time and incomplete work honestly.

## Inputs
Read docs/Phase_1_Proposed_Architecture_and_Design.md, docs/requirements.md, docs/URL_Shortener_Execution_Plan_v0.4.md, docs/requirements-independent-review.md and docs/environment-check.md. Read docs/ai-development-log.md for traceability during consolidation. Requirements and H-01–H-15 are approved; architecture mechanisms remain proposed. If inputs conflict, flag rather than silently revise. Use actual D-01–D-32, Q-01–Q-15 and X identifiers/wording from local requirements, not assumed mappings.

## Execute three real parallel read-only subagents
Give each the same input documents and proposal. Do not share findings until all finish. Do not simulate execution; if unavailable, report it. Record model, durations, tool-call evidence where available, common context and shared-model independence limitations.

1. Solution Architect: assess monolith, JDBC vs JPA, database/API, transaction boundaries, analytics read/write consistency, schema evolution, NFR fitness, decisions now vs later.
2. Senior Software Engineer: fastest runnable increments, framework-native mechanisms, minimal packages/classes, build compatibility, task decomposition, realistic timeboxes, what to simplify/remove/defer without losing approved scope.
3. Quality and Security Engineer: essential controls, validation and redirect safety, privacy, collision/concurrency, failure isolation and bounded DB execution, migration, test evidence, public repository safety. Distinguish prototype controls from production hardening.

Each agent should return prioritized material findings (P0 blocker/correctness/security, P1 meaningful improvement, P2 future), affected FR/NFR/D/Q/AD, accept/modify/simplify/defer/reject recommendation, rationale, risk, relative effort, increment, human approval needed. Answer whether architecture fits, JDBC vs JPA, missing/overengineered components, minimum MVP1/MVP2, greenfield release criteria and schedule risk. Do not repeat approved requirements unnecessarily.

## Mandatory NFR fitness assessment
For every NFR-01–14, map business/engineering value, approved acceptance criteria, supporting AD/ADR, gaps, minimum foundational controls, delivery increment, repeatable validation/fitness function, residual risks and whether significant architectural change is needed. Classify as supported, minor refinement, implementation validation required, or significant change required (categories may overlap). Distinguish design support from actual compliance. Focus on synchronous analytics performance, hot-row concurrency, consistent analytics reads, DB outage/timeout behavior, scalability/local limiter, privacy/security and safe migration. Challenge whether simpler mechanisms suffice. Do not add infrastructure unless justified by approved NFRs. Identify any decision that would cause substantial rework later.

## Consolidated output
Create docs/architecture-independent-review.md with:
- Executive recommendation and material blockers; individual agent findings and actual execution evidence/limitations.
- Consensus, disagreements, alternatives, simplifications; JDBC vs JPA decision and six proposed ADRs.
- NFR-to-architecture traceability matrix covering all 14 NFRs, with fitness checks and residual risks.
- API/schema/transaction refinements, including concurrent analytics reads and bounded failure behavior.
- D-01–D-32, Q-01–Q-15, X-01–X-04 and newly discovered contradictions: concise dispositions using exact local wording; distinguish approved requirements, proposed mechanisms, deferred decisions and human approvals needed.
- Minimal incremental implementation sequence, dependency order, acceptance gates and realistic time estimates. Preserve daily analytics in greenfield, expiration in brownfield, detailed abuse approval in Scenario C; no optional features. Challenge timeboxes without presenting estimates as actual effort.
- Final short list of decisions for human approval and any blockers before implementation.

Update docs/ai-development-log.md with next sequential entry: sanitized prompt summary, actual agents and durations, recommendations/disagreements, independence limits, artifacts, elapsed time, human disposition Pending, next action ChatGPT synthesis and human approval. No invented evidence or approval. Preserve historical records.

## Guardrails
Read-only design review except creating the review and updating AI log. No application code, scaffolding, Git init, dependency installation, system changes, edits to approved requirements or plan v0.4, or additional mandatory scope. Do not expose confidential assignment materials, employer details, secrets or raw transcripts. Stop for human approval. Report files changed, blockers and actual elapsed time.
