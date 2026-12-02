#!/usr/bin/env bash
# Изолиран build: не променя history, branches или node dependencies на Education.
set -euo pipefail
lab=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cp "$lab/package.json" "$lab/antora-playbook.yml" "$work/"
cp -R "$lab/ui" "$work/ui"
cp -R "$lab/content" "$work/content-repo"
git -C "$work/content-repo" init -q -b v1
git -C "$work/content-repo" add .
git -C "$work/content-repo" -c user.name=Education -c user.email=lab@example.invalid commit -qm 'Synthetic version 1'
git -C "$work/content-repo" switch -q -c v2
# Демонстрира version routing; договорът нарочно не се променя между версиите.
python3 - "$work/content-repo/antora.yml" <<'PY'
from pathlib import Path
import sys
path = Path(sys.argv[1])
source = path.read_text(encoding="utf-8")
assert source.count("version: '1.0'") == 1
path.write_text(source.replace("version: '1.0'", "version: '2.0'"), encoding="utf-8")
PY
git -C "$work/content-repo" add antora.yml
git -C "$work/content-repo" -c user.name=Education -c user.email=lab@example.invalid commit -qm 'Synthetic version 2'
cd "$work"
# Exact top-level version; no persistent lockfile, transitive versions can change.
npm install --ignore-scripts --no-audit --no-fund
./node_modules/.bin/antora antora-playbook.yml
python3 "$lab/verify-site.py" "$work/site" "$lab/content/modules/ROOT/examples/ExportPolicy.java"
# Optional: preserve generated HTML in a new directory chosen by the caller.
if [[ $# -eq 1 ]]; then
    if [[ -e "$1" ]]; then echo "Output path already exists: $1" >&2; exit 1; fi
    mkdir -p "$(dirname "$1")"
    cp -R "$work/site" "$1"
fi
