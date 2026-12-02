#!/usr/bin/env sh
# k6 redirect workload against the running Compose stack (NFR-05). Needs only Docker.
#
#   docker compose --profile app up -d --build --wait
#   scripts/perf.sh
#
# Seeds 100 links (k600000..k600099) directly in PostgreSQL, idempotently, because the creation
# rate limit (10 per 60 s) blocks seeding 100 links through the API. Redirects are counted, so this
# adds smoke analytics to those links only. Never deletes data.
set -eu
K6_IMAGE="grafana/k6:1.4.2@sha256:3656673de3f30424e8ebcfa46acd9558d83b6a43612d0f668ffeac953950c6c7"

docker compose exec -T postgres sh -c 'psql -q -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' <<'SQL'
INSERT INTO short_link (short_code, original_url, created_at)
SELECT 'k60' || lpad(i::text, 4, '0'), 'https://example.com/perf/' || i, now()
FROM generate_series(0, 99) AS i
ON CONFLICT (short_code) DO NOTHING;
SQL

MSYS_NO_PATHCONV=1 docker run --rm -i -e BASE="${BASE:-http://host.docker.internal:8080}" \
  "$K6_IMAGE" run --quiet - < perf/redirect.js
