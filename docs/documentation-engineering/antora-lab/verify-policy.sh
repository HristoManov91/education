#!/usr/bin/env bash
# Компилира добрия пример и контролирана мутация в отделна temp директория.
set -euo pipefail
lab=$(cd "$(dirname "$0")" && pwd)
source_file="$lab/content/modules/ROOT/examples/ExportPolicy.java"
test_file="$lab/src/test/java/ExportPolicyProof.java"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/good" "$work/bad"
javac --release 25 -d "$work/good" "$source_file" "$test_file"
java -cp "$work/good" bg.hristomanov.education.documentation.ExportPolicyProof
# Реалистична off-by-one грешка, без промяна на спецификацията или тестовия oracle.
python3 - "$source_file" "$work/ExportPolicy.java" <<'PY'
from pathlib import Path
import sys
source = Path(sys.argv[1]).read_text(encoding="utf-8")
assert source.count("rows <= SYNC_LIMIT") == 1
Path(sys.argv[2]).write_text(source.replace("rows <= SYNC_LIMIT", "rows < SYNC_LIMIT"), encoding="utf-8")
PY
javac --release 25 -d "$work/bad" "$work/ExportPolicy.java" "$test_file"
if java -cp "$work/bad" bg.hristomanov.education.documentation.ExportPolicyProof > "$work/negative.log" 2>&1; then
    echo "Expected the boundary mutation to fail" >&2
    exit 1
fi
cat "$work/negative.log"
grep -Fq 'EXP-01 rows=1000 expected=SYNCHRONOUS actual=ASYNCHRONOUS' "$work/negative.log"
echo "PASS: independent oracle rejected the boundary mutation"
