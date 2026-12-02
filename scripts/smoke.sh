#!/usr/bin/env sh
# Runtime smoke, persistence and outage check against the Compose stack (AC-04.1, AC-10.4, AC-11.2).
#
#   docker compose --profile app up -d --build --wait
#   scripts/smoke.sh
#
# Hard-fails (FV-02): every expected status and count is asserted. Any mismatch is reported,
# and the script exits 1 at the end (immediately if the link cannot be created).
# Creates disposable links, so the counts are smoke data, not analytics history.
# Creation is rate-limited (10 per 60 s per client): wait a minute after other demos if create fails.
# NEVER removes the database volume: containers are restarted or recreated, not deleted with -v.
# Timings are measurements on this machine, not guaranteed deadlines.
set -eu

BASE="${BASE:-http://localhost:8080}"
DEST="https://example.com/smoke?run=$(date +%s)"
FAILURES=0

step() { printf '\n== %s\n' "$*"; }
ms() { date +%s%3N; }
status() { curl -s -o /dev/null -w '%{http_code}' --max-time 30 "$@"; }
field() { sed -n "s/.*\"$1\":\([^,}]*\).*/\1/p" | tr -d '"'; }
check() { # check <label> <actual> <expected>
  if [ "$2" = "$3" ]; then
    echo "PASS $1: $2"
  else
    echo "FAIL $1: got '$2', expected '$3'" >&2
    FAILURES=$((FAILURES + 1))
  fi
}
total() { curl -s --max-time 30 "$BASE/api/v1/urls/$code" | field totalRedirects; }
wait_for() { # wait_for <url> <expected-status> <seconds>
  i=0
  while [ "$(status "$1")" != "$2" ]; do
    i=$((i + 1)); [ "$i" -gt $(($3 * 2)) ] && { echo "FAIL timeout waiting for $1 -> $2" >&2; exit 1; }
    sleep 0.5
  done
}

step "health"
check "health" "$(status "$BASE/actuator/health")" 200

step "create"
created=$(curl -s -w '\n%{http_code}' -H 'Content-Type: application/json' -d "{\"originalUrl\":\"$DEST\"}" "$BASE/api/v1/urls")
check "create status" "$(printf '%s' "$created" | tail -n 1)" 201
code=$(printf '%s' "$created" | head -n 1 | field shortCode)
[ -n "$code" ] || { echo "FAIL no shortCode; cannot continue" >&2; exit 1; }
echo "shortCode=$code"

step "redirect x3 (GET, not followed) and HEAD x2"
for i in 1 2 3; do
  check "GET $i" "$(curl -s -o /dev/null -w '%{http_code} %{redirect_url}' "$BASE/r/$code")" "302 $DEST"
done
for i in 1 2; do check "HEAD $i" "$(status -I "$BASE/r/$code")" 302; done

step "details and analytics (HEAD is not counted)"
check "totalRedirects" "$(total)" 3
check "analytics totalRedirects" "$(curl -s "$BASE/api/v1/urls/$code/analytics" | field totalRedirects)" 3

step "errors"
check "unknown code" "$(status "$BASE/r/Zz9Zz9Z")" 404
check "malformed code" "$(status "$BASE/r/bad")" 404
check "invalid URL" "$(status -H 'Content-Type: application/json' -d '{"originalUrl":"javascript:alert(1)"}' "$BASE/api/v1/urls")" 400

step "persistence 1: restart the app container"
docker compose restart app >/dev/null
wait_for "$BASE/actuator/health" 200 60
check "redirect after app restart" "$(status "$BASE/r/$code")" 302
check "totalRedirects after app restart" "$(total)" 4

step "persistence 2: recreate the database container (named volume kept)"
docker compose up -d --force-recreate --wait postgres >/dev/null
wait_for "$BASE/actuator/health" 200 60
check "totalRedirects after DB recreate" "$(total)" 4

step "outage: stop the database"
docker compose stop postgres >/dev/null
t0=$(ms); s=$(status "$BASE/r/$code"); echo "redirect during outage: $(( $(ms) - t0 )) ms"
check "redirect during outage" "$s" 503
t0=$(ms); s=$(status "$BASE/api/v1/urls/$code"); echo "details during outage: $(( $(ms) - t0 )) ms"
check "details during outage" "$s" 503
check "health during outage" "$(status "$BASE/actuator/health")" 503

step "recovery: start the database"
docker compose start postgres >/dev/null
t0=$(ms); wait_for "$BASE/r/$code" 302 60
echo "first 302 after start: $(( $(ms) - t0 )) ms"
check "health after recovery" "$(status "$BASE/actuator/health")" 200
check "final totalRedirects (the recovery 302 is counted)" "$(total)" 5

step "result"
if [ "$FAILURES" -ne 0 ]; then
  echo "SMOKE FAILED: $FAILURES check(s)" >&2
  exit 1
fi
echo "SMOKE PASSED"
