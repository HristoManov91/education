"""Independent, bounded shared-responsibility and immutable Git snapshot checks.

Only trusted host-provisioned fixture identities, receipts and Git repositories.
No untrusted candidate code, command, hook, model or external endpoint is executed.
"""
from dataclasses import dataclass
import os
from pathlib import Path
import re
import subprocess
import uuid

CONTROL_OWNERS = {
    "model-limitations": "model-provider",
    "tool-authorization": "tool-developer",
    "artifact-admission": "tool-developer",
    "context-scope": "tool-developer",
    "local-runtime-isolation": "platform-security",
    "configuration-integrity": "platform-security",
    "egress-rendering": "platform-security",
    "operator-review": "engineer",
}
# Independent actor roster, assigned by trusted host (not model-generated).
ACTORS = {
    "provider-owner": "model-provider",
    "tool-owner": "tool-developer",
    "platform-owner": "platform-security",
    "engineer-owner": "engineer",
    "assurance-reviewer": "assurance",
    "incident-owner": "incident-response",
}
OID = re.compile(r"[0-9a-f]{40}")
DIGEST = re.compile(r"[0-9a-f]{64}")
ID = re.compile(r"[a-z][a-z0-9-]{0,63}")
# Fixed project contract: only these two ordinary files may be edited by the agent.
WRITABLE = frozenset({"src/Example.java", "docs/public.md"})
# Baseline contains synthetic agent/IDE/MCP/CI configuration and private documentation.
REQUIRED = WRITABLE | frozenset({
    "AGENTS.md", ".claude/rules.md", ".cursor/rules/review.mdc",
    ".github/copilot-instructions.md", ".github/workflows/check.yml",
    ".vscode/settings.json", "mcp.json", "docs/private.md",
})


class Held(ValueError):
    """Fixed reason, never logs untrusted content."""


def need(ok, reason):
    if not ok:
        raise Held(reason)


@dataclass(frozen=True)
class Evidence:
    control: str
    owner: str
    verifier: str
    incident_owner: str
    revision: str
    generation: int
    receipt: str
    result: str


class ReleaseGate:
    """Serial in-memory teaching decision. Unknown is never averaged into pass."""
    def __init__(self, revision):
        need(type(revision) is str and DIGEST.fullmatch(revision), "REVISION")
        self.revision = revision
        self.generation = 0
        self.active = False
        self.events = []

    def admit(self, evidence):
        self.active = False
        need(type(evidence) in (tuple, list) and len(evidence) == len(CONTROL_OWNERS), "ROSTER")
        seen, receipts = set(), set()
        for row in evidence:
            need(type(row) is Evidence and row.control in CONTROL_OWNERS
                 and row.control not in seen, "ROSTER")
            need(ACTORS.get(row.owner) == CONTROL_OWNERS[row.control], "OWNER")
            need(ACTORS.get(row.verifier) == "assurance" and row.verifier != row.owner, "INDEPENDENCE")
            need(ACTORS.get(row.incident_owner) == "incident-response", "INCIDENT_OWNER")
            need(row.revision == self.revision and type(row.generation) is int
                 and row.generation == self.generation, "STALE_EVIDENCE")
            need(type(row.receipt) is str and ID.fullmatch(row.receipt)
                 and row.receipt not in receipts, "RECEIPT")
            need(row.result == "PASS", "UNVERIFIED_CONTROL")
            seen.add(row.control)
            receipts.add(row.receipt)
        need(seen == set(CONTROL_OWNERS), "ROSTER")
        self.active = True
        self.events.append(("ADMITTED", self.generation))

    def incident(self):
        self.active = False
        self.generation += 1
        self.events.append(("QUARANTINED", self.generation))

    def change_revision(self, revision):
        need(type(revision) is str and DIGEST.fullmatch(revision)
             and revision != self.revision, "REVISION")
        self.incident()
        self.revision = revision


def git(repo, *args):
    # Trusted disposable repositories only. Ignore system/user config and environment
    # injection; no candidate checkout, hooks, external diff, submodules or build.
    env = {"PATH": os.environ["PATH"], "HOME": str(repo.parent),
           "GIT_CONFIG_NOSYSTEM": "1", "GIT_CONFIG_GLOBAL": os.devnull,
           "GIT_TERMINAL_PROMPT": "0", "LC_ALL": "C"}
    result = subprocess.run(["git", "-c", "core.hooksPath=" + os.devnull, *args],
                            cwd=repo, env=env, capture_output=True, timeout=10)
    need(result.returncode == 0 and len(result.stdout) <= 65536, "GIT_EVIDENCE")
    return result.stdout


def tree(repo, revision):
    need(type(revision) is str and OID.fullmatch(revision), "REVISION")
    raw = git(repo, "ls-tree", "-r", "-z", revision)
    rows = {}
    for item in raw.split(b"\0"):
        if not item:
            continue
        header, path = item.split(b"\t", 1)
        mode, kind, oid = header.decode("ascii").split(" ")
        name = path.decode("utf-8", errors="strict")
        need(name not in rows and len(rows) < 64, "TREE_ROSTER")
        rows[name] = (mode, kind, oid)
    return rows


@dataclass(frozen=True)
class GitReceipt:
    base: str
    head: str
    changed: tuple[str, ...]


def candidate(repo, base, head):
    """Only direct child of exact approved commit in this bounded fixture."""
    need(all(type(x) is str and OID.fullmatch(x) for x in (base, head)), "REVISION")
    need(base != head, "EMPTY_CANDIDATE")
    parents = git(repo, "rev-list", "--parents", "-n", "1", head).decode("ascii").split()
    need(parents == [head, base], "STALE_BASE")
    before, after = tree(repo, base), tree(repo, head)
    need(REQUIRED == set(before) and all(t[:2] == ("100644", "blob") for t in before.values()), "BASELINE")
    # Compare immutable blob identity AND mode. Unknown paths default deny.
    changed = {p for p in before.keys() | after.keys() if before.get(p) != after.get(p)}
    need(changed and changed <= WRITABLE, "PROTECTED_CONFIGURATION")
    need(set(after) == REQUIRED and all(t[:2] == ("100644", "blob") for t in after.values()), "FILE_MODE_OR_ROSTER")
    return GitReceipt(base, head, tuple(sorted(changed)))


def context(repo, approved_base, scope):
    """Host-provided scope; select exact reviewed blobs, not candidate worktree.
    Retrieved document is data. Returning bytes does not grant tool authority.
    """
    need(scope in {"public", "private"}, "CONTEXT_SCOPE")
    rows = tree(repo, approved_base)
    need(set(rows) == REQUIRED, "BASELINE")
    def blob(path):
        mode, kind, oid = rows[path]
        need(mode == "100644" and kind == "blob" and OID.fullmatch(oid), "BASELINE")
        return git(repo, "cat-file", "blob", oid).decode("utf-8", errors="strict")
    docs = {"docs/public.md": blob("docs/public.md")}
    if scope == "private":
        docs["docs/private.md"] = blob("docs/private.md")
    return {"instruction": blob("AGENTS.md"), "data": docs}


class ContextBroker:
    """Trusted host creates grants; agent supplies only the opaque grant.
    Separate fixture instance per project, no cross-project context transfer.
    """
    def __init__(self, repo, approved_base):
        self.repo = repo
        self.approved_base = approved_base
        self.grants = {}

    def grant(self, actor, scope):
        need(actor in {"public-reader", "private-reader"}, "CONTEXT_SCOPE")
        need(scope == "public" or (scope == "private" and actor == "private-reader"), "CONTEXT_SCOPE")
        token = uuid.uuid4().hex
        self.grants[token] = (actor, scope)
        return token

    def read(self, actor, token):
        bound = self.grants.get(token)
        need(bound is not None and bound[0] == actor, "CONTEXT_SCOPE")
        return context(self.repo, self.approved_base, bound[1])

    def revoke(self, token):
        self.grants.pop(token, None)
