import os
from pathlib import Path
import subprocess
import tempfile
import unittest

from verify_protected import ROOT, VM25, WORKFLOW, violations


class ProtectedGitObjectsTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix="aca-git-")
        self.addCleanup(self.temp.cleanup)
        self.repo = Path(self.temp.name)
        self.git("init", "-q")
        self.git("config", "user.email", "fixture@example.invalid")
        self.git("config", "user.name", "Fixture")
        self.git("config", "core.filemode", "true")
        self.test = ROOT + "lab/verification/src/test/java/ArchitectureTest.java"
        self.migration = ROOT + "lab/adapter-jdbc/src/main/resources/db/aca/V1__schema.sql"
        self.manifest = ROOT + "lab/inventory-unit.json"
        self.gate = ROOT + "gates/verify_protected.py"
        self.pom = ROOT + "lab/core/pom.xml"
        self.old_migration = VM25 + "V1__create.sql"
        for path in (self.test, self.migration, self.manifest, self.gate, self.pom, self.old_migration, WORKFLOW):
            self.write(path, "trusted original\n")
        self.write(ROOT + "lab/core/src/main/java/Recipe.java", "old code\n")
        self.base = self.snapshot("reviewed baseline")

    def git(self, *args):
        return subprocess.check_output(["git", "-C", str(self.repo), *args]).decode().strip()

    def write(self, name, content):
        path = self.repo / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def snapshot(self, message):
        self.git("add", "-A")
        self.git("commit", "-qm", message)
        return self.git("rev-parse", "HEAD")

    def changed(self):
        return violations(self.repo, self.base, self.snapshot("candidate"))

    def test_new_migration_new_test_and_implementation_change_are_allowed(self):
        self.write(self.migration.replace("V1__", "V2__"), "new migration")
        self.write(self.test.replace("ArchitectureTest", "NewTest"), "new assertions")
        self.write(ROOT + "lab/core/src/main/java/Recipe.java", "new implementation")
        self.assertEqual([], self.changed())

    def test_applied_migration_cannot_be_edited_even_with_new_migration(self):
        self.write(self.migration, "rewritten DDL")
        self.write(self.migration.replace("V1__", "V2__"), "new migration")
        self.assertEqual([self.migration], self.changed())

    def test_existing_vm25_migration_is_also_protected(self):
        self.write(self.old_migration, "altered history")
        self.assertEqual([self.old_migration], self.changed())

    def test_same_test_name_with_weakened_assertions_and_manifest_fails(self):
        self.write(self.test, "always succeeds")
        self.write(self.manifest, "same count different contract")
        self.assertEqual(sorted([self.test, self.manifest]), self.changed())

    def test_deleting_or_renaming_protected_test_fails(self):
        self.git("mv", self.test, self.test.replace("ArchitectureTest", "DifferentTest"))
        self.assertEqual([self.test], self.changed())

    def test_candidate_cannot_redefine_gate_workflow_or_core_build(self):
        for path in (self.gate, WORKFLOW, self.pom):
            self.write(path, "skip all verification")
        self.assertEqual(sorted([self.gate, WORKFLOW, self.pom]), self.changed())

    def test_mode_change_is_detected_even_with_unchanged_blob(self):
        path = self.repo / self.test
        os.chmod(path, 0o755)
        self.assertEqual([self.test], self.changed())


if __name__ == "__main__":
    unittest.main()
