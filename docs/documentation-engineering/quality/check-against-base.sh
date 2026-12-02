#!/usr/bin/env bash
# Сравнява целия tracked Markdown в current checkout и отделен baseline worktree.
set -euo pipefail
if [[ $# != 1 ]]; then echo "Usage: $0 <base git ref>" >&2; exit 2; fi
root=$(git rev-parse --show-toplevel)
base=$(git -C "$root" rev-parse --verify "$1^{commit}")
work=$(mktemp -d)
cleanup() {
  git -C "$root" worktree remove --force "$work/baseline" 2>/dev/null || true
  rm -rf "$work"
}
trap cleanup EXIT
git -C "$root" worktree add --quiet --detach "$work/baseline" "$base"
python3 "$root/docs/documentation-engineering/quality/doc_gate.py" --root "$root" --baseline "$work/baseline" --require-snippet
