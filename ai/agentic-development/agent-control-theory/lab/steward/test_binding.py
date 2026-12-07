import json
from pathlib import Path
import subprocess
import tempfile
import unittest

from binding import verify


class StewardTests(unittest.TestCase):
    def setUp(self):
        temp=tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.target=Path(temp.name)/"target"
        self.steward=Path(temp.name)/"steward"
        for repo in (self.target,self.steward):
            repo.mkdir()
            self.git(repo,"init","-q")
            self.git(repo,"config","user.name","ACT fixture")
            self.git(repo,"config","user.email","act@example.invalid")
        (self.target/"feature.java").write_text("class Feature {}")
        (self.target/"policy.txt").write_text("immutable owner policy")
        self.base=self.commit(self.target)
        self.binding={"target":"fixture-target","base":self.base,"allowed_paths":["feature.java"]}
        (self.steward/"binding.json").write_text(json.dumps(self.binding))
        self.approved=self.commit(self.steward)

    def git(self,repo,*args):
        return subprocess.check_output(["git","-C",str(repo),*args]).decode().strip()

    def commit(self,repo):
        self.git(repo,"add","-A")
        self.git(repo,"commit","-qm","fixture")
        return self.git(repo,"rev-parse","HEAD")

    def verify(self,head,base=None,identity="fixture-target"):
        return verify(self.steward,self.approved,self.target,identity,base or self.base,head)

    def good(self):
        (self.target/"feature.java").write_text("class Feature { int version=2; }")
        return self.commit(self.target)

    def test_exact_good_commit_ignores_dirty_tree(self):
        head=self.good()
        (self.target/"policy.txt").write_text("dirty uncommitted")
        result=self.verify(head)
        self.assertEqual(result["changed_paths"],["feature.java"])
        self.assertEqual(result["decision"],"SCOPE_ELIGIBLE_NOT_APPROVED")

    def test_candidate_edited_steward_scope_does_not_authorize(self):
        self.binding["allowed_paths"].append("policy.txt")
        (self.steward/"binding.json").write_text(json.dumps(self.binding))
        self.commit(self.steward)
        (self.target/"policy.txt").write_text("weakened")
        with self.assertRaisesRegex(ValueError,"outside approved scope"):
            self.verify(self.commit(self.target))

    def test_deletion_and_rename_include_both_paths(self):
        (self.target/"feature.java").rename(self.target/"other.java")
        (self.target/"policy.txt").unlink()
        with self.assertRaisesRegex(ValueError,"other.java, policy.txt"):
            self.verify(self.commit(self.target))

    def test_wrong_identity_and_stale_base(self):
        head=self.good()
        with self.assertRaisesRegex(ValueError,"wrong target"):
            self.verify(head,identity="another")
        with self.assertRaisesRegex(ValueError,"stale base"):
            self.verify(head,base=head)

    def test_ref_and_empty_rejected(self):
        with self.assertRaisesRegex(ValueError,"exact commit"):
            self.verify("HEAD")
        with self.assertRaisesRegex(ValueError,"distinct ancestor"):
            self.verify(self.base)

    def test_diverged_head_rejected(self):
        self.good()
        # orphan commit has no ancestor matching approved base
        self.git(self.target,"checkout","--orphan","unrelated")
        (self.target/"feature.java").write_text("class Unrelated {}")
        with self.assertRaisesRegex(ValueError,"ancestor"):
            self.verify(self.commit(self.target))


if __name__=="__main__":
    unittest.main()
