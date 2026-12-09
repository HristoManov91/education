"""Independent policy model and actual Git evidence for disposable teaching repos.

Task facts, identity directory, approvals, and CI receipts must originate in a
trusted control plane. This module does not authenticate people, verify signed
attestations, sandbox a process, execute arbitrary candidates, or merge code.
"""
from dataclasses import dataclass, fields
from enum import Enum
from pathlib import Path
import hashlib
import json
import os
import re
import subprocess


class Denied(ValueError):
    pass


def require(condition, reason):
    if not condition:
        raise Denied(reason)


class Risk(str, Enum):
    GREEN = "GREEN"
    YELLOW = "YELLOW"
    RED = "RED"
    UNKNOWN = "UNKNOWN"


class Actor(str, Enum):
    HUMAN = "HUMAN"
    AGENT = "AGENT"


class Action(str, Enum):
    PLAN = "PLAN"
    EDIT = "EDIT"
    VERIFY = "VERIFY"
    INTEGRATE = "INTEGRATE"


@dataclass(frozen=True)
class Facts:
    assessed: bool
    business_logic: bool = False
    public_contract: bool = False
    dependency: bool = False
    persistence: bool = False
    sensitive_data: bool = False
    security: bool = False
    money: bool = False
    production_write: bool = False
    irreversible: bool = False

    def __post_init__(self):
        require(all(type(getattr(self, f.name)) is bool for f in fields(self)),
                "explicit boolean impact facts required")


def classify(facts):
    if not facts.assessed:
        return Risk.UNKNOWN
    if any((facts.sensitive_data, facts.security, facts.money,
            facts.production_write, facts.irreversible)):
        return Risk.RED
    if any((facts.business_logic, facts.public_contract, facts.dependency, facts.persistence)):
        return Risk.YELLOW
    return Risk.GREEN


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def is_sha(value):
    return isinstance(value, str) and re.fullmatch(r"[a-f0-9]{40}|[a-f0-9]{64}", value) is not None


def is_digest(value):
    return isinstance(value, str) and re.fullmatch(r"[a-f0-9]{64}", value) is not None


# Teaching fixtures only; real repository policy needs a separately reviewed path policy.
PATHS = frozenset({"lesson.txt", "behavior.txt"})


@dataclass(frozen=True)
class Task:
    id: str
    spec_digest: str
    policy_revision: str
    facts: Facts
    base: str
    paths: frozenset
    checks: frozenset
    engineer: str
    reviewer: str
    owner: str
    specialist: str
    budget_cents: int

    def __post_init__(self):
        require(all(isinstance(x, str) and x.strip() for x in
                    (self.id, self.policy_revision, self.engineer, self.reviewer,
                     self.owner, self.specialist)), "missing trusted task identity")
        require(len({self.engineer, self.reviewer, self.owner, self.specialist}) == 4,
                "distinct assigned human roles required")
        require(is_digest(self.spec_digest) and is_sha(self.base), "exact spec and base required")
        require(isinstance(self.facts, Facts), "trusted facts required")
        object.__setattr__(self, "paths", frozenset(self.paths))
        object.__setattr__(self, "checks", frozenset(self.checks))
        require(bool(self.paths) and self.paths <= PATHS, "unapproved fixture paths")
        require(bool(self.checks) and all(isinstance(x, str) and x for x in self.checks),
                "exact nonempty check roster required")
        require(type(self.budget_cents) is int and self.budget_cents >= 0, "invalid budget")

    @property
    def risk(self):
        return classify(self.facts)

    @property
    def fingerprint(self):
        # A digest binds the complete current contract, not its authenticity.
        data = {
            "id": self.id, "spec": self.spec_digest, "policy": self.policy_revision,
            "facts": {f.name: getattr(self.facts, f.name) for f in fields(self.facts)},
            "base": self.base, "paths": sorted(self.paths), "checks": sorted(self.checks),
            "roles": [self.engineer, self.reviewer, self.owner, self.specialist],
            "budget": self.budget_cents,
        }
        return sha256(json.dumps(data, sort_keys=True, separators=(",", ":")).encode())


@dataclass(frozen=True)
class Authorization:
    fingerprint: str
    risk: Risk
    # In production the decision would be authenticated and checked against a live policy.
    owner: str


def authorize(task, owner):
    require(owner == task.owner, "owner authorization required")
    require(task.risk != Risk.UNKNOWN, "unclassified task")
    return Authorization(task.fingerprint, task.risk, owner)


def check_authorization(task, authorization):
    require(task.risk != Risk.UNKNOWN, "unclassified task")
    require(authorization == Authorization(task.fingerprint, task.risk, task.owner),
            "stale or invalid authorization")


def admit(task, authorization, actor, action, *, quoted_cents=0):
    """Pure decision; integration is never granted by an execution authorization."""
    check_authorization(task, authorization)
    require(isinstance(actor, Actor) and isinstance(action, Action), "unknown actor/action")
    require(type(quoted_cents) is int and 0 <= quoted_cents <= task.budget_cents,
            "quoted cost outside approved cap")
    require(action != Action.INTEGRATE, "separate integration gate")
    if task.risk == Risk.RED and actor == Actor.AGENT:
        require(action == Action.PLAN, "red task permits agent planning only")
    return True


def git(repo, *args):
    env = {k: v for k, v in os.environ.items() if not k.startswith("GIT_")}
    env.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull, GIT_TERMINAL_PROMPT="0")
    result = subprocess.run(
        ["git", "-c", "core.hooksPath=" + os.devnull, "-c", "core.fsmonitor=false",
         "-C", str(repo), "--literal-pathspecs", *args],
        env=env, capture_output=True, timeout=15)
    require(result.returncode == 0, "fixture Git operation failed")
    return result.stdout


def revision(repo, ref="HEAD"):
    return git(repo, "rev-parse", "--verify", ref + "^{commit}").decode().strip()


def inspect_candidate(repo, task, head):
    require(is_sha(head) and revision(repo) == head, "stale candidate")
    require(git(repo, "status", "--porcelain", "--untracked-files=all") == b"",
            "candidate worktree dirty")
    require(revision(repo, task.base) == task.base, "base identity mismatch")
    parents = git(repo, "rev-list", "--parents", "-n", "1", head).decode().split()
    require(parents == [head, task.base], "not one reviewed direct candidate commit")
    changed = frozenset(p.decode("utf-8") for p in git(
        repo, "diff", "--no-renames", "--name-only", "-z", task.base, head, "--"
    ).split(b"\0") if p)
    require(changed == task.paths, "actual changed-path roster differs")
    for path in changed:
        entry = git(repo, "ls-tree", "-z", head, "--", path)
        require(entry.startswith(b"100644 blob ") and entry.endswith(b"\t" + path.encode() + b"\0"),
                "only approved ordinary text blobs")
    return changed


@dataclass(frozen=True)
class Execution:
    fingerprint: str
    head: str
    actor: Actor
    runtime: str
    model: str
    # A nonnegative actual settlement, not a quotation or LLM claim.
    spent_cents: int


@dataclass(frozen=True)
class Check:
    name: str
    status: str
    independent: bool


@dataclass(frozen=True)
class Evidence:
    fingerprint: str
    head: str
    run_id: str
    checks: tuple
    # Trusted CI input in the fixture; real systems must authenticate issuer and bind run.
    issuer: str


class ReviewKind(str, Enum):
    SELF = "SELF"
    PEER = "PEER"
    OWNER = "OWNER"
    SPECIALIST = "SPECIALIST"


@dataclass(frozen=True)
class Review:
    fingerprint: str
    head: str
    person: str
    actor: Actor
    kind: ReviewKind
    sequence: int
    approved: bool


def eligible_for_integration(repo, task, authorization, execution, evidence, reviews, *, requester):
    check_authorization(task, authorization)
    require(requester == task.owner, "separate integration owner required")
    head = execution.head
    inspect_candidate(repo, task, head)
    require(execution.fingerprint == task.fingerprint, "execution contract mismatch")
    require(isinstance(execution.actor, Actor), "invalid execution actor")
    require(type(execution.spent_cents) is int and 0 <= execution.spent_cents <= task.budget_cents,
            "execution cost exceeds approved budget")
    if execution.actor == Actor.AGENT:
        require(task.risk != Risk.RED, "red candidate must be human implemented")
        require(bool(execution.runtime.strip()) and bool(execution.model.strip())
                and execution.model != "human-only", "agent runtime/model provenance required")
    else:
        require(execution.runtime == "human" and execution.model == "human-only",
                "human-only provenance required")
    require(evidence.fingerprint == task.fingerprint and evidence.head == head
            and evidence.issuer == "trusted-fixture-ci" and bool(evidence.run_id.strip()),
            "stale or untrusted evidence")
    names = [c.name for c in evidence.checks]
    require(len(names) == len(set(names)) and set(names) == task.checks,
            "missing/duplicate/extra check receipt")
    require(all(c.status == "PASS" and c.independent is True for c in evidence.checks),
            "failed/skipped/nonindependent check")
    required = {ReviewKind.SELF: task.engineer, ReviewKind.OWNER: task.owner}
    if task.risk in (Risk.YELLOW, Risk.RED):
        required[ReviewKind.PEER] = task.reviewer
    if task.risk == Risk.RED:
        required[ReviewKind.SPECIALIST] = task.specialist
    seen = {}
    for review in reviews:
        require(review.fingerprint == task.fingerprint and review.head == head,
                "stale review")
        require(review.actor == Actor.HUMAN and review.approved is True,
                "required review must be human approval")
        require(review.kind in required and review.kind not in seen
                and review.person == required[review.kind],
                "missing or wrong assigned review role")
        require(type(review.sequence) is int and review.sequence > 0, "invalid review sequence")
        seen[review.kind] = review.sequence
    require(set(seen) == set(required), "required review absent")
    require(len(set(seen.values())) == len(seen), "ambiguous review order")
    require(all(seen[ReviewKind.SELF] < seq for kind, seq in seen.items()
                if kind != ReviewKind.SELF), "self-review must precede others")
    require(all(seq < seen[ReviewKind.OWNER] for kind, seq in seen.items()
                if kind != ReviewKind.OWNER), "owner decision must follow required reviews")
    # Eligibility only: no actual integration or remote action in this lab.
    return "ELIGIBLE_FOR_INTEGRATION_REVIEW"
