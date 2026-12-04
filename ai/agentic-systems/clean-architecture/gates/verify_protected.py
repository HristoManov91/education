#!/usr/bin/env python3
"""Compare protected Git objects against an already reviewed base commit.

This small, scoped teaching policy is not GitHub branch protection. The runner must
obtain this verifier and the base SHA from a trusted source, and require its check.
"""
import argparse
from pathlib import Path
import re
import subprocess
import sys

ROOT = "ai/agentic-systems/clean-architecture/"
WORKFLOW = ".github/workflows/clean-ai-architecture.yml"
VM25 = "database/sql-labs/src/test/resources/vm25/sql/"
VERSIONED = re.compile(r"V[0-9][0-9._]*__[^/]+\.sql\Z")


def git(repo, *args):
    return subprocess.run(["git", "-C", str(repo), *args], check=True,
                          stdout=subprocess.PIPE, stderr=subprocess.PIPE).stdout


def commit(repo, sha):
    if not re.fullmatch(r"[a-f0-9]{40}|[a-f0-9]{64}", sha):
        raise ValueError("Expected a complete commit SHA")
    return git(repo, "rev-parse", "--verify", sha + "^{commit}").decode().strip()


def protected(path):
    if path == WORKFLOW or path.startswith(ROOT + "gates/"):
        return True
    if path.startswith(VM25):
        return bool(VERSIONED.fullmatch(path.rsplit("/", 1)[-1]))
    if not path.startswith(ROOT + "lab/"):
        return False
    return ("/src/test/" in path or path.endswith("/pom.xml")
            or path.rsplit("/", 1)[-1] in {"inventory-unit.json", "inventory-postgres.json"}
            or bool(VERSIONED.fullmatch(path.rsplit("/", 1)[-1])))


def tree(repo, sha):
    entries = {}
    for entry in git(repo, "ls-tree", "-r", "-z", "--full-tree", sha).split(b"\0"):
        if not entry:
            continue
        metadata, raw_path = entry.split(b"\t", 1)
        path = raw_path.decode("utf-8", errors="surrogateescape")
        if protected(path):
            entries[path] = metadata
    return entries


def violations(repo, base, head):
    base, head = commit(repo, base), commit(repo, head)
    # The candidate is the actual merge result, not a stale branch snapshot.
    git(repo, "merge-base", "--is-ancestor", base, head)
    baseline, candidate = tree(repo, base), tree(repo, head)
    return [path for path, metadata in sorted(baseline.items())
            if candidate.get(path) != metadata]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", type=Path, default=Path("."))
    parser.add_argument("--base", required=True)
    parser.add_argument("--head", required=True)
    args = parser.parse_args()
    try:
        changed = violations(args.repo, args.base, args.head)
    except (ValueError, subprocess.CalledProcessError) as error:
        print(f"Protected baseline unavailable: {error}", file=sys.stderr)
        return 2
    if changed:
        for path in changed:
            print(f"Protected base object changed or removed: {path}", file=sys.stderr)
        return 1
    print("Protected base objects unchanged (existing tests, migrations, build and gate policy).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
