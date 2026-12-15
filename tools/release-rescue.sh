#!/usr/bin/env bash
# Ends a stuck phone's lock: the code from its "Lost my tag" email.
# Usage: MONOLITH_ADMIN_SECRET=... tools/release-rescue.sh K7QX-29MD
set -euo pipefail
code="${1:?usage: release-rescue.sh CODE}"
secret="${MONOLITH_ADMIN_SECRET:?set MONOLITH_ADMIN_SECRET to the ADMIN_SECRET of the server}"
server="${MONOLITH_SERVER:-https://monolith-leaderboard.arthgirard.workers.dev}"
response=$(curl -sS -w '\n%{http_code}' -X POST -H "Authorization: Bearer $secret" "$server/admin/rescues/$code/release")
newline=$'\n'
status="${response##*"$newline"}"
body="${response%"$newline"*}"
if [ "$status" = 204 ]; then
  echo "released"
else
  echo "failed ($status): $body" >&2
  exit 1
fi
