# AGENTS.md — Shared engineering rules for AI agents

## Project
A local URL shortener prototype built with engineer-led, AI-assisted development. Approved scope:
- the 12 mandatory FRs (FR-01 to FR-11, FR-14), the 14 NFRs and EPR-01/02;
- three scenarios: `v0.1-greenfield`, `v0.2-brownfield` (expiry via Flyway V2) and `v0.3-abuse-controls`, then `v1.0-submission`.

**No optional features** (FR-12, 13, 15–18). Do not add scope.

## Sources of truth (read before acting)
| Document | Authority |
|---|---|
| `docs/requirements.md` | Approved requirements, acceptance criteria (AC) and decisions. **Wins on conflict.** |
| `docs/architecture.md` | Approved architecture, API, schema, ADRs and increment plan |
| `docs/ai-development-log.md` | Decision and AI-contribution history |
| `docs/URL_Shortener_Execution_Plan_v0.4.md` | Original baseline. **Never modify.** |
| `docs/*independent-review*.md` | Pre-approval review evidence. **Never modify.** |

## Roles
- **Human engineering owner:** owns scope, decisions, approvals, code acceptance, commits, publishing and submission.
- **ChatGPT:** planning, requirements, prompt preparation and independent review of diffs and evidence.
- **Claude Code:** the only implementation agent. Inspects, plans, implements, tests, debugs and maintains documentation.

## How to work
1. **Inspect before modifying.** Read the relevant code, tests and docs first.
2. **Small, runnable increments.** Each increment builds, runs and passes its tests before the next starts (MVP 1 → 2 → 3).
3. **KISS / YAGNI / evolutionary architecture.**
   - No interfaces with a single implementation unless they are a test seam.
   - No new modules, packages or infrastructure unless justified.
   - Packages: `api`, `service`, `domain`, `persistence`, `validation`; configuration goes in the root package.
4. **Framework-native first:** Spring ProblemDetail, `JdbcClient`, Actuator, `@ServiceConnection`.
5. **Traceability:** every change maps to FR/NFR/AC/decision IDs. Tests name or reference the AC they prove. Maintain the AC → test matrix in `docs/validation-and-summary.md`.
6. **Dependencies:**
   - **Approved dependencies** (the stack in `docs/architecture.md` §2) need only compatibility verification through actual Maven resolution and build; they do not need repeated approval.
   - **Any new, unapproved dependency** needs human approval before it is added.

## Non-negotiable technical rules
- **Persistence:** Spring JDBC (`JdbcClient`), not JPA.
- **Migrations:**
  - Flyway owns the schema.
  - **Never edit an applied migration**; add a new `V<n>__*.sql`.
- **SQL:** parameterized SQL only.
- **Counting and code allocation:**
  - Counters use atomic SQL, never read-modify-write.
  - Code allocation uses `INSERT … ON CONFLICT DO NOTHING RETURNING id`, with 3 attempts and then 503.
- **Analytics:**
  - One atomic CTE statement updates the total, `GREATEST(last_accessed_at, :ts)` and the daily upsert.
  - **Approved fallback**, only if the CTE proves unsuitable: two statements in one transaction (`TransactionTemplate`). Record the evidence for switching.
  - No outer transaction.
  - On failure the redirect still returns 302, and the failure counter is incremented.
  - `HEAD` requests are never counted.
  - Reads use a single statement.
- **Time:** inject a `Clock`; use UTC; truncate to microseconds; derive the UTC date in Java.
- **Error mapping:**
  - Keep the expected HTTP mappings: 400 (validation or malformed JSON), 404 (unknown or malformed code), 405, 415, 410 (expired, brownfield), 429 (Scenario C), and 503 for the approved database-availability exceptions and code exhaustion.
  - **Only unexpected errors return 500.**
  - Errors are `application/problem+json` with no stack traces.

## Security and privacy
- Validate URLs strictly:
  - **reject** whitespace (never trim), control characters, CR/LF and userinfo;
  - reject non-HTTP(S) schemes and inputs over 2,048 characters;
  - require ASCII or punycode hosts.
- Never fetch destination URLs and never resolve DNS.
- Build the generated `shortUrl` from the configured base URL (`app.base-url`). **Never** use the request `Host` or forwarded headers.
- There are two different `Location` headers:
  - **Create response** (`201`): `Location` is the **relative resource URI** `/api/v1/urls/{shortCode}`.
  - **Redirect response** (`302`): `Location` is the **ASCII-safe representation of the stored destination URL**. The stored URL itself is kept exactly as submitted.
- **Logs:**
  - log only the short code, event type and a sanitized error category;
  - **no destination URLs, destination hostnames, IPs, user agents or secrets**;
  - no SQL parameter logging;
  - no raw database or JSON-parser messages.
- Expose only `health` on Actuator, with details hidden.
- Never commit secrets, `.env` files, credentials, confidential assignment material or raw transcripts.

## Quality gates
- `./mvnw verify` green.
- Critical AC tests green.
- Secret scan clean before any push.
- Spotless and SpotBugs attempted. A Java 25 formatter problem gets a 15-minute timebox, and any exception needs human acceptance.
- JaCoCo ≥ 80% on `service`, `domain` and `validation`, enforced at final validation.
- **Never report a skipped or failed check as passed. Never fabricate tests, results, measurements, timings or approvals.**

## AI development log (`docs/ai-development-log.md`)
For each significant task, add the next sequential `AI-NNN` entry recording:
- intent and a sanitized prompt;
- the recommendation;
- artifacts;
- actual validation evidence;
- actual elapsed time (machine clock);
- the Git reference, once commits exist.

Leave the human disposition and rationale as `Pending` until the human provides them. Keep elapsed time separate from focused effort. Write "Not recorded" rather than guessing.

## Stop and ask the human before
- architecture, API or schema changes beyond the approved design;
- security controls;
- new dependencies;
- scope changes;
- destructive commands;
- any `git commit`, push, remote creation, tag or publication;
- installing software or changing system or global configuration.

Commit messages for AI-assisted commits carry the trailer `AI-Assisted: generated | edited | reviewed`.
