"""Independent structural checks for synthetic exact-revision ownership evidence.

These verify local Git objects and receipts, not human understanding or the
semantic truth of narrative explanations. No external repository or service.
"""
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import subprocess


class InvalidEvidence(ValueError):
    pass


def require(condition, reason):
    if not condition:
        raise InvalidEvidence(reason)


def git(repo, *args):
    env = {k: v for k, v in os.environ.items() if not k.startswith("GIT_")}
    env.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
               GIT_TERMINAL_PROMPT="0")
    return subprocess.check_output(
        ["git", "-c", "core.hooksPath=" + os.devnull, "-C", str(repo), *args],
        env=env, stderr=subprocess.PIPE, timeout=20)


def sha(repo, ref="HEAD"):
    return git(repo, "rev-parse", "--verify", ref + "^{commit}").decode().strip()


def commit_sha(repo, value):
    require(isinstance(value, str) and re.fullmatch(r"[0-9a-f]{40,64}", value),
            "expected complete commit SHA")
    require(sha(repo, value) == value, "wrong commit identity")
    return value


def file_path(value):
    require(isinstance(value, str) and value and not value.startswith("-")
            and "\\" not in value and ":" not in value
            and all(part not in ("", ".", "..") for part in value.split("/"))
            and not PurePosixPath(value).is_absolute(), "invalid repository path")
    return value


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def changes(repo, base, head):
    commit_sha(repo, base)
    commit_sha(repo, head)
    data = git(repo, "diff", "--no-renames", "--name-only", "-z", base, head, "--")
    return {file_path(p.decode("utf-8")) for p in data.split(b"\0") if p}


def blob(repo, commit, path):
    commit_sha(repo, commit)
    file_path(path)
    # Restrict the fixture to normal tracked files, not submodules or symlinks.
    entry = git(repo, "ls-tree", "-z", commit, "--", path).decode("utf-8").rstrip("\0")
    require(entry, "missing tracked file")
    meta, name = entry.split("\t", 1)
    mode, kind, object_id = meta.split()
    require(name == path and kind == "blob" and mode in ("100644", "100755"),
            "not a regular tracked blob")
    return object_id, git(repo, "cat-file", "blob", object_id)


def anchor(repo, commit, path, first, last):
    object_id, content = blob(repo, commit, path)
    lines = content.decode("utf-8").splitlines()
    require(type(first) is int and type(last) is int and 1 <= first <= last <= len(lines),
            "invalid line interval")
    return {"head": commit, "path": path, "blob": object_id, "first": first,
            "last": last, "excerpt": "\n".join(lines[first - 1:last])}


def check_anchor(repo, item, head):
    require(item["head"] == head, "stale anchor")
    actual = anchor(repo, head, item["path"], item["first"], item["last"])
    require(item == actual, "anchor content or blob mismatch")


def parents(repo, commit):
    commit_sha(repo, commit)
    parts = git(repo, "rev-list", "--parents", "-n", "1", commit).decode().split()
    require(parts and parts[0] == commit, "wrong parent receipt")
    return parts[1:]


def validate_phases(repo, base, head, plan, receipts, reports, protected, oracle_digest):
    """Plan, protected digests and expected checks come from the trusted fixture."""
    commit_sha(repo, base)
    commit_sha(repo, head)
    require(plan and len(plan) == len(receipts), "phase roster mismatch")
    ids = [row["id"] for row in plan]
    require(len(ids) == len(set(ids)) and set(reports) == set(ids),
            "duplicate phase or wrong report roster")
    for path, digest in protected.items():
        require(sha256(blob(repo, base, path)[1]) == digest, "wrong protected baseline")
    previous = base
    for p, r in zip(plan, receipts):
        require(r["id"] == p["id"] and r["parent"] == previous, "phase order/parent mismatch")
        current = commit_sha(repo, r["commit"])
        require(parents(repo, current) == [previous], "not one direct phase commit")
        actual = changes(repo, previous, current)
        require(actual == set(p["paths"]) == set(r["paths"]), "scope mismatch")
        for path, digest in protected.items():
            require(sha256(blob(repo, current, path)[1]) == digest, "protected blob changed")
        report_bytes = reports[p["id"]]
        require(sha256(report_bytes) == r["report_sha256"], "report digest mismatch")
        report = json.loads(report_bytes)
        require(report["commit"] == current and report["phase"] == p["id"]
                and report["oracle_sha256"] == oracle_digest, "report not bound to phase")
        expected = set(p["checks"])
        rows = report["checks"]
        require(report["exit"] == 0 and report["status"] == "passed"
                and len(rows) == len(expected)
                and {x["name"] for x in rows} == expected
                and all(x["passed"] is True for x in rows), "missing or failing named evidence")
        require(r["review"] == "pending", "fixture cannot assert human review")
        previous = current
    require(previous == head, "receipt does not cover final head")
    return True


def validate_walk(repo, base, head, steps, dependencies):
    """Logical dependencies are independently supplied, not inferred from prose."""
    required = changes(repo, base, head)
    require(set(dependencies) == required, "dependency contract does not cover diff")
    visited_ids, visited_paths = set(), set()
    for step in steps:
        key, location = step["id"], step["anchor"]
        require(isinstance(key, str) and key and key not in visited_ids, "duplicate step")
        path = location["path"]
        require(path in required and path not in visited_paths, "unexpected or duplicate path")
        require(set(dependencies[path]) <= visited_paths, "wrong logical ordering")
        require(isinstance(step["why"], str) and step["why"].strip(), "missing rationale")
        check_anchor(repo, location, head)
        visited_ids.add(key)
        visited_paths.add(path)
    require(visited_paths == required, "missing changed-file coverage")
    return True


def validate_inbox(repo, head, required_ids, rows):
    """Resolution is a synthetic verified disposition, not a human signature."""
    commit_sha(repo, head)
    ids = [r["id"] for r in rows]
    require(len(ids) == len(set(ids)) and set(ids) == set(required_ids), "inbox roster mismatch")
    for row in rows:
        check_anchor(repo, row["anchor"], head)
        require(row["severity"] in ("blocker", "nonblocker"), "invalid severity")
        require(row["state"] in ("open", "answered", "resolved"), "invalid state")
        require(isinstance(row["question"], str) and row["question"].strip(), "missing question")
        if row["state"] == "resolved":
            require(row["evidence"] and row["verified"] is True, "unsupported resolution")
        if row["severity"] == "blocker":
            require(row["state"] == "resolved" and row["verified"] is True,
                    "unresolved blocker")
    return True
