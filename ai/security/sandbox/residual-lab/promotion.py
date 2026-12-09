"""Exact immutable blob handoff for a deliberately narrow disposable fixture.

Both repositories are initialized by our test harness, with trusted local Git
configuration. Never ingest an arbitrary repository, archive, hook or generated
executable with this script. No files outside the fixture are read or written.
"""
from dataclasses import dataclass
import hashlib
import os
from pathlib import Path
import re
import stat
import subprocess

APPROVED_PATHS = frozenset({"lesson.txt", "notes.txt"})
MAX_BYTES = 16384


class Rejected(ValueError):
    pass


def require(ok, message):
    if not ok:
        raise Rejected(message)


def git(repo, *args):
    env = {k: v for k, v in os.environ.items() if not k.startswith("GIT_")}
    env.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
               GIT_TERMINAL_PROMPT="0")
    result = subprocess.run(
        ["git", "-c", "core.hooksPath=" + os.devnull, "-c", "core.fsmonitor=false",
         "-C", str(repo), "--literal-pathspecs", *args],
        env=env, capture_output=True, timeout=15)
    require(result.returncode == 0, "fixture Git operation failed")
    return result.stdout


def revision(repo, ref="HEAD"):
    return git(repo, "rev-parse", "--verify", ref + "^{commit}").decode().strip()


def exact_commit(repo, expected):
    require(isinstance(expected, str) and re.fullmatch(r"[a-f0-9]{40}|[a-f0-9]{64}", expected),
            "complete approved commit required")
    require(revision(repo, expected) == expected, "commit mismatch")
    return expected


def tree(repo, ref):
    return git(repo, "rev-parse", "--verify", ref + "^{tree}").decode().strip()


def digest(data):
    return hashlib.sha256(data).hexdigest()


def diff_paths(repo, base, head):
    return {p.decode("utf-8") for p in git(repo, "diff", "--no-renames", "--name-only",
                                           "-z", base, head, "--").split(b"\0") if p}


@dataclass(frozen=True)
class Approval:
    base: str
    head: str
    receiver_head: str
    # Fixed immutable roster of (approved path, expected SHA256 of content).
    files: tuple[tuple[str, str], ...]


def blob(repo, commit, path):
    require(path in APPROVED_PATHS, "unapproved fixture path")
    data = git(repo, "ls-tree", "-z", commit, "--", path)
    entries = [e for e in data.split(b"\0") if e]
    require(len(entries) == 1, "missing or deleted approved file")
    meta, actual_path = entries[0].split(b"\t", 1)
    mode, kind, oid = meta.decode().split()
    require(actual_path.decode() == path and mode == "100644" and kind == "blob",
            "only ordinary nonexecutable blobs")
    require(int(git(repo, "cat-file", "-s", oid)) <= MAX_BYTES, "blob size exceeds fixture limit")
    content = git(repo, "cat-file", "blob", oid)
    require(len(content) <= MAX_BYTES, "blob size exceeds fixture limit")
    return content


def promote(source, receiver, approval):
    """Validate all evidence before copying. Receiver is disposable, not published."""
    require(source.resolve() != receiver.resolve(), "separate receiver required")
    base = exact_commit(source, approval.base)
    head = exact_commit(source, approval.head)
    expected_receiver = exact_commit(receiver, approval.receiver_head)
    require(revision(source) == head, "stale source approval")
    require(revision(receiver) == expected_receiver, "stale receiver approval")
    require(git(receiver, "status", "--porcelain", "--untracked-files=all") == b"",
            "receiver not clean")
    require(tree(source, base) == tree(receiver, expected_receiver), "receiver baseline differs")
    parents = git(source, "rev-list", "--parents", "-n", "1", head).decode().split()
    require(parents == [head, base], "expected one direct candidate commit")
    approved = dict(approval.files)
    require(approved and len(approved) == len(approval.files)
            and set(approved) <= APPROVED_PATHS, "invalid approval roster")
    require(diff_paths(source, base, head) == set(approved), "changed-path scope mismatch")
    verified = {}
    for path, sha in approved.items():
        data = blob(source, head, path)
        require(digest(data) == sha, "approved blob digest mismatch")
        destination = receiver / path
        require(not destination.is_symlink() and (not destination.exists()
                or stat.S_ISREG(destination.stat().st_mode)), "invalid receiver target")
        verified[path] = data
    # No metadata, executable bits, worktree files, configs, scripts or archives copied.
    # In a production importer use a transactional staging area and race-safe filesystem.
    for path, content in verified.items():
        (receiver / path).write_bytes(content)
        os.chmod(receiver / path, 0o644)
    git(receiver, "add", "--", *sorted(verified))
    require(git(receiver, "write-tree").decode().strip() == tree(source, head),
            "imported tree differs from approved candidate")
    git(receiver, "commit", "-qm", "promote reviewed fixture blobs")
    promoted = revision(receiver)
    require(tree(receiver, promoted) == tree(source, head), "promoted tree mismatch")
    return promoted
