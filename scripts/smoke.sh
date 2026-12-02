#!/usr/bin/env sh
# Runtime smoke, persistence and outage check against the Compose stack (AC-04.1, AC-10.4, AC-11.2).
#
#   docker compose --profile app up -d --build --wait
#   scripts/smoke.sh
#
# Creates disposable links, so the counts are smoke data, not analytics history.
# NEVER removes the database volume: containers are restarted or recreated, not deleted with -v.
# Timings are measurements on this machine, not guaranteed deadlines.
set -eu

BASE="${BASE:-http://localhost:8080}"
DEST="https://example.com/smoke?run=$(date +%s)"

step() { printf '\n== %s\n' "$*"; }
ms() { date +%s%3N; }
status() { curl -s -o /dev/null -w '%{http_code}' --max-time 30 "$@"; }
field() { sed -n "s/.*\"$1\":\([^,}]*\).*/\1/p" | tr -d '"'; }
wait_for() { # wait_for <url> <expected-status> <seconds>
  i=0
  while [ "$(status "$1")" != "$2" ]; do
    i=$((i + 1)); [ "$i" -gt $(($3 * 2)) ] && { echo "timeout waiting for $1 -> $2" >&2; exit 1; }
    sleep 0.5
  done
}

step "health"
curl -s --max-time 10 -w ' HTTP %{http_code}\n' "$BASE/actuator/health"

step "create"
created=$(curl -s -H 'Content-Type: application/json' -d "{\"originalUrl\":\"$DEST\"}" "$BASE/api/v1/urls")
code=$(printf '%s' "$created" | field shortCode)
echo "shortCode=$code shortUrl=$(printf '%s' "$created" | field shortUrl)"

step "redirect x3 (GET, not followed) and HEAD x2"
for _ in 1 2 3; do curl -s -o /dev/null -w 'GET  %{http_code} -> %{redirect_url}\n' "$BASE/r/$code"; done
for _ in 1 2; do curl -s -I -o /dev/null -w 'HEAD %{http_code}\n' "$BASE/r/$code"; done

step "details and analytics (expect totalRedirects=3: HEAD is not counted)"
curl -s "$BASE/api/v1/urls/$code"; echo
curl -s "$BASE/api/v1/urls/$code/analytics"; echo

step "errors"
echo "unknown code: $(status "$BASE/r/Zz9Zz9Z")  malformed code: $(status "$BASE/r/bad")"
echo "invalid URL: $(status -H 'Content-Type: application/json' -d '{"originalUrl":"javascript:alert(1)"}' "$BASE/api/v1/urls")"

step "persistence 1: restart the app container"
docker compose restart app >/dev/null
wait_for "$BASE/actuator/health" 200 60
echo "after app restart: redirect $(status "$BASE/r/$code"); totalRedirects=$(curl -s "$BASE/api/v1/urls/$code" | field totalRedirects) (expect 4)"

step "persistence 2: recreate the database container (named volume kept)"
docker compose up -d --force-recreate --wait postgres >/dev/null
wait_for "$BASE/actuator/health" 200 60
echo "after DB recreate: totalRedirects=$(curl -s "$BASE/api/v1/urls/$code" | field totalRedirects) (expect 4); analytics: $(curl -s "$BASE/api/v1/urls/$code/analytics")"

step "outage: stop the database"
docker compose stop postgres >/dev/null
t0=$(ms); s=$(status "$BASE/r/$code"); echo "redirect during outage: HTTP $s in $(( $(ms) - t0 )) ms"
t0=$(ms); s=$(status "$BASE/api/v1/urls/$code"); echo "details during outage:  HTTP $s in $(( $(ms) - t0 )) ms"
t0=$(ms); s=$(status "$BASE/actuator/health"); echo "health during outage:   HTTP $s in $(( $(ms) - t0 )) ms"

step "recovery: start the database"
docker compose start postgres >/dev/null
t0=$(ms); wait_for "$BASE/r/$code" 302 60
echo "first 302 after start: $(( $(ms) - t0 )) ms; health HTTP $(status "$BASE/actuator/health")"
echo "final totalRedirects=$(curl -s "$BASE/api/v1/urls/$code" | field totalRedirects)"

step "done"
