#!/usr/bin/env sh
# Scenario B runtime check (BR-02): the V2 migration on the real Compose volume, plus expiry
# behaviour at runtime. Exits non-zero on any unexpected status, count or data change.
#
#   scripts/smoke-expiry.sh        # builds the app image and starts the Compose "app" profile
#
# NEVER deletes data: no "down -v", no DELETE/UPDATE. It reads the database through psql inside
# the postgres container (credentials stay in the container environment) and creates disposable
# links through the API. One runtime sleep (about 6 s) waits for a real expiry; the automated suite
# uses a controlled clock instead.
set -eu

BASE="${BASE:-http://localhost:8080}"

fail() { echo "FAIL: $*" >&2; exit 1; }
check() { [ "$2" = "$3" ] || fail "$1: expected '$3', got '$2'"; echo "ok   $1 = $2"; }
status() { curl -s -o /dev/null -w '%{http_code}' --max-time 30 "$@"; }
field() { sed -n "s/.*\"$1\":\([^,}]*\).*/\1/p" | tr -d '"'; }
sql() { docker compose exec -T postgres sh -c 'psql -qtAX -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "$0"' "$1"; }
snapshot() {
  sql "SELECT count(*) || ':' || coalesce(md5(string_agg(concat_ws('|', id, short_code, original_url,
         created_at, last_accessed_at, total_redirects), ';' ORDER BY id)), '-') FROM short_link"
}
stats() {
  sql "SELECT count(*) || ':' || coalesce(md5(string_agg(concat_ws('|', link_id, stat_date,
         redirect_count), ';' ORDER BY link_id, stat_date)), '-') FROM link_daily_stat"
}

echo "== 1. Database only: state before the application starts"
docker compose up -d --wait postgres >/dev/null
versions_before=$(sql "SELECT string_agg(version, ',' ORDER BY installed_rank) FROM flyway_schema_history WHERE success")
links_before=$(snapshot)
stats_before=$(stats)
old_code=$(sql "SELECT short_code FROM short_link ORDER BY id LIMIT 1")
[ -n "$old_code" ] || fail "no pre-existing link in the volume to check"
old_total=$(sql "SELECT total_redirects FROM short_link WHERE short_code = '$old_code'")
echo "flyway=$versions_before links=$links_before stats=$stats_before oldest=$old_code total=$old_total"

echo "== 2. Start the application (Flyway migrates on startup)"
docker compose --profile app up -d --build --wait >/dev/null
check "flyway versions" "$(sql "SELECT string_agg(version, ',' ORDER BY installed_rank) FROM flyway_schema_history WHERE success")" "1,2"
check "existing links unchanged" "$(snapshot)" "$links_before"
check "existing daily stats unchanged" "$(stats)" "$stats_before"
check "pre-existing links without expiry" \
  "$(sql "SELECT count(*) FILTER (WHERE expires_at IS NULL) = count(*) FROM short_link")" "t"

echo "== 3. A pre-existing link is still accessible and counted"
details=$(curl -s "$BASE/api/v1/urls/$old_code")
check "old link status" "$(printf '%s' "$details" | field status)" "ACTIVE"
check "old link expiresAt" "$(printf '%s' "$details" | field expiresAt)" "null"
check "old link total before" "$(printf '%s' "$details" | field totalRedirects)" "$old_total"
check "old link GET" "$(status "$BASE/r/$old_code")" "302"
check "old link HEAD" "$(status -I "$BASE/r/$old_code")" "302"
check "old link total after GET+HEAD" "$(curl -s "$BASE/api/v1/urls/$old_code" | field totalRedirects)" "$((old_total + 1))"

echo "== 4. Create without expiry"
created=$(curl -s -H 'Content-Type: application/json' -d '{"originalUrl":"https://example.com/no-expiry"}' "$BASE/api/v1/urls")
plain=$(printf '%s' "$created" | field shortCode)
check "no-expiry expiresAt" "$(printf '%s' "$created" | field expiresAt)" "null"
check "no-expiry GET" "$(status "$BASE/r/$plain")" "302"

echo "== 5. Create with an expiry 5 s ahead, in the local (non-UTC) offset"
expires=$(date -d '+5 seconds' '+%Y-%m-%dT%H:%M:%S%:z')
created=$(curl -s -H 'Content-Type: application/json' \
  -d "{\"originalUrl\":\"https://example.com/expiring\",\"expiresAt\":\"$expires\"}" "$BASE/api/v1/urls")
code=$(printf '%s' "$created" | field shortCode)
[ -n "$code" ] || fail "create with expiry failed: $created"
echo "submitted expiresAt=$expires returned expiresAt=$(printf '%s' "$created" | field expiresAt)"
check "active GET" "$(status "$BASE/r/$code")" "302"
check "active HEAD" "$(status -I "$BASE/r/$code")" "302"
check "status before expiry" "$(curl -s "$BASE/api/v1/urls/$code" | field status)" "ACTIVE"

echo "== 6. After expiry"
sleep 6
check "expired GET" "$(status "$BASE/r/$code")" "410"
check "expired HEAD" "$(status -I "$BASE/r/$code")" "410"
check "expired GET content type" "$(curl -s -o /dev/null -w '%{content_type}' "$BASE/r/$code")" "application/problem+json"
details=$(curl -s "$BASE/api/v1/urls/$code")
check "expired details status" "$(printf '%s' "$details" | field status)" "EXPIRED"
check "expired total (only the active GET)" "$(printf '%s' "$details" | field totalRedirects)" "1"
analytics=$(curl -s "$BASE/api/v1/urls/$code/analytics")
check "expired analytics status" "$(printf '%s' "$analytics" | field status)" "EXPIRED"
check "expired analytics daily count" "$(printf '%s' "$analytics" | field count)" "1"
echo "analytics: $analytics"

echo "== 7. Invalid expiry"
check "no offset -> 400" "$(status -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/x","expiresAt":"2030-01-01T00:00:00"}' "$BASE/api/v1/urls")" "400"
check "past -> 400" "$(status -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/x","expiresAt":"2020-01-01T00:00:00Z"}' "$BASE/api/v1/urls")" "400"

echo "== 8. Volume kept"
docker volume ls --format '{{.Name}}' | grep -q '_pgdata$' || fail "pgdata volume missing"
echo "ok   pgdata volume present"
echo "== PASS"
