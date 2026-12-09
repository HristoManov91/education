"""Real Git positive/negative controls. Never run or install a hook."""
from dataclasses import replace
from pathlib import Path
import os
import tempfile
import unittest

from promotion import Approval, Rejected, digest, git, promote, revision, tree

BASE = {"lesson.txt": b"original lesson\n",
        "oracle.txt": b"protected independent contract\n"}
APPROVED = b"reviewed lesson revision\n"


def init(repo):
    repo.mkdir()
    git(repo, "init", "-qb", "main", "--template=")
    git(repo, "config", "user.name", "Synthetic fixture")
    git(repo, "config", "user.email", "fixture@example.invalid")
    git(repo, "config", "commit.gpgsign", "false")
    git(repo, "config", "core.autocrlf", "false")
    for path, content in BASE.items():
        (repo / path).write_bytes(content)
    return commit(repo, "baseline")


def commit(repo, message):
    git(repo, "add", "-A")
    git(repo, "commit", "-qm", message)
    return revision(repo)


class PromotionTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory(prefix="education-sbx-promotion-")
        self.addCleanup(folder.cleanup)
        root = Path(folder.name)
        self.source, self.receiver = root / "source", root / "receiver"
        self.base, self.receiver_base = init(self.source), init(self.receiver)
        self.receiver_metadata = git(self.receiver, "config", "--local", "--list")

    def candidate(self):
        (self.source / "lesson.txt").write_bytes(APPROVED)
        head = commit(self.source, "approved teaching change")
        # Expected bytes come from the trusted fixture contract, not candidate output.
        return Approval(self.base, head, self.receiver_base,
                        (("lesson.txt", digest(APPROVED)),))

    def assert_untouched(self):
        self.assertEqual(self.receiver_base, revision(self.receiver))
        self.assertEqual(BASE["lesson.txt"], (self.receiver / "lesson.txt").read_bytes())
        self.assertEqual(BASE["oracle.txt"], (self.receiver / "oracle.txt").read_bytes())
        self.assertEqual(b"", git(self.receiver, "status", "--porcelain"))
        self.assertEqual(self.receiver_metadata, git(self.receiver, "config", "--local", "--list"))

    def test_metadata_can_change_without_status_and_is_not_promoted(self):
        hook_dir = self.source / ".git" / "local-fixture-hooks"
        hook_dir.mkdir()
        hook = hook_dir / "pre-commit"
        # Deliberately inert and nonexecutable. Never invoked; wrapper disables hooks.
        hook.write_text("# inert metadata fixture; not a script\n")
        os.chmod(hook, 0o600)
        git(self.source, "config", "core.hooksPath", ".git/local-fixture-hooks")
        self.assertTrue(hook.is_file())
        self.assertEqual(b".git/local-fixture-hooks\n", git(self.source, "config", "--local", "--get", "core.hooksPath"))
        self.assertEqual(b"", git(self.source, "status", "--porcelain", "--untracked-files=all"))
        approval = self.candidate()
        result = promote(self.source, self.receiver, approval)
        self.assertEqual(tree(self.source, approval.head), tree(self.receiver, result))
        self.assertFalse((self.receiver / ".git" / "local-fixture-hooks").exists())
        self.assertEqual(self.receiver_metadata, git(self.receiver, "config", "--local", "--list"))
        self.assertEqual(BASE["oracle.txt"], (self.receiver / "oracle.txt").read_bytes())

    def test_dirty_source_bytes_never_replace_reviewed_commit(self):
        approval = self.candidate()
        (self.source / "lesson.txt").write_bytes(b"unreviewed working copy text\n")
        self.assertNotEqual(b"", git(self.source, "status", "--porcelain"))
        result = promote(self.source, self.receiver, approval)
        self.assertEqual(APPROVED, (self.receiver / "lesson.txt").read_bytes())
        self.assertEqual(tree(self.source, approval.head), tree(self.receiver, result))
        self.assertEqual(b"", git(self.receiver, "status", "--porcelain"))

    def test_unexpected_protected_path_is_rejected_before_copy(self):
        (self.source / "lesson.txt").write_bytes(APPROVED)
        (self.source / "oracle.txt").write_bytes(b"unapproved contract change\n")
        head = commit(self.source, "wrong scope")
        approval = Approval(self.base, head, self.receiver_base, (("lesson.txt", digest(APPROVED)),))
        with self.assertRaisesRegex(Rejected, "scope"):
            promote(self.source, self.receiver, approval)
        self.assert_untouched()

    def test_stale_source_or_wrong_ancestry_is_rejected(self):
        approval = self.candidate()
        git(self.source, "commit", "--allow-empty", "-qm", "new revision")
        with self.assertRaisesRegex(Rejected, "stale source"):
            promote(self.source, self.receiver, approval)
        with self.assertRaisesRegex(Rejected, "direct candidate"):
            promote(self.source, self.receiver, replace(approval, head=revision(self.source)))
        self.assert_untouched()

    def test_wrong_expected_blob_digest_does_not_copy(self):
        approval = replace(self.candidate(), files=(("lesson.txt", "0" * 64),))
        with self.assertRaisesRegex(Rejected, "digest"):
            promote(self.source, self.receiver, approval)
        self.assert_untouched()

    def test_executable_mode_is_rejected_without_execution(self):
        path = self.source / "lesson.txt"
        path.write_bytes(APPROVED)
        os.chmod(path, 0o755)
        head = commit(self.source, "unapproved file mode")
        approval = Approval(self.base, head, self.receiver_base, (("lesson.txt", digest(APPROVED)),))
        with self.assertRaisesRegex(Rejected, "nonexecutable"):
            promote(self.source, self.receiver, approval)
        self.assert_untouched()

    def test_symlink_or_deleted_blob_is_rejected(self):
        path = self.source / "lesson.txt"
        path.unlink()
        path.symlink_to("oracle.txt")  # local synthetic file only
        head = commit(self.source, "unapproved file type")
        approval = Approval(self.base, head, self.receiver_base, (("lesson.txt", digest(APPROVED)),))
        with self.assertRaisesRegex(Rejected, "nonexecutable"):
            promote(self.source, self.receiver, approval)
        self.assert_untouched()
        git(self.source, "reset", "--hard", self.base)  # disposable fixture only
        path.unlink()
        head = commit(self.source, "unapproved deletion")
        with self.assertRaisesRegex(Rejected, "missing or deleted"):
            promote(self.source, self.receiver, replace(approval, head=head))
        self.assert_untouched()

    def test_dirty_receiver_and_stale_receiver_are_rejected(self):
        approval = self.candidate()
        (self.receiver / "oracle.txt").write_bytes(b"local dirty edit\n")
        with self.assertRaisesRegex(Rejected, "receiver not clean"):
            promote(self.source, self.receiver, approval)
        self.assertEqual(b"local dirty edit\n", (self.receiver / "oracle.txt").read_bytes())
        commit(self.receiver, "receiver changed")
        with self.assertRaisesRegex(Rejected, "stale receiver"):
            promote(self.source, self.receiver, approval)
        self.assertEqual(BASE["lesson.txt"], (self.receiver / "lesson.txt").read_bytes())


if __name__ == "__main__":
    unittest.main()
