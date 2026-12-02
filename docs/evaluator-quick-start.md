# URL Shortener — Evaluator Quick Start
Estimated evaluation time: 10–15 minutes. Commands are for a POSIX shell (macOS or Linux terminal, or Git Bash on Windows).

> **Verification note:** Steps 3–6 and 8 were executed on 2026-12-02 against the Scenario C code (`feature/abuse-controls` @ `18b6085`) on Windows 11 with Docker Desktop. The outputs below are from that run. Step 7 figures come from the same commit's `./mvnw verify` run.

## Step 1 — Prerequisites
- Git, and Docker Desktop (or Docker Engine) with Compose v2.
- Ports `8080` and `5432` free on `127.0.0.1`.
- `curl`.
- **The runtime (Steps 3–6) needs no Java or Maven.** The app image is built inside Docker.
- **The automated tests (Step 7) need JDK 25** plus a running Docker. The Maven wrapper downloads Maven itself but not a JDK.

## Step 2 — Clone the accepted release
```bash
git clone https://github.com/mginuga/ShortURL.git
cd ShortURL
git checkout v1.0-submission
```

## Step 3 — Configure and start
```bash
cp .env.example .env
# Edit .env: set POSTGRES_PASSWORD to any local-only value (the file is git-ignored)
docker compose --profile app up -d --build --wait
```
The first run builds the image; its duration on a clean machine was not measured. `--wait` returns once both containers are healthy (measured: 39 s with a warm Docker cache).

## Step 4 — Verify application health
```bash
docker compose --profile app ps          # app and postgres: "Up … (healthy)"
curl -s http://localhost:8080/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}
```
Only `health` is exposed on Actuator. The database health is part of the `UP` status.

## Step 5 — Explore the APIs
- Swagger UI: http://localhost:8080/swagger-ui/index.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

## Step 6 — Demonstrate the three scenarios
```bash
B=http://localhost:8080
```

### A. Greenfield: create, redirect, analytics
```bash
curl -s -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/docs?page=1"}' $B/api/v1/urls
# 201 {"shortCode":"J9ylGVx","shortUrl":"http://localhost:8080/r/J9ylGVx",...,"expiresAt":null}

CODE=J9ylGVx   # use the shortCode from your response
curl -s -o /dev/null -w '%{http_code} %{redirect_url}\n' $B/r/$CODE
# 302 https://example.com/docs?page=1
curl -s $B/api/v1/urls/$CODE              # details: totalRedirects, lastAccessedAt, status ACTIVE
curl -s $B/api/v1/urls/$CODE/analytics    # {"totalRedirects":1,"daily":[{"date":"…","count":1}],...}
```
`HEAD` requests (`curl -I`) redirect but are not counted.

### B. Brownfield: link expiry (Flyway V2)
```bash
EXP=$(date -u -d '+20 seconds' +%Y-%m-%dT%H:%M:%SZ)   # macOS: date -u -v+20S +%Y-%m-%dT%H:%M:%SZ
curl -s -H 'Content-Type: application/json' \
  -d "{\"originalUrl\":\"https://example.com/sale\",\"expiresAt\":\"$EXP\"}" $B/api/v1/urls
E=<shortCode>
curl -s -o /dev/null -w '%{http_code}\n' $B/r/$E      # 302 (still active)
# wait 20 seconds, then:
curl -s $B/r/$E
# 410 {"detail":"Short link has expired.","status":410,"title":"Gone","type":"about:blank",...}
curl -s $B/api/v1/urls/$E                             # 200, "status":"EXPIRED", history kept

curl -s -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/x","expiresAt":"2020-01-01T00:00:00Z"}' $B/api/v1/urls
# 400 "expiresAt must be later than the creation time."
```

### C. Abuse controls
**Forbidden destinations: 400, nothing stored**
```bash
for u in http://127.0.0.1/admin http://2130706433/ http://localhost:8080/; do
  curl -s -H 'Content-Type: application/json' -d "{\"originalUrl\":\"$u\"}" $B/api/v1/urls; echo
done
# "originalUrl must use a domain name, not an IP address" (twice)
# "originalUrl must not point to localhost"
```

**Creation rate limit: 10 attempts per 60 s per client address**
```bash
for i in $(seq 1 12); do
  curl -s -o /dev/null -w "$i:%{http_code} " -H 'Content-Type: application/json' \
    -d '{"originalUrl":"https://example.com/burst"}' $B/api/v1/urls
done; echo
curl -s -i -H 'Content-Type: application/json' -H 'X-Forwarded-For: 203.0.113.7' \
  -d '{"originalUrl":"https://example.com/burst"}' $B/api/v1/urls | grep -iE '^HTTP|^retry-after'
# 429 with Retry-After: <seconds>. The spoofed X-Forwarded-For does not bypass the limit.
curl -s -o /dev/null -w '%{http_code}\n' $B/r/$CODE   # 302: redirects are not rate-limited
```
Attempts from the earlier steps, including the 400s, count toward the same window. So the 429 starts as soon as 10 attempts have been used; in the verified run that was on the 4th iteration of the loop. Wait about 60 s and creation succeeds again.

Behind Docker Desktop, every request from the host reaches the container from the same gateway address, so all local clients share one limit. This is expected (see residual risks in `docs/requirements.md` §15).

Self-reference rejection (the configured `APP_BASE_URL` host) is not shown here. With the default base URL it is reported as `localhost`. It is covered by the automated tests.

## Step 7 — Run automated validation
Requires JDK 25 and a running Docker. The tests start their own disposable PostgreSQL container and need no `.env`.
```bash
./mvnw verify
```
Expected:
- `Tests run: 306, Failures: 0, Errors: 0, Skipped: 0`;
- the Spotless check passes;
- SpotBugs `BugInstance size is 0`;
- `BUILD SUCCESS`.

Measured run time is about 80 s on the reference machine, after dependencies were cached. `ERROR … event=unexpected_error category=internal` log lines are expected: they come from tests that deliberately inject failures.

Optional: `scripts/smoke.sh` and `scripts/smoke-expiry.sh` run runtime checks against the started stack.

## Step 8 — Stop the application
```bash
docker compose --profile app stop     # data is kept in the pgdata volume
docker compose --profile app up -d --wait   # restart later: links and counts are still there
```
Verified: a link's `totalRedirects` was unchanged after a stop and restart.

**Never run `docker compose down -v`.** It deletes the database volume. `docker compose --profile app down`, without `-v`, removes the containers but keeps the volume (standard Compose behaviour; not exercised in the verified run).
