# URL Shortener

A runnable URL shortener prototype: create short links, redirect, count redirects (total and per UTC day) and expire links. It is built as an engineer-led, AI-assisted engineering exercise across greenfield, brownfield and ambiguous-requirement scenarios.

> **Status:** Phase 3, MVP 2 (core shortening). Create and redirect work end to end. Analytics, link details and expiry come in later increments. See [docs/project-status.md](docs/project-status.md).

## Prerequisites
- JDK 25
- Docker (with Compose v2)
- Git Bash or another POSIX shell on Windows

## Run
```bash
cp .env.example .env              # then set a local-only POSTGRES_PASSWORD in .env
docker compose up -d --wait       # PostgreSQL 18 on 127.0.0.1:5432
./mvnw spring-boot:run            # app on http://localhost:8080
curl -i http://localhost:8080/actuator/health   # expect HTTP 200 {"status":"UP",...}
```
To stop, press Ctrl+C for the app, then run `docker compose stop`. Data is kept in the `pgdata` volume.

## API (MVP 2)
With the app running (see above):

```bash
# Create a short link -> 201, Location: /api/v1/urls/{shortCode}
curl -i -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/docs?page=1#top"}' \
  http://localhost:8080/api/v1/urls
# {"shortCode":"d9knCE6","shortUrl":"http://localhost:8080/r/d9knCE6",
#  "originalUrl":"https://example.com/docs?page=1#top","createdAt":"2026-12-02T13:03:40.522842Z"}

# Redirect (curl does not follow it) -> 302, Location: <destination>, Cache-Control: no-store
curl -i http://localhost:8080/r/d9knCE6

# HEAD -> same status and headers, no body
curl -I http://localhost:8080/r/d9knCE6

# Invalid URL -> 400 application/problem+json
curl -i -H 'Content-Type: application/json' -d '{"originalUrl":"javascript:alert(1)"}' \
  http://localhost:8080/api/v1/urls

# Unknown or malformed code -> 404 application/problem+json
curl -i http://localhost:8080/r/Zz9Zz9Z
```

Behaviour:
- `shortUrl` is built from `app.base-url` (`APP_BASE_URL`, default `http://localhost:8080`), never from the request `Host` or forwarded headers.
- URLs must be absolute `http`/`https`, at most 2,048 characters, with an ASCII or punycode host and no user info, whitespace or control characters. They are stored exactly as submitted (never trimmed) and are never fetched.
- The redirect `Location` is the ASCII-safe form of the stored URL: non-ASCII characters are percent-encoded. A maximum-length non-ASCII URL can produce a `Location` header of about 18 KB, so the server allows 24 KB response headers; some proxies and clients cap headers at 8 KB.
- Every error is RFC 9457 `application/problem+json`: 400, 404, 405, 415, 503 (database unavailable or no free code after 3 attempts) and 500. Details never echo the submitted URL.
- Each create returns a new, independent link, even for a repeated destination. Redirects are not counted yet (analytics arrive in MVP 3).

## Test
```bash
./mvnw verify    # unit + Testcontainers integration tests, Spotless check, SpotBugs
```
The tests start their own PostgreSQL container, so Docker must be running. They do not need `.env`. Run `./mvnw spotless:apply` to fix formatting.

## Stack
Java 25, Spring Boot 4.1.3, Spring JDBC, PostgreSQL 18, Flyway, Maven Wrapper, JUnit 6, Testcontainers 2, Docker Compose.

## Documentation
| Document | Purpose |
|---|---|
| [docs/project-status.md](docs/project-status.md) | Where the project is now: phase, branch, next actions |
| [docs/requirements.md](docs/requirements.md) | Approved requirements and decisions (source of truth) |
| [docs/architecture.md](docs/architecture.md) | Architecture, API, schema, ADRs |
| [docs/validation-and-summary.md](docs/validation-and-summary.md) | Actual validation evidence |
| [docs/ai-development-log.md](docs/ai-development-log.md) | Traceable AI contributions and human decisions |
| [AGENTS.md](AGENTS.md) | Engineering rules for AI agents |

## Limitations
This is a local prototype with no authentication. It is not intended to be deployed as a public service. See `docs/requirements.md` §9a.
