#!/usr/bin/env sh
# Pre-push secret scan (NFR-13, AGENTS.md "Quality gates").
# Scans (1) the staged index and (2) the full Git history with gitleaks, run through Docker.
# Findings are redacted. Exit code is non-zero if anything is found or the scan cannot run.
# Usage: scripts/secret-scan.sh
set -eu

GITLEAKS_IMAGE="zricethezav/gitleaks:v8.30.1@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f"

command -v docker >/dev/null 2>&1 || { echo "secret-scan: docker not found on PATH" >&2; exit 2; }

# Docker needs host paths. On Git Bash (Windows), /tmp is not a host path: convert it.
host_path() { if command -v cygpath >/dev/null 2>&1; then cygpath -m "$1"; else printf %s "$1"; fi; }

repo="$(git rev-parse --show-toplevel)"
# Use one host path everywhere: Docker needs it, and MSYS_NO_PATHCONV stops Git Bash translating /tmp.
staged="$(host_path "$(mktemp -d)")"
trap 'rm -rf "$staged"' EXIT INT TERM

export MSYS_NO_PATHCONV=1

# Export exactly what is staged (not the working tree) so the scan matches the next commit.
(cd "$repo" && git checkout-index -a --prefix="$staged/")
files="$(find "$staged" -type f | wc -l | tr -d ' ')"
bytes="$(find "$staged" -type f -exec cat {} + | wc -c | tr -d ' ')"
echo "== gitleaks: staged content ($files files, $bytes bytes exported)"
[ "$files" -gt 0 ] || { echo "secret-scan: nothing staged to scan" >&2; exit 2; }

out="$(docker run --rm -v "$(host_path "$staged"):/scan:ro" "$GITLEAKS_IMAGE" dir /scan --no-banner --redact 2>&1)" || { printf '%s\n' "$out"; exit 1; }
printf '%s\n' "$out"
# Guard against a silently empty mount (the scan would report success over nothing).
if printf '%s' "$out" | grep -q 'scanned ~0 bytes'; then
  echo "secret-scan: scanner saw 0 bytes; the staged export was not mounted" >&2; exit 2
fi

if git -C "$repo" rev-parse --verify -q HEAD >/dev/null; then
  echo "== gitleaks: full Git history (all refs)"
  docker run --rm -v "$(host_path "$repo"):/repo:ro" "$GITLEAKS_IMAGE" git /repo --no-banner --redact --log-opts="--all --full-history"
else
  echo "== gitleaks: no commits yet, history scan skipped"
fi

echo "secret-scan: no leaks found"
