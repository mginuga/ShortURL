# Scenarios

> **How were the scenarios executed?** Narratives for the three approved scenarios. Evidence lives in `docs/validation-and-summary.md`; decisions and AI contributions are in `docs/ai-development-log.md`.

| Scenario | Tag | Status |
|---|---|---|
| A: Greenfield (MVP 1–3) | `v0.1-greenfield` → `fe7370a9` | Accepted (AI-027) |
| B: Brownfield, link expiry (Flyway V2) | `v0.2-brownfield` → `176c697c` | Accepted by the human; merged as PR #3 (AI-031) |
| C: Abuse controls | `v0.3-abuse-controls` (not created) | Implemented on `feature/abuse-controls`; awaiting ChatGPT review and human acceptance (AI-032) |

## Scenario B — Brownfield enhancement: link expiry

### Accepted baseline and existing behaviour
- **Code baseline:** `v0.1-greenfield` → `fe7370a9`, the merge of PR #2, with 187 tests passing (MVP 3 evidence).
  - `feature/brownfield` was created from `26ea4ea`. That commit adds only the greenfield closure docs on top of the tag (4 doc files; no code, test or config change), so the AI log continues in order.
- **Existing behaviour that must be preserved:**
  - create returns 201;
  - GET redirect returns 302 and is counted; HEAD returns 302 and is not counted;
  - unknown or malformed codes return 404;
  - details and analytics return 200 with `status: ACTIVE`;
  - analytics are recorded by one atomic CTE with failure isolation;
  - 503 for the approved database-availability exceptions; 500 for anything else.
- **Schema:** Flyway V1 only (`short_link`, `link_daily_stat`). Existing data must survive unchanged (NFR-12).

### Brownfield assessment (read-only, before any change)
The assessment was carried out on the accepted code before implementation. ChatGPT independently reviewed it and agreed, subject to the human's scope refinements.

Every finding is a **prospective change-impact finding**: a place where adding expiry would go wrong if done naively. None is a confirmed defect in the greenfield baseline, and none is an AI hallucination.

| ID | Finding | Disposition |
|---|---|---|
| B01 | `RedirectService` reads the `Clock` twice: once implicitly for the lookup decision, once in `recordSafely`. Expiry needs **one** decision instant for the expiry check and the analytics timestamp. | **Accepted**: refactor |
| B02 | PostgreSQL rounds sub-microsecond timestamps. An `expiresAt` within 1 µs of `createdAt` could pass a Java check and then violate the V2 CHECK constraint, giving 500. Truncate to µs before comparing. | **Accepted**: feature |
| B03 | A V2 CHECK violation (`DataIntegrityViolationException`) would fall through to 500. Keep 500 (a programming defect, not client input), and prove that validation makes it unreachable. | **Accepted**: feature + tests |
| B04 | `LinkController` hard-codes `LinkStatus.ACTIVE` twice. Status needs one computed rule. | **Accepted**: refactor, then feature |
| B05 | Three `short_link` reads (`findByShortCode`, `findDetails`, `findAnalytics`) each list their own columns. Missing `expires_at` in one would fail silently. | **Accepted**: refactor (shared column list), plus a test per endpoint |
| B06 | The suite applies all migrations at startup, so there is no V1 → V2 regression seam (NFR-12, AC-08.6). | **Accepted**: refactor (isolated database), then a feature test |
| B07 | The concurrency reader thread stops only on the happy path, and the shared `HttpClient` has no per-request timeout. | **Accepted**: refactor |
| B08 | `IntegrationTest` wipes the shared tables before each test. Migration evidence must not share that database. | **Accepted**: covered by B06's isolated database |
| B09 | `findAnalytics` maps rows with `listOfRows()` and raw casts; a `RowMapper` would be type-safe. | **Deferred** (human). Touched only as far as needed to read `expires_at`. |
| B10 | HEAD on an expired link must also return 410, so the expiry check belongs in the shared resolve path, not the counting path. | **Accepted**: feature |
| B11 | The real PostgreSQL `statement_timeout` exception translation, and so the sanitized `timeout` category, was only tested with a mock (FV-04). | **Accepted**: refactor (verified against the real database) |

### Impacted components
| Layer | Component | Change |
|---|---|---|
| Schema | `V2__add_link_expiry.sql` (new) | Nullable `expires_at`, named CHECK `expires_at > created_at`. No backfill, no index, no stored status. |
| Persistence | `LinkRepository` | Insert `expires_at`; read it in all three queries (shared column list) |
| Domain | `Link`, `LinkDetails`, `LinkAnalytics`, `LinkStatus` | `expiresAt`; one expiry rule (`LinkStatus.at`); `EXPIRED` |
| Validation | Expiry parsing (new) | ISO-8601 with an offset, normalized to UTC µs; sanitized 400 |
| Service | `LinkService`, `RedirectService` | One decision instant; 410 for expired; status computed |
| API | Create request and response, details, `ApiExceptionHandler`, OpenAPI | `expiresAt`, 410, `EXPIRED` |
| Tests | Base helpers, migration regression, expiry acceptance, walking skeleton | Timeouts and cleanup; V1 → V2; boundaries; V2-aware schema assertions |

Dependencies: none new. Flyway's Java API (already on the classpath) drives the isolated migration test.

### Migration and backward-compatibility risks
- `ADD COLUMN … NULL` with no default is a metadata-only change (no table rewrite). Existing rows read `NULL`, meaning "never expires" (AC-08.6).
- The CHECK constraint holds for every existing row because `expires_at` is null there.
- Clients that omit `expiresAt`, or send null, get exactly the greenfield behaviour. Responses gain an additive, nullable `expiresAt` field.
- Rollback: V2 is additive. A rollback would need a new forward migration; applied migrations are never edited.

### Refactoring versus functional change
- **Commit 1, refactor (no behaviour change):** B01, B04 (status from one place, still always `ACTIVE`), B05, B06 (isolated-database seam with V1-only evidence), B07, B11. The suite must stay at 187 or more, with no weakened assertions.
- **Commit 2, feature:** V2, FR-08 (AC-08.1 to AC-08.6), B02, B03, B10, AC-06.3 (410 not counted), AC-11.3 docs.

### Human-approved scope and deferred items
- **In scope:** FR-08 as approved (H-06), B01–B08, B10, B11.
- **Out of scope:** TTL input, a maximum horizon, deletion or deactivation, cleanup jobs, stored status, authentication, abuse controls (Scenario C).
- **Deferred:** B09 (RowMapper).

### Execution record
| Step | Commit | Evidence |
|---|---|---|
| B-T01 assessment and B-T02 refactor | `e29f447` (10:37:22) | 189 tests green; B11 confirmed against PostgreSQL (`QueryTimeoutException`, 57014). AI-028. |
| B-T03 V2 and expiry; B-T04 assurance | feature commit (SHA in the PR and the exit report) | 230 tests green; V1 → V2 regression in an isolated database; 2 mutations detected. AI-029. |

**Outcome:**
- The V1 → V2 change is additive and backward compatible.
- Pre-V2 links keep their data and never expire.
- Expiry is one computed rule, evaluated at one decision instant shared with analytics.
- Expired links return 410 for GET and HEAD and are never counted; their history stays readable.

Details: `docs/validation-and-summary.md` § Scenario B.

**Independent assurance follow-up (AI-030):** ChatGPT gave a conditional PASS. BR-01: the PostgreSQL bound was verified in the real database. BR-02: the Compose runtime check migrated the real volume from V1 to V2 with its data unchanged, and the expiry lifecycle passed at runtime. BR-03: the decision instant is now taken after a successful lookup. BR-04: the migration test is qualified as service- and repository-level, complemented by the BR-02 runtime evidence.

**Assumptions for human review** (AI-029):
- additive `expiresAt` in the create and details responses;
- 400 above the largest storable PostgreSQL timestamp;
- an empty string is malformed;
- lower-case `t`/`z` is accepted.

## Scenario C — Ambiguous requirement: abuse controls
**Original requirement (ambiguous):** "Make the URL shortener safe from abuse."

### Discovery (read-only)
Claude Code delivered a read-only assessment. ChatGPT then reviewed it independently. It covered:
- **Ambiguities:** safe for whom (the service, people clicking links, internal networks, data integrity); abuse by whom (anonymous clients only, since there is no authentication); what response (block, throttle or detect); which endpoints; which deployment (one instance, possibly behind a proxy).
- **Abuse scenarios A1–A10:**
  - A1 unlimited creation;
  - A2 redirect and read flooding and count inflation;
  - A3 code scanning;
  - A4 self-reference loops;
  - A5 IP-literal and `localhost` destinations, a browser-side pivot (not SSRF, because the server never fetches);
  - A6 phishing;
  - A7 limiter exhaustion;
  - A8 oversized bodies;
  - A9 header and Unicode tricks (already covered);
  - A10 sensitive data in logs.
- **Alternatives:**

  | Option | Outcome |
  |---|---|
  | O1 fixed-window in-memory limiter | Chosen |
  | O2 token bucket or sliding window | Rejected: more code for little gain |
  | O3 Bucket4j, Redis or a gateway | Rejected: new dependency or infrastructure; listed as the production path |
  | O4 host rules | Chosen |
  | O5 host denylist | Rejected (Q9) |
  | O6 reputation API | Rejected: network calls, keys, privacy |
  | O7 CAPTCHA or API keys | Rejected: no authentication in scope |
  | O8 per-address count deduplication | Rejected: would store IPs, which §7 forbids |

- **Clarification questions:** Q1–Q11, each with a recommended default.

### Human decisions
The human recorded these decisions in `docs/requirements.md` §15. Where they conflict with the discovery recommendations, the human's decisions win.

**Recommendations the human rejected or changed:**
- **Q2:** rate-limit **creation only**. The recommendation to also limit redirect, details and analytics was rejected.
- **Q6:** at capacity, **refuse new keys** (429). This replaces the recommended "create fails closed and access fails open" split, which no longer applies because only creation is limited.
- **Q10:** the 8 KB body limit is **deferred**. Whether the gap exists was **not verified** in this increment and stays a residual risk.

**Q7:** the "about 1 MB" footprint estimate from discovery is withdrawn. It was never measured.

### Execution (C-T01 to C-T05)
**Brownfield closure:**
- Tag `v0.2-brownfield` (annotated) → `176c697c`, whose tree is identical to the reviewed `89311a0`.
- `feature/abuse-controls` branched from `176c697c`. The closure docs are part of this branch's commit, because the brief forbids a separate commit on `main`.

**Rate limiting:**
- `CreationRateLimitInterceptor` runs after MVC handler mapping and before the request body is read. So invalid attempts consume the quota, and refused attempts never reach validation or the database.
- `CreationRateLimiter`:
  - one lock over a bounded `HashMap` (strict capacity under concurrency);
  - window start = the key's first attempt;
  - expired entries removed only when at capacity, and only once one can have expired.
- The client key is `getRemoteAddr()` parsed by `InetAddress.ofLiteral` (no DNS). IPv4-mapped addresses → IPv4; IPv6 → /64.
- A limiter or key failure propagates, giving 500 and no create (fails closed).

**Destination rules (`UrlValidator`):**
- Rejects bracketed hosts and hosts whose last label is numeric (decimal or `0x` hexadecimal), which covers every WHATWG IPv4 form.
- Rejects `localhost` and `*.localhost`.
- Rejects the exact `app.base-url` host (case-insensitive, any port).
- Stored links are never revalidated.

**Changes to baseline tests (documented, no assertion weakened):**
- `UrlValidatorTests.acceptsValidHttpUrls` no longer lists `https://192.0.2.10/path` or `https://[2001:db8::1]:8080/path`. Both are now explicitly prohibited by Q4 and are asserted as `IP_LITERAL` rejections in `rejectsIpLiteralHostsInEveryForm`.
- `UrlValidator` now needs `AppProperties`. The constructor calls in `UrlValidatorTests` and `LinkServiceTests` were updated mechanically.
- `IntegrationTest`, the shared base:
  - sets `app.abuse.create-limit=100000`, because every functional test shares the peer address 127.0.0.1;
  - clears the limiter in `@BeforeEach`.

  The limiter stays active in those tests. The production default (10) is verified in `RateLimitIntegrationTests`, which has its own context.
