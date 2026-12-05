import copy
import json
import unittest
from pathlib import Path
from evidence import assess, instability

class EvidenceTest(unittest.TestCase):
    def setUp(self):
        self.b = json.loads(Path("fixtures/evidence.json").read_text())
        self.p = json.loads(Path("fixtures/policy.json").read_text())

    def report(self):
        return assess(self.b, self.p)

    def test_valid(self):
        r = self.report()
        self.assertEqual([], r["blockers"])
        self.assertEqual(1, r["queries"])
        self.assertIn("M3 -> M4: sql", r["diagram"])

    def test_stale(self):
        self.b["head"] = "old"
        self.assertIn("stale-head", self.report()["blockers"])

    def test_missing_trace(self):
        self.b["spans"] = []
        with self.assertRaisesRegex(ValueError, "root"):
            self.report()

    def test_missing_edge(self):
        self.b["spans"].pop()
        self.assertIn("missing-edge:order->order-db", self.report()["blockers"])

    def test_forbidden_edge(self):
        self.b["spans"][2]["parent"] = "s2"
        self.assertIn("forbidden-edge:notification->order-db", self.report()["blockers"])

    def test_orphan(self):
        self.b["spans"][2]["parent"] = "unknown"
        with self.assertRaisesRegex(ValueError, "orphan"):
            self.report()

    def test_duplicate(self):
        self.b["spans"].append(copy.deepcopy(self.b["spans"][1]))
        with self.assertRaisesRegex(ValueError, "duplicate"):
            self.report()

    def test_cycle(self):
        self.b["spans"][1]["parent"] = "s3"
        self.b["spans"][2]["parent"] = "s2"
        with self.assertRaisesRegex(ValueError, "cycle"):
            self.report()

    def test_query_budget(self):
        s = copy.deepcopy(self.b["spans"][2])
        s["id"] = "s4"
        self.b["spans"].append(s)
        self.assertIn("query-budget", self.report()["blockers"])

    def test_stale_test(self):
        self.b["tests"][0]["head"] = "old"
        self.assertIn("missing-acceptance:R1", self.report()["blockers"])

    def test_failed_acceptance(self):
        self.b["tests"][0]["status"] = "failed"
        self.assertIn("missing-acceptance:R1", self.report()["blockers"])

    def test_protected(self):
        self.b["changed_paths"].append("policy.json")
        self.assertIn("protected-change:policy.json", self.report()["blockers"])

    def test_deleted_test(self):
        self.b["deleted_tests"].append("acceptance-order")
        self.assertIn("deleted-test:acceptance-order", self.report()["blockers"])

    def test_stable_diagram(self):
        first = self.report()["diagram"]
        self.b["spans"].reverse()
        self.assertEqual(first, self.report()["diagram"])

    def test_instability(self):
        self.assertEqual(.25, instability(3, 1))
        self.assertIsNone(instability(0, 0))

if __name__ == "__main__":
    unittest.main()
