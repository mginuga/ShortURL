# URL Shortener — Evaluator Quick Start
Estimated evaluation time: 10–15 minutes. Commands are for a POSIX shell (macOS or Linux terminal, or Git Bash on Windows).

> **Verification note:** Steps 3–6 and 8 were run on 2026-12-02 against the accepted code on Windows 11 with Docker Desktop; the sample outputs come from those runs. The clean-checkout run is recorded in `docs/validation-and-summary.md` (Final validation).

## Step 1 — Prerequisites
- **Steps 2–6 and 8 need only Git, Docker (Desktop or Engine) with Compose v2, and `curl`.** The app image builds the code inside Docker, so no local Java or Maven is needed.
- Ports `8080` and `5432` must be free on `127.0.0.1`.
- **Step 7 (the automated test suite) also needs JDK 25.** The Maven wrapper downloads Maven but not a JDK. If you only have Docker, use the results of the public CI run instead (Step 7).

## Step 2 — Clone the accepted release
```bash
git clone https://github.com/mginuga/ShortURL.git
cd ShortURL
git checkout v1.0-submission
```

## Step 3 — Configure and start
```bash
cp .env.example .env
# Optional: edit .env and change POSTGRES_PASSWORD to any local-only value (the file is git-ignored)
docker compose --profile app up -d --build --wait
```
`--wait` returns once both containers are healthy. With a warm Docker cache this took 39 s; the first build on a clean machine also downloads images and Maven dependencies.

## Step 4 — Verify application health
```bash
docker compose --profile app ps          # app and postgres: "Up … (healthy)"
curl -s http://localhost:8080/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}
```
Only `health` is exposed on Actuator, and its `UP` status includes the database check.

## Step 5 — Explore the APIs
- Swagger UI: http://localhost:8080/swagger-ui/index.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

## Step 6 — Demonstrate the three scenarios
Paste each block as-is. The `code_of` helper extracts `shortCode` from the JSON response.
```bash
B=http://localhost:8080
code_of() { sed -E 's/.*"shortCode":"([^"]+)".*/\1/'; }
```

### A. Greenfield: create, redirect, analytics
```bash
CODE=$(curl -s -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/docs?page=1"}' $B/api/v1/urls | code_of); echo "$CODE"
curl -s -o /dev/null -w '%{http_code} %{redirect_url}\n' $B/r/$CODE
# 302 https://example.com/docs?page=1
curl -s -I -o /dev/null -w '%{http_code}\n' $B/r/$CODE   # HEAD: 302, but not counted
curl -s $B/api/v1/urls/$CODE; echo             # details: "totalRedirects":1, lastAccessedAt, "status":"ACTIVE"
curl -s $B/api/v1/urls/$CODE/analytics; echo   # {"totalRedirects":1,"daily":[{"date":"…","count":1}],...}
```

### B. Brownfield: link expiry (Flyway V2)
```bash
# An expiry 20 seconds from now, in UTC (GNU date, or the BSD/macOS form as a fallback)
EXP=$(date -u -d '+20 seconds' +%Y-%m-%dT%H:%M:%SZ 2>/dev/null || date -u -v+20S +%Y-%m-%dT%H:%M:%SZ)
E=$(curl -s -H 'Content-Type: application/json' \
  -d "{\"originalUrl\":\"https://example.com/sale\",\"expiresAt\":\"$EXP\"}" $B/api/v1/urls | code_of)
echo "$E expires at $EXP"
curl -s -o /dev/null -w 'before expiry: %{http_code}\n' $B/r/$E    # 302
sleep 21
curl -s -w ' %{http_code}\n' $B/r/$E
# {"detail":"Short link has expired.","status":410,"title":"Gone","type":"about:blank",...} 410
curl -s $B/api/v1/urls/$E; echo            # 200, "status":"EXPIRED", history kept

curl -s -w ' %{http_code}\n' -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/x","expiresAt":"2020-01-01T00:00:00Z"}' $B/api/v1/urls
# "expiresAt must be later than the creation time." 400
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
# HTTP/1.1 429 and Retry-After: <seconds>. The spoofed X-Forwarded-For does not bypass the limit.
curl -s -o /dev/null -w '%{http_code}\n' $B/r/$CODE   # 302: redirects are not rate-limited
```
The earlier steps' attempts, including the 400s, count toward the same 60-second window. So the `429` starts as soon as 10 attempts have been used, often partway through the loop (from the 4th or 5th iteration in the verified runs). Wait about 60 s and creation works again.

Under Docker Desktop, every request from the host reaches the container from the same gateway address, so all local clients share one limit. This is expected; see the residual risks in `docs/requirements.md` §15.

Self-reference rejection (the configured `APP_BASE_URL` host) is covered by the automated tests. With the default base URL it is reported as `localhost`.

**Optional runtime checks** (Docker only):
- `scripts/smoke.sh` asserts create, redirect, HEAD, counts, errors, restarts and a database outage. It exits non-zero on any mismatch. Run it after the rate-limit window has passed.
- `scripts/perf.sh` runs the k6 redirect workload.

## Step 7 — Run automated validation
**With JDK 25 and Docker running.** The tests start their own disposable PostgreSQL container and need no `.env`.
```bash
./mvnw verify
```
Expected results:
- `Tests run: 306, Failures: 0, Errors: 0, Skipped: 0`;
- the Spotless check passes;
- SpotBugs `BugInstance size is 0`;
- JaCoCo `All coverage checks have been met` (≥ 80% line coverage on `service`, `domain` and `validation`);
- `BUILD SUCCESS`.

Measured on the reference machine: 79 s to 3 min 7 s (the slower run downloaded the JaCoCo plugin and ran alongside an image scan). `ERROR … event=unexpected_error category=internal` log lines are expected; they come from tests that deliberately inject failures.

**With Docker only:** the same `./mvnw verify` and the secret scan run in GitHub Actions on every push to `main` (the **CI** workflow, in the repository's **Actions** tab).

## Step 8 — Stop the application
```bash
docker compose --profile app stop          # data is kept in the pgdata volume
docker compose --profile app up -d --wait  # restart later: links and counts are still there
```
Verified: a link's `totalRedirects` was unchanged after a stop and restart.

**Never run `docker compose down -v`**: it deletes the database volume. `docker compose --profile app down` without `-v` removes the containers but keeps the volume.
