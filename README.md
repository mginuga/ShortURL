# URL Shortener

A runnable URL shortener prototype: create short links, redirect, count redirects (total and per UTC day) and expire links. It is built as an engineer-led, AI-assisted engineering exercise across greenfield, brownfield and ambiguous-requirement scenarios.

> **Status:** All three scenarios are accepted and merged: greenfield (`v0.1-greenfield`), brownfield expiry (`v0.2-brownfield`) and abuse controls (PR #4). The submission release is `v1.0-submission`. See [docs/project-status.md](docs/project-status.md).

> **Evaluators: start with the [Evaluator Quick Start](docs/evaluator-quick-start.md)** (10–15 minutes, needs only Git and Docker). The [engineering summary](docs/engineering-summary.md) explains how it was built.

## Prerequisites
- **Run the app (Option A): only Git and Docker** (with Compose v2). The image builds the app; no local Java or Maven is needed.
- **Run from source or run the tests: JDK 25** as well. The Maven wrapper downloads Maven, but not a JDK. Tests also need Docker (Testcontainers).
- Git Bash or another POSIX shell on Windows.

## Run
Create a local `.env` first: `cp .env.example .env`, then set a local-only `POSTGRES_PASSWORD`. Compose and the app both read it; it is git-ignored.

**Option A: everything in containers**
```bash
docker compose --profile app up -d --build --wait   # PostgreSQL + app, both healthy
curl -i http://localhost:8080/actuator/health        # HTTP 200 {"status":"UP",...}
docker compose --profile app stop                    # data is kept in the pgdata volume
```

**Option B: database in a container, app from source (for development)**
```bash
docker compose up -d --wait       # PostgreSQL 18 on 127.0.0.1:5432
./mvnw spring-boot:run            # app on http://localhost:8080
```
Stop with Ctrl+C, then `docker compose stop`.

Both bind to `127.0.0.1` only. Never use `docker compose down -v`: it deletes the data volume.

## API
Interactive docs: http://localhost:8080/swagger-ui/index.html. OpenAPI JSON: http://localhost:8080/v3/api-docs.

```bash
# Create -> 201, Location: /api/v1/urls/{shortCode}
curl -i -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/docs?page=1#top"}' \
  http://localhost:8080/api/v1/urls
# {"shortCode":"d9knCE6","shortUrl":"http://localhost:8080/r/d9knCE6",
#  "originalUrl":"https://example.com/docs?page=1#top","createdAt":"2026-12-02T13:03:40.522842Z","expiresAt":null}

# Create with an optional absolute expiry (ISO-8601 with an offset; stored as UTC, µs precision)
curl -i -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/sale","expiresAt":"2026-12-31T23:59:59+01:00"}' \
  http://localhost:8080/api/v1/urls
# {..., "expiresAt":"2026-12-31T22:59:59Z"}

# Redirect (curl does not follow it) -> 302, Location: <destination>, Cache-Control: no-store. Counted.
curl -i http://localhost:8080/r/d9knCE6

# HEAD -> same status and headers, no body. Never counted.
curl -I http://localhost:8080/r/d9knCE6

# Details -> 200
curl http://localhost:8080/api/v1/urls/d9knCE6
# {"shortCode":"d9knCE6","shortUrl":"http://localhost:8080/r/d9knCE6","originalUrl":"https://example.com/docs?page=1#top",
#  "createdAt":"2026-12-02T13:03:40.522842Z","expiresAt":null,"lastAccessedAt":"2026-12-02T13:05:02.118230Z",
#  "totalRedirects":3,"status":"ACTIVE"}

# Analytics -> 200 (UTC days, ascending, only days with redirects)
curl http://localhost:8080/api/v1/urls/d9knCE6/analytics
# {"shortCode":"d9knCE6","status":"ACTIVE","totalRedirects":3,"daily":[{"date":"2026-12-02","count":3}]}

# Errors -> application/problem+json
curl -i -H 'Content-Type: application/json' -d '{"originalUrl":"javascript:alert(1)"}' \
  http://localhost:8080/api/v1/urls     # 400
curl -i http://localhost:8080/r/Zz9Zz9Z   # 404 (unknown); /r/bad is malformed -> 404
# An expired link: GET and HEAD /r/{code} -> 410 (not counted); details and analytics -> 200, "status":"EXPIRED"
```

### Behaviour
- **Short URLs:** built from `app.base-url` (`APP_BASE_URL`, default `http://localhost:8080`), never from the request `Host` or forwarded headers.
- **Validation:** absolute `http`/`https`, at most 2,048 characters, ASCII or punycode host, no user info, whitespace or control characters. URLs are stored exactly as submitted (never trimmed) and never fetched.
- **Redirect `Location`:** the ASCII-safe form of the stored URL (non-ASCII is percent-encoded). A maximum-length non-ASCII URL can produce a header of about 18 KB, so the server allows 24 KB response headers; some proxies and clients cap headers at 8 KB.
- **Counting:** each successful `GET /r/{code}` is one *recorded redirect decision*. It is not a confirmed visit or a unique visitor, and bots are included. HEAD, unknown codes and malformed codes are never counted. The total, the daily count (by UTC date) and `lastAccessedAt` are updated atomically in one SQL statement; `lastAccessedAt` never moves backwards; the total always equals the sum of the daily counts. If recording fails (for example a lock timeout), the redirect is **still returned**, the count is lost, and the internal counter `shortener.analytics.failures` is incremented. Metrics are not exposed over HTTP; only `/actuator/health` is.
- **Errors:** RFC 9457 `application/problem+json`: 400 (invalid URL or JSON), 404 (unknown or malformed code), 405, 415, 503 (database unavailable, or no free code after 3 attempts), 500 (unexpected). Details never echo the submitted URL.
- **Independent links:** each create returns a new link, even for a repeated destination.
- **Expiry (FR-08):** `expiresAt` is optional. It must be an absolute ISO-8601 date-time **with an offset** (`Z` or `±hh:mm`) and later than the creation time; otherwise 400. There is no TTL input and no maximum horizon. It is normalized to UTC and truncated to microseconds. A link is expired when the current time is **at or after** `expiresAt`: GET and HEAD then return **410** and are not counted. Details and analytics stay available with `status: EXPIRED` and the full history. Links created before the V2 migration never expire.

## Abuse controls (Scenario C)
- `POST /api/v1/urls` is rate-limited per client address: 10 attempts per 60 s by default, including invalid attempts. Beyond that it returns `429` problem+json with `Retry-After`. Redirects, details, analytics, health and docs are not limited.
- The client address is the TCP peer only; `X-Forwarded-For` and `Forwarded` are ignored. IPv6 is grouped by /64. At most 10,000 addresses are tracked in memory, per instance; limits reset on restart.
- New destinations are rejected (400) if the host is an IP literal (any IPv4 or IPv6 form, including `2130706433` or `0x7f.1`), `localhost` or `*.localhost`, or the shortener's own host. Existing links are not revalidated. No DNS lookups are made.
- Settings: `app.abuse.create-limit`, `app.abuse.create-window`, `app.abuse.max-tracked-keys` (validated at startup).
- Residual risks and the production path: `docs/requirements.md` §15 and `docs/architecture.md` §10.

## Test
```bash
./mvnw verify          # unit + Testcontainers integration tests, Spotless check, SpotBugs
scripts/secret-scan.sh # gitleaks over staged files and all Git history (needs Docker)
```
The tests start their own PostgreSQL container, so Docker must be running. They do not need `.env`. Run `./mvnw spotless:apply` to fix formatting.

**Runtime smoke, persistence and outage check** (Option A running):
```bash
scripts/smoke.sh   # create/redirect/HEAD/details/analytics, app restart, DB container recreate, DB stop/start
```
It asserts every status and count and exits non-zero on any mismatch. It creates disposable links and never deletes the volume, and prints measured outage response times.

**Performance workload** (Option A running; Docker only): `scripts/perf.sh` runs the k6 redirect workload (NFR-05).

**Coverage:** `./mvnw verify` enforces JaCoCo ≥ 80% line coverage on `service`, `domain` and `validation`; the report is in `target/site/jacoco/index.html`. CI runs the same gates on every push to `main` and every PR (`.github/workflows/ci.yml`).

## Stack
Java 25, Spring Boot 4.1.3, Spring JDBC, PostgreSQL 18, Flyway, springdoc-openapi 3.1.1, Maven Wrapper, JUnit 6, Testcontainers 2, Docker Compose. Images are pinned by digest.

## Documentation
| Document | Purpose |
|---|---|
| [docs/engineering-summary.md](docs/engineering-summary.md) | Executive engineering summary: operating model, scenarios, validation, risks |
| [docs/retrospective.md](docs/retrospective.md) | Retrospective: what worked, what did not, recommendations |
| [docs/evaluator-quick-start.md](docs/evaluator-quick-start.md) | 10–15 minute evaluator walkthrough: start, health, Swagger, the three scenarios, tests, shutdown |
| [docs/project-status.md](docs/project-status.md) | Where the project is now: phase, branch, next actions |
| [docs/requirements.md](docs/requirements.md) | Approved requirements and decisions (source of truth) |
| [docs/architecture.md](docs/architecture.md) | Architecture, API, schema, ADRs |
| [docs/validation-and-summary.md](docs/validation-and-summary.md) | Actual validation evidence and the AC → test matrix |
| [docs/ai-development-log.md](docs/ai-development-log.md) | Traceable AI contributions and human decisions |
| [AGENTS.md](AGENTS.md) | Engineering rules for AI agents |

## Limitations
- A local prototype with no authentication, so not for deployment as a public service.
- Open redirect by design. Abuse controls are limited to creation rate limiting and destination host rules (see "Abuse controls"); there is no phishing or reputation check.
- Counts include bots and are not unique visitors. Analytics are written synchronously; a failed write loses that count (visible only through the internal metric).
- Single database and single instance. A very hot link serializes its writes on one row.
- Swagger UI and `/v3/api-docs` are public on the app port.
- Performance has only been measured locally (k6 is still pending).
- With a hung (paused) database, a request takes about 5.0 s to return 503, marginally above the 5 s local target (accepted limitation HD-03). A stopped database answers in about 2.1 s.

See `docs/requirements.md` §9a and `docs/architecture.md` §8.
