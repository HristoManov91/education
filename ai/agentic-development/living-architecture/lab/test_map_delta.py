import tempfile
from pathlib import Path
import subprocess
import unittest

from map_delta import compare, snapshot, ContractError

A = "src/main/java/edu/dsf/A.java"
B = "src/main/java/edu/dsf/B.java"


def concept(kind, ident, parent=None, file=None):
    text = f"---\ntype: C4 {kind}\ntitle: {ident}\nstatus: stable\ngroma:\n  id: {ident}\n"
    if parent:
        text += f"  parent: {parent}\n"
    if file:
        text += f"  code:\n    - scanner: java\n      file: {file}\n"
    return text + "---\n"


class GitMapTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.repo = Path(self.temp.name)
        self.git("init", "-q")
        self.git("config", "user.name", "DSF")
        self.git("config", "user.email", "dsf@example.invalid")
        self.write(A, "class A {}")
        self.write("groma/system.md", concept("System", "system"))
        self.write("groma/api.md", concept("Container", "api", "system"))
        self.write("groma/a.md", concept("Component", "a", "api", A))
        self.base = self.commit()

    def git(self, *args):
        return subprocess.check_output(["git", "-C", str(self.repo), *args]).decode().strip()

    def write(self, name, text):
        p = self.repo / name
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text)

    def commit(self):
        self.git("add", ".")
        self.git("commit", "-qm", "fixture")
        return self.git("rev-parse", "HEAD")

    def test_source_only_change_and_new_owner(self):
        self.write(A, "class A { int n; }")
        self.write(B, "class B {}")
        self.write("groma/b.md", concept("Component", "b", "api", B))
        head = self.commit()
        self.write(A, "uncommitted noise")
        d = compare(self.repo, self.base, head)
        self.assertEqual(d["changed_sources"], [A])
        self.assertEqual(d["added_sources"], [B])
        self.assertEqual(d["affected_components"], ["a", "b"])

    def test_unmapped_new_source(self):
        self.write(B, "class B {}")
        with self.assertRaisesRegex(ContractError, "unmapped source"):
            snapshot(self.repo, self.commit())

    def test_duplicate_ownership(self):
        self.write("groma/b.md", concept("Component", "b", "api", A))
        with self.assertRaisesRegex(ContractError, "duplicate source owner"):
            snapshot(self.repo, self.commit())

    def test_invalid_parent(self):
        self.write("groma/a.md", concept("Component", "a", "unknown", A))
        with self.assertRaisesRegex(ContractError, "invalid parent"):
            snapshot(self.repo, self.commit())

    def test_reject_ref_not_sha(self):
        with self.assertRaisesRegex(ContractError, "exact commit SHA"):
            snapshot(self.repo, "HEAD")

    def test_duplicate_id(self):
        self.write("groma/b.md", concept("Component", "a", "api", A))
        with self.assertRaisesRegex(ContractError, "duplicate ID"):
            snapshot(self.repo, self.commit())

    def test_stale_code_reference(self):
        (self.repo / A).unlink()
        with self.assertRaisesRegex(ContractError, "stale Java source"):
            snapshot(self.repo, self.commit())


if __name__ == "__main__":
    unittest.main()
