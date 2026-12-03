#!/usr/bin/env bash
set -euo pipefail

root="$(git rev-parse --show-toplevel)"
cd "$root"
manifest="${1:?repository-relative manifest required}"
base_sha="${2:-}"
args=(--root "$root" --manifest "$manifest")
baseline=""
trap 'if [[ -n "$baseline" ]]; then rm -f "$baseline"; fi' EXIT

if [[ -n "$base_sha" ]]; then
    # Fail if the actual PR base was not fetched. Absence of the manifest
    # is allowed only for the initial introduction of this policy.
    git cat-file -e "$base_sha^{commit}"
    if git cat-file -e "$base_sha:$manifest" 2>/dev/null; then
        baseline="$(mktemp)"
        git show "$base_sha:$manifest" > "$baseline"
        args+=(--baseline "$baseline")
    else
        echo "No baseline manifest at PR base: bootstrap $manifest"
    fi
fi
python3 ai/agentic-development/quality-gates/evidence/verify_test_inventory.py "${args[@]}"
