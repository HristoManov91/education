#!/usr/bin/env bash
set -euo pipefail
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
psql -X -v ON_ERROR_STOP=1 -f V1__initial.sql
psql -X -v ON_ERROR_STOP=1 -At -F $'\t' -f snapshot.sql > "$tmp/before"
psql -X -v ON_ERROR_STOP=1 -f V2__order_note.sql
psql -X -v ON_ERROR_STOP=1 -At -F $'\t' -f snapshot.sql > "$tmp/after"
psql -X -v ON_ERROR_STOP=1 -At -F $'\t' -f fks.sql > "$tmp/fks"
python3 schema_check.py "$tmp/before" "$tmp/after" "$tmp/fks"
