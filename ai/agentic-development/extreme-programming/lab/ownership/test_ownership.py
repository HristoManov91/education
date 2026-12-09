"""Negative controls use real disposable Git commits and exact blobs."""
import copy
import json
from pathlib import Path
import tempfile
import unittest

from ownership import (
    InvalidEvidence, anchor, blob, git, sha, sha256,
    validate_inbox, validate_phases, validate_walk,
)
from run_ownership import (
    DEPENDENCIES, ORDER, PLAN, PRICING, SERVICE, ORACLE,
    commit, initialize, inbox, phase_receipt, walkthrough, write,
)


class OwnershipTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory(prefix="ownership-test-")
        cls.addClassCleanup(cls.tmp.cleanup)
        root = Path(cls.tmp.name)
        cls.repo = root / "repo"
        out = root / "out"
        out.mkdir()
        cls.base = initialize(cls.repo)
        cls.protected = {p: sha256(blob(cls.repo, cls.base, p)[1]) for p in ("SPEC.txt", "weak_test.py")}
        cls.oracle_digest = sha256(ORACLE.read_bytes())
        cls.receipts, cls.reports = [], {}
        parent = cls.base
        for p, (name, body) in zip(PLAN, [("order.py", ORDER), ("pricing.py", PRICING), ("service.py", SERVICE)]):
            write(cls.repo, name, body)
            current = commit(cls.repo, p["id"])
            receipt, evidence = phase_receipt(cls.repo, p, parent, current, out)
            cls.receipts.append(receipt)
            cls.reports[p["id"]] = evidence
            parent = current
        cls.head = sha(cls.repo)
        cls.walk = walkthrough(cls.repo, cls.head)
        cls.questions = inbox(cls.repo, cls.head)

    def phases(self, receipts=None, reports=None, plan=None, protected=None, head=None):
        return validate_phases(self.repo, self.base, head or self.head,
            PLAN if plan is None else plan,
            self.receipts if receipts is None else receipts,
            self.reports if reports is None else reports,
            self.protected if protected is None else protected, self.oracle_digest)

    def walks(self, steps=None, head=None):
        return validate_walk(self.repo, self.base, head or self.head,
                             self.walk if steps is None else steps, DEPENDENCIES)

    def reviews(self, rows=None, head=None):
        return validate_inbox(self.repo, head or self.head, ["Q1", "Q2"],
                              self.questions if rows is None else rows)

    def test_exact_commit_receipts_walk_and_inbox_pass(self):
        self.assertTrue(self.phases())
        self.assertTrue(self.walks())
        self.assertTrue(self.reviews())

    def test_missing_reordered_or_forged_parent_phase_rejected(self):
        with self.assertRaisesRegex(InvalidEvidence, "roster"):
            self.phases(receipts=self.receipts[:-1])
        with self.assertRaisesRegex(InvalidEvidence, "order"):
            self.phases(receipts=list(reversed(self.receipts)))
        r = copy.deepcopy(self.receipts)
        r[1]["parent"] = self.base
        with self.assertRaisesRegex(InvalidEvidence, "parent"):
            self.phases(receipts=r)

    def test_actual_scope_not_claimed_scope_controls_admission(self):
        r = copy.deepcopy(self.receipts)
        r[0]["paths"].append("unapproved.py")
        with self.assertRaisesRegex(InvalidEvidence, "scope"):
            self.phases(receipts=r)
        p = copy.deepcopy(PLAN)
        p[0]["paths"] = ["SPEC.txt"]
        with self.assertRaisesRegex(InvalidEvidence, "scope"):
            self.phases(plan=p)

    def test_report_digest_and_wrong_head_rejected(self):
        reports = dict(self.reports)
        reports["P1"] = reports["P1"] + b" "
        with self.assertRaisesRegex(InvalidEvidence, "digest"):
            self.phases(reports=reports)
        data = json.loads(self.reports["P1"])
        data["commit"] = self.head
        reports["P1"] = json.dumps(data).encode()
        r = copy.deepcopy(self.receipts)
        r[0]["report_sha256"] = sha256(reports["P1"])
        with self.assertRaisesRegex(InvalidEvidence, "bound"):
            self.phases(receipts=r, reports=reports)

    def test_named_failure_or_missing_check_cannot_be_green(self):
        for mutation in ("missing", "failure"):
            data = json.loads(self.reports["P2"])
            if mutation == "missing":
                data["checks"].pop()
            else:
                data["checks"][0]["passed"] = False
            reports = dict(self.reports)
            reports["P2"] = json.dumps(data).encode()
            r = copy.deepcopy(self.receipts)
            r[1]["report_sha256"] = sha256(reports["P2"])
            with self.assertRaisesRegex(InvalidEvidence, "named evidence"):
                self.phases(receipts=r, reports=reports)

    def test_protected_baseline_and_human_review_cannot_be_forged(self):
        protected = dict(self.protected)
        protected["SPEC.txt"] = "0" * 64
        with self.assertRaisesRegex(InvalidEvidence, "baseline"):
            self.phases(protected=protected)
        r = copy.deepcopy(self.receipts)
        r[-1]["review"] = "approved"
        with self.assertRaisesRegex(InvalidEvidence, "human"):
            self.phases(receipts=r)

    def test_walk_missing_coverage_and_wrong_logical_order_rejected(self):
        with self.assertRaisesRegex(InvalidEvidence, "coverage"):
            self.walks(steps=self.walk[:-1])
        with self.assertRaisesRegex(InvalidEvidence, "ordering"):
            self.walks(steps=list(reversed(self.walk)))

    def test_blob_excerpt_line_and_stale_anchor_rejected(self):
        for key, value in (("blob", "0" * 40), ("excerpt", "invented"),
                           ("last", 100), ("head", self.receipts[0]["commit"])):
            steps = copy.deepcopy(self.walk)
            steps[0]["anchor"][key] = value
            with self.subTest(key=key), self.assertRaises(InvalidEvidence):
                self.walks(steps=steps)

    def test_open_answered_or_unsupported_blocker_rejected(self):
        for state in ("open", "answered", "resolved"):
            rows = copy.deepcopy(self.questions)
            rows[0]["state"] = state
            rows[0]["verified"] = False
            with self.subTest(state=state), self.assertRaises(InvalidEvidence):
                self.reviews(rows=rows)
        with self.assertRaisesRegex(InvalidEvidence, "roster"):
            self.reviews(rows=self.questions[1:])

    def test_anchors_do_not_allow_untracked_traversal_or_wrong_revision(self):
        for path in ("../order.py", "missing.py", "/order.py", "order.py:other"):
            with self.subTest(path=path), self.assertRaises(InvalidEvidence):
                anchor(self.repo, self.head, path, 1, 1)
        with self.assertRaisesRegex(InvalidEvidence, "complete commit"):
            anchor(self.repo, "HEAD", "order.py", 1, 1)


if __name__ == "__main__":
    unittest.main()
