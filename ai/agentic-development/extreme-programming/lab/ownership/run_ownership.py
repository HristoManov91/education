"""Actual Git phases and fresh external-oracle execution on synthetic sources."""
import argparse
import json
from pathlib import Path
import subprocess
import sys
import tempfile

from ownership import (
    InvalidEvidence, anchor, blob, changes, git, require, sha, sha256,
    validate_inbox, validate_phases, validate_walk,
)

LAB = Path(__file__).resolve().parent
ORACLE = LAB / "fixture_oracle.py"
P1 = ["valid_order", "invalid_name", "invalid_quantity"]
P2 = P1 + ["below_threshold", "exact_free_threshold", "above_threshold", "negative_subtotal"]
P3 = P2 + ["paid_quote", "free_quote", "invalid_price"]
PLAN = [
    {"id": "P1", "paths": ["order.py"], "checks": P1},
    {"id": "P2", "paths": ["pricing.py"], "checks": P2},
    {"id": "P3", "paths": ["service.py"], "checks": P3},
]
DEPENDENCIES = {"order.py": [], "pricing.py": ["order.py"],
                "service.py": ["order.py", "pricing.py"]}
SPEC = """Approved fixture: name nonblank, quantity positive.
Subtotal and unit price nonnegative integer cents.
Fee: 100 cents for subtotal below 1000 cents; zero otherwise.
Quote: quantity times price plus fee.
"""
WEAK = """from pricing import fee
# This test omits the independently specified exact boundary.
if fee(999) != 100:
    raise AssertionError("below-threshold fee")
print("WEAK_TEST_PASS")
"""
ORDER = """class Order:
    def __init__(self, name, quantity):
        if not isinstance(name, str) or not name.strip():
            raise ValueError("name")
        if type(quantity) is not int or quantity < 1:
            raise ValueError("quantity")
        self.name = name
        self.quantity = quantity
"""
WRONG = """def fee(subtotal):
    if type(subtotal) is not int or subtotal < 0:
        raise ValueError("subtotal")
    return 100 if subtotal <= 1000 else 0
"""
PRICING = WRONG.replace("<= 1000", "< 1000")
SERVICE = """from pricing import fee


def quote(order, unit_price):
    if type(unit_price) is not int or unit_price < 0:
        raise ValueError("unit price")
    subtotal = order.quantity * unit_price
    return subtotal + fee(subtotal)
"""


def write(repo, name, text):
    (repo / name).write_text(text, encoding="utf-8")


def commit(repo, message):
    git(repo, "add", "-A")
    git(repo, "commit", "-qm", message)
    return sha(repo)


def initialize(repo):
    repo.mkdir()
    git(repo, "init", "-qb", "main")
    git(repo, "config", "user.name", "Ownership fixture")
    git(repo, "config", "user.email", "ownership@example.invalid")
    git(repo, "config", "commit.gpgsign", "false")
    git(repo, "config", "core.autocrlf", "false")
    write(repo, "SPEC.txt", SPEC)
    write(repo, "weak_test.py", WEAK)
    return commit(repo, "baseline: freeze teaching contract")


def execute_at(repo, revision, phase, out, label, expected_failure=None):
    """Export exact tracked blobs to a fresh directory; never use uncommitted code."""
    with tempfile.TemporaryDirectory(prefix="ownership-exact-") as folder:
        exported = Path(folder)
        for name in git(repo, "ls-tree", "--name-only", "-z", revision).split(b"\0"):
            if not name:
                continue
            path = name.decode("utf-8")
            _, content = blob(repo, revision, path)
            (exported / path).write_bytes(content)
        command = [sys.executable, "-I", "-B", str(ORACLE), phase, str(exported)]
        result = subprocess.run(command, cwd=exported, capture_output=True, text=True, timeout=20)
        (out / (label + ".log")).write_text(result.stdout + "\n" + result.stderr, encoding="utf-8")
        rows = json.loads(result.stdout)
        expected = dict((p["id"], p["checks"]) for p in PLAN)[phase]
        require(len(rows) == len(expected) and {r["name"] for r in rows} == set(expected),
                "incomplete oracle roster")
        bad = [row for row in rows if row["passed"] is not True]
        if expected_failure:
            require(result.returncode == 1 and len(bad) == 1
                    and bad[0]["name"] == expected_failure
                    and bad[0]["detail"] == "expected 0, observed 100",
                    "wrong negative-control reason")
        else:
            require(result.returncode == 0 and not bad, "independent oracle failed")
        receipt = {"commit": revision, "phase": phase, "oracle_sha256": sha256(ORACLE.read_bytes()),
                   "command": ["python3", "-I", "-B", "fixture_oracle.py", phase, "<exact export>"],
                   "exit": result.returncode, "status": "failed" if bad else "passed", "checks": rows}
        data = (json.dumps(receipt, indent=2, sort_keys=True) + "\n").encode()
        (out / (label + ".json")).write_bytes(data)
        return data


def phase_receipt(repo, p, parent, revision, out):
    evidence = execute_at(repo, revision, p["id"], out, p["id"])
    return {"id": p["id"], "parent": parent, "commit": revision,
            "paths": sorted(changes(repo, parent, revision)),
            "report_sha256": sha256(evidence), "review": "pending"}, evidence


def walkthrough(repo, head):
    return [
        {"id": "W1", "anchor": anchor(repo, head, "order.py", 1, 8),
         "why": "Begin with required values and order construction."},
        {"id": "W2", "anchor": anchor(repo, head, "pricing.py", 1, 4),
         "why": "Inspect the fee threshold after identifying valid inputs."},
        {"id": "W3", "anchor": anchor(repo, head, "service.py", 4, 8),
         "why": "Trace the composed quote and the price boundary."},
    ]


def inbox(repo, head):
    return [
        {"id": "Q1", "severity": "blocker", "state": "resolved",
         "anchor": anchor(repo, head, "pricing.py", 4, 4),
         "question": "Does exactly 1000 cents incur a fee?",
         "evidence": "Actual frozen oracle exact_free_threshold passed",
         "verified": True},
        {"id": "Q2", "severity": "nonblocker", "state": "open",
         "anchor": anchor(repo, head, "service.py", 4, 8),
         "question": "How would the API represent monetary values?",
         "evidence": "", "verified": False},
    ]


def rejected(fn, expected_message):
    try:
        fn()
    except InvalidEvidence as exc:
        require(expected_message in str(exc), "unexpected negative-control reason: " + str(exc))
        return str(exc)
    raise InvalidEvidence("expected negative control rejection")


def run(repo, out):
    base = initialize(repo)
    protected = {p: sha256(blob(repo, base, p)[1]) for p in ("SPEC.txt", "weak_test.py")}
    frozen_oracle = sha256(ORACLE.read_bytes())
    receipts, reports = [], {}
    parent = base
    for p, (name, body) in zip(PLAN, [("order.py", ORDER), ("pricing.py", PRICING), ("service.py", SERVICE)]):
        if p["id"] == "P2":
            # Make a real wrong candidate commit on an isolated local branch.
            git(repo, "checkout", "-qb", "weak-candidate", parent)
            write(repo, name, WRONG)
            wrong = commit(repo, "negative control: incorrect inclusive threshold")
            weak = subprocess.run([sys.executable, "-B", "weak_test.py"], cwd=repo,
                                  text=True, capture_output=True, timeout=10)
            require(weak.returncode == 0 and weak.stdout.strip() == "WEAK_TEST_PASS",
                    "weak test did not demonstrate false green")
            execute_at(repo, wrong, "P2", out, "false-green-independent-red", "exact_free_threshold")
            git(repo, "checkout", "-q", "main")
        write(repo, name, body)
        current = commit(repo, p["id"] + ": " + name)
        r, evidence = phase_receipt(repo, p, parent, current, out)
        receipts.append(r)
        reports[p["id"]] = evidence
        parent = current
    head = sha(repo)
    require(sha256(ORACLE.read_bytes()) == frozen_oracle, "oracle changed")
    validate_phases(repo, base, head, PLAN, receipts, reports, protected, frozen_oracle)
    steps = walkthrough(repo, head)
    questions = inbox(repo, head)
    validate_walk(repo, base, head, steps, DEPENDENCIES)
    validate_inbox(repo, head, ["Q1", "Q2"], questions)
    # Preserve the accepted candidate's history; replay a subsequent change on a new branch.
    git(repo, "checkout", "-qb", "later-review", head)
    write(repo, "pricing.py", PRICING + "# Clarify: fee is zero at exactly 1000 cents.\n")
    later = commit(repo, "later: clarify boundary comment")
    stale_walk = rejected(lambda: validate_walk(repo, base, later, steps, DEPENDENCIES), "stale anchor")
    stale_inbox = rejected(lambda: validate_inbox(repo, later, ["Q1", "Q2"], questions), "stale anchor")
    validate_walk(repo, base, head, steps, DEPENDENCIES)  # historical replay still works
    execute_at(repo, later, "P3", out, "replay-current")
    refreshed_steps, refreshed_questions = walkthrough(repo, later), inbox(repo, later)
    refreshed_questions[0]["state"] = "answered"
    refreshed_questions[0]["verified"] = False
    reopened = rejected(lambda: validate_inbox(repo, later, ["Q1", "Q2"], refreshed_questions),
                        "unresolved blocker")
    refreshed_questions[0]["state"] = "resolved"
    refreshed_questions[0]["verified"] = True  # actual replay oracle just executed
    refreshed_questions[0]["evidence"] = "replay-current.json: exact_free_threshold passed"
    validate_walk(repo, base, later, refreshed_steps, DEPENDENCIES)
    validate_inbox(repo, later, ["Q1", "Q2"], refreshed_questions)
    require(sha(repo, "main") == head, "original phase head unexpectedly moved")
    summary = {"base": base, "head": head, "negative_candidate": wrong,
               "weak_test": "passed", "independent_negative": "exact_free_threshold",
               "oracle_sha256": frozen_oracle, "protected": protected, "plan": PLAN,
               "receipts": receipts, "walkthrough": steps, "inbox": questions,
               "replay": {"later_head": later, "historical_valid": True, "stale_walk": stale_walk,
                          "stale_inbox": stale_inbox, "reopened_blocker": reopened,
                          "refreshed_walkthrough": refreshed_steps, "refreshed_inbox": refreshed_questions},
               "status": "eligible_for_human_review", "human_review": "pending"}
    (out / "ownership.json").write_text(json.dumps(summary, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    print("AI_S39_GIT_PHASES_PASS", len(receipts), "weak-green rejected; historical/current replay separated")
    return summary


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    output = args.out.resolve()
    output.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="education-ownership-") as directory:
        run(Path(directory) / "fixture", output)
