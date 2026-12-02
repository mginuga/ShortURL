# URL Shortener

A runnable URL shortener prototype: create short links, redirect, count redirects (total and per UTC day) and expire links. It is built as an engineer-led, AI-assisted engineering exercise across greenfield, brownfield and ambiguous-requirement scenarios.

> **Status:** Phase 3, MVP 1 (walking skeleton). The app starts, migrates the database and serves a health check. Shortening and redirect endpoints arrive in MVP 2.

## Prerequisites
- JDK 25
- Docker (with Compose v2)
- Git Bash or another POSIX shell on Windows

## Run the walking skeleton
```bash
cp .env.example .env              # then set a local-only POSTGRES_PASSWORD in .env
docker compose up -d --wait       # PostgreSQL 18 on 127.0.0.1:5432
./mvnw spring-boot:run            # app on http://localhost:8080
curl -i http://localhost:8080/actuator/health   # expect HTTP 200 {"status":"UP",...}
```
To stop, press Ctrl+C for the app, then run `docker compose stop`. Data is kept in the `pgdata` volume.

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
