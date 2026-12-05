"""Read-only, exact Git objects, not a GitHub approval service."""
import json
import subprocess
import sys

def git(repo, *args):
    return subprocess.check_output(["git", "-C", str(repo), *args])

def commit(repo, ref):
    return git(repo, "rev-parse", "--verify", "--end-of-options", ref + "^{commit}").decode().strip()

def matches(path, patterns):
    return any(path.startswith(p) if p.endswith("/") else path == p for p in patterns)

def report(repo, base, head, declared_head, policy_path):
    base, head = commit(repo, base), commit(repo, head)
    if head != declared_head:
        raise ValueError("stale head")
    if subprocess.run(["git", "-C", str(repo), "merge-base", "--is-ancestor", base, head]).returncode != 0:
        raise ValueError("base is not an ancestor; refresh reviewed baseline")
    # Policy from trusted base object, never from candidate worktree.
    policy = json.loads(git(repo, "show", base + ":" + policy_path))
    raw = git(repo, "diff", "--name-status", "-z", "--no-renames", base, head, "--").decode()
    parts = raw.split("\0")[:-1]
    if len(parts) % 2:
        raise ValueError("unexpected diff format")
    changes, blockers = [], []
    for status, path in zip(parts[::2], parts[1::2]):
        if status not in {"A", "D", "M", "T"}:
            raise ValueError("unexpected diff status")
        changes.append({"status": status, "path": path})
        if path == policy_path or matches(path, policy["protected_paths"]):
            blockers.append("protected-change:" + path)
        if status == "D" and matches(path, policy["test_paths"]):
            blockers.append("deleted-test-file:" + path)
    return {"base": base, "head": head, "changes": changes, "blockers": sorted(blockers),
            "semantic_assessment": "human-review-required"}

def main():
    if len(sys.argv) != 6:
        raise SystemExit("usage: git_report.py repo base head declared-head base-policy-path")
    try:
        result = report(*sys.argv[1:])
    except (ValueError, KeyError, subprocess.CalledProcessError) as e:
        print(json.dumps({"blockers": ["invalid-git-evidence"], "detail": str(e)}))
        return 2
    print(json.dumps(result, indent=2, sort_keys=True))
    return int(bool(result["blockers"]))

if __name__ == "__main__":
    sys.exit(main())
