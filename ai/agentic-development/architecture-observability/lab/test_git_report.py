import json
import subprocess
import tempfile
import unittest
from pathlib import Path
from git_report import git, report

class GitReportTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.repo = Path(self.temp.name)
        git(self.repo, "init", "-q")
        git(self.repo, "config", "user.name", "AOG fixture")
        git(self.repo, "config", "user.email", "fixture@example.invalid")
        self.write("policy.json", json.dumps({"protected_paths": ["ci/"], "test_paths": ["tests/"]}))
        self.write("ci/gate.py", "old")
        self.write("tests/test_order.py", "old")
        self.write("src/order.java", "old")
        self.base = self.commit()

    def write(self, name, text):
        path = self.repo / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)

    def commit(self):
        git(self.repo, "add", "-A")
        git(self.repo, "commit", "-qm", "fixture")
        return git(self.repo, "rev-parse", "HEAD").decode().strip()

    def check(self, head):
        return report(self.repo, self.base, head, head, "policy.json")

    def test_normal_change(self):
        self.write("src/order.java", "new")
        r = self.check(self.commit())
        self.assertEqual([], r["blockers"])
        self.assertEqual([{"path": "src/order.java", "status": "M"}], r["changes"])

    def test_base_policy_cannot_be_weakened(self):
        self.write("policy.json", '{"protected_paths":[],"test_paths":[]}')
        self.write("ci/gate.py", "weaken")
        self.assertEqual(["protected-change:ci/gate.py","protected-change:policy.json"], self.check(self.commit())["blockers"])

    def test_deleted_test(self):
        (self.repo / "tests/test_order.py").unlink()
        self.assertIn("deleted-test-file:tests/test_order.py", self.check(self.commit())["blockers"])

    def test_rename_is_visible_as_deletion(self):
        (self.repo / "tests/test_order.py").rename(self.repo / "src/replacement.py")
        self.assertIn("deleted-test-file:tests/test_order.py", self.check(self.commit())["blockers"])

    def test_stale(self):
        self.write("src/order.java", "new")
        head = self.commit()
        with self.assertRaisesRegex(ValueError, "stale"):
            report(self.repo, self.base, head, self.base, "policy.json")

    def test_diverged_base(self):
        self.write("src/order.java", "one")
        other = self.commit()
        git(self.repo, "checkout", "--detach", self.base)
        self.write("src/order.java", "two")
        head = self.commit()
        with self.assertRaisesRegex(ValueError, "ancestor"):
            report(self.repo, other, head, head, "policy.json")

    def test_uncommitted_worktree_is_not_evidence(self):
        self.write("src/order.java", "new")
        head = self.commit()
        self.write("ci/gate.py", "dirty")
        self.assertEqual([], self.check(head)["blockers"])

if __name__ == "__main__":
    unittest.main()
