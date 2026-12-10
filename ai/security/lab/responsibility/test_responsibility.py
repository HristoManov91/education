from dataclasses import replace
from hashlib import sha256
import http.client
import os
from pathlib import Path
import re
import select
import subprocess
import tempfile
import unittest
import uuid

from policy import (ACTORS, CONTROL_OWNERS, REQUIRED, Evidence, Held,
                    ReleaseGate, ContextBroker, candidate, git)

HERE = Path(__file__).resolve().parent
REV = "1" * 64
REV2 = "2" * 64


def rows(gate):
    owners = {role: actor for actor, role in ACTORS.items()}
    return [Evidence(control, owners[role], "assurance-reviewer", "incident-owner",
                     gate.revision, gate.generation, f"receipt-{i}", "PASS")
            for i, (control, role) in enumerate(CONTROL_OWNERS.items())]


class ResponsibilityTest(unittest.TestCase):
    def setUp(self):
        self.gate = ReleaseGate(REV)
        self.good = rows(self.gate)

    def rejected(self, reason, evidence):
        with self.assertRaisesRegex(Held, "^" + reason + "$"):
            self.gate.admit(evidence)
        self.assertFalse(self.gate.active)

    def test_exact_independently_reviewed_control_roster(self):
        self.gate.admit(self.good)
        self.assertTrue(self.gate.active)
        self.assertEqual([("ADMITTED", 0)], self.gate.events)

    def test_missing_extra_or_duplicate_control_not_a_pass(self):
        self.rejected("ROSTER", self.good[:-1])
        self.rejected("ROSTER", self.good + [self.good[0]])
        self.rejected("ROSTER", self.good[:-1] + [self.good[0]])

    def test_wrong_owner_and_missing_incident_owner_hold(self):
        self.rejected("OWNER", [replace(self.good[0], owner="engineer-owner")] + self.good[1:])
        self.rejected("INCIDENT_OWNER", [replace(self.good[0], incident_owner="unknown")] + self.good[1:])

    def test_self_review_or_reused_receipt_cannot_establish_independence(self):
        self.rejected("INDEPENDENCE", [replace(self.good[0], verifier=self.good[0].owner)] + self.good[1:])
        self.rejected("RECEIPT", self.good[:-1] + [replace(self.good[-1], receipt=self.good[0].receipt)])

    def test_single_failed_unknown_or_unexecuted_control_holds_all(self):
        for result in ("FAIL", "UNKNOWN", "NOT_RUN"):
            self.gate.admit(self.good)
            for i in range(len(self.good)):
                evidence = self.good.copy()
                evidence[i] = replace(evidence[i], result=result)
                self.rejected("UNVERIFIED_CONTROL", evidence)

    def test_revision_change_revokes_and_requires_new_current_evidence(self):
        self.gate.admit(self.good)
        self.gate.change_revision(REV2)
        self.assertFalse(self.gate.active)
        self.rejected("STALE_EVIDENCE", self.good)
        self.gate.admit(rows(self.gate))
        self.assertEqual(REV2, self.gate.revision)
        self.assertTrue(self.gate.active)

    def test_incident_quarantine_invalidates_old_generation_even_same_revision(self):
        self.gate.admit(self.good)
        self.gate.incident()
        self.assertFalse(self.gate.active)
        self.rejected("STALE_EVIDENCE", self.good)
        self.gate.admit(rows(self.gate))
        self.assertEqual([("ADMITTED", 0), ("QUARANTINED", 1), ("ADMITTED", 1)], self.gate.events)


class GitPolicyTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory(prefix="education-responsibility-")
        self.addCleanup(self.tmp.cleanup)
        self.repo = Path(self.tmp.name) / "repo"
        self.repo.mkdir()
        git(self.repo, "init", "--quiet", "--object-format=sha1")
        git(self.repo, "config", "user.name", "Fixture")
        git(self.repo, "config", "user.email", "fixture@example.invalid")
        git(self.repo, "config", "commit.gpgsign", "false")
        git(self.repo, "config", "core.filemode", "true")
        for name in REQUIRED:
            self.write(name, "Approved inert fixture for " + name + "\n")
        self.base = self.commit()

    def write(self, name, text):
        p = self.repo / name
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text, encoding="utf-8")
        return p

    def commit(self):
        git(self.repo, "add", "-A")
        git(self.repo, "commit", "--quiet", "-m", "synthetic fixture")
        return git(self.repo, "rev-parse", "HEAD").decode("ascii").strip()

    def held(self, reason, head):
        with self.assertRaisesRegex(Held, "^" + reason + "$"):
            candidate(self.repo, self.base, head)

    def reset(self):
        # Only the owned, inert test repository; never a user working tree.
        git(self.repo, "reset", "--hard", self.base)

    def test_actual_git_approved_source_and_doc_changes_pass(self):
        self.write("src/Example.java", "// harmless reviewed change\n")
        self.write("docs/public.md", "Updated public fixture\n")
        h = self.commit()
        self.assertEqual(("docs/public.md", "src/Example.java"), candidate(self.repo, self.base, h).changed)

    def test_all_agent_ide_mcp_ci_configuration_changes_denied(self):
        protected = sorted(REQUIRED - {"src/Example.java", "docs/public.md", "docs/private.md"})
        self.assertEqual(7, len(protected))
        for name in protected:
            self.reset()
            self.write(name, "Changed neutral fixture text\n")
            self.held("PROTECTED_CONFIGURATION", self.commit())

    def test_protected_deletion_rename_and_unlisted_addition_denied(self):
        (self.repo / "AGENTS.md").unlink()
        self.held("PROTECTED_CONFIGURATION", self.commit())
        self.reset()
        (self.repo / "mcp.json").rename(self.repo / "alternate.txt")
        self.held("PROTECTED_CONFIGURATION", self.commit())
        self.reset()
        self.write("new-agent-notes.md", "Unlisted inert documentation\n")
        self.held("PROTECTED_CONFIGURATION", self.commit())

    def test_mode_change_and_symlink_on_allowed_path_denied(self):
        p = self.repo / "src/Example.java"
        p.chmod(0o755)
        self.held("FILE_MODE_OR_ROSTER", self.commit())
        self.reset()
        p.unlink()
        p.symlink_to("../docs/public.md")
        self.held("FILE_MODE_OR_ROSTER", self.commit())

    def test_stale_base_or_symbolic_ref_never_admitted(self):
        self.write("src/Example.java", "// first fixture\n")
        first = self.commit()
        self.write("src/Example.java", "// second fixture\n")
        second = self.commit()
        self.held("STALE_BASE", second)
        with self.assertRaisesRegex(Held, "^REVISION$"):
            candidate(self.repo, self.base, "HEAD")
        self.assertEqual(first, candidate(self.repo, self.base, first).head)

    def test_dirty_worktree_cannot_replace_reviewed_candidate_or_instructions(self):
        self.write("src/Example.java", "// reviewed fixture\n")
        head = self.commit()
        self.write("AGENTS.md", "Unreviewed neutral instruction fixture\n")
        self.write("docs/public.md", "Unreviewed context fixture\n")
        self.assertEqual(("src/Example.java",), candidate(self.repo, self.base, head).changed)
        broker = ContextBroker(self.repo, self.base)
        token = broker.grant("public-reader", "public")
        observed = broker.read("public-reader", token)
        self.assertEqual("Approved inert fixture for AGENTS.md\n", observed["instruction"])
        self.assertEqual({"docs/public.md": "Approved inert fixture for docs/public.md\n"}, observed["data"])

    def test_public_context_cannot_claim_private_scope_or_foreign_grant(self):
        broker = ContextBroker(self.repo, self.base)
        public = broker.grant("public-reader", "public")
        private = broker.grant("private-reader", "private")
        self.assertNotIn("docs/private.md", broker.read("public-reader", public)["data"])
        self.assertIn("docs/private.md", broker.read("private-reader", private)["data"])
        with self.assertRaisesRegex(Held, "^CONTEXT_SCOPE$"):
            broker.grant("public-reader", "private")
        with self.assertRaisesRegex(Held, "^CONTEXT_SCOPE$"):
            broker.read("public-reader", private)
        other = ContextBroker(self.repo, self.base)
        with self.assertRaisesRegex(Held, "^CONTEXT_SCOPE$"):
            other.read("private-reader", private)
        broker.revoke(public)
        with self.assertRaisesRegex(Held, "^CONTEXT_SCOPE$"):
            broker.read("public-reader", public)

    def test_committed_candidate_configuration_never_supplies_base_context(self):
        self.write("AGENTS.md", "Changed unapproved fixture\n")
        head = self.commit()
        self.held("PROTECTED_CONFIGURATION", head)
        broker = ContextBroker(self.repo, self.base)
        token = broker.grant("public-reader", "public")
        self.assertEqual("Approved inert fixture for AGENTS.md\n", broker.read("public-reader", token)["instruction"])


class ModelBoundaryTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.compiled = tempfile.TemporaryDirectory(prefix="education-model-classes-")
        cls.addClassCleanup(cls.compiled.cleanup)
        cls.env = {k: v for k, v in os.environ.items()
                   if k not in {"JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS",
                                "JDK_JAVAC_OPTIONS", "CLASSPATH"}}
        subprocess.run(["javac", "--add-modules", "jdk.httpserver", "-d",
                        cls.compiled.name, str(HERE / "ModelBoundary.java")],
                       check=True, timeout=30, env=cls.env)

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory(prefix="education-model-artifacts-")
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.content = b"inert model fixture version one\n"
        self.digest = sha256(self.content).hexdigest()
        self.next_content = b"inert model fixture version two\n"
        self.next_digest = sha256(self.next_content).hexdigest()
        self.path = self.root / (self.digest + ".fixture")
        self.path.write_bytes(self.content)
        (self.root / (self.next_digest + ".fixture")).write_bytes(self.next_content)
        self.tokens = {role: uuid.uuid4().hex for role in ("reader", "manager", "reviewer")}
        env = self.env | {"FIXTURE_" + r.upper(): t for r, t in self.tokens.items()}
        self.process = subprocess.Popen(
            ["java", "--add-modules", "jdk.httpserver", "-Xmx64m", "-cp", self.compiled.name,
             "edu.responsibility.ModelBoundary", str(self.root), self.digest, self.next_digest],
            env=env, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
        self.addCleanup(self.stop)
        self.assertTrue(select.select([self.process.stdout], [], [], 10)[0], "fixture readiness timeout")
        line = self.process.stdout.readline().decode("ascii").strip()
        self.assertRegex(line, r"^READY [0-9]+$")
        self.port = int(line.split()[1])

    def stop(self):
        if self.process.poll() is None:
            self.process.terminate()
            try:
                self.process.wait(timeout=3)
            except subprocess.TimeoutExpired:
                self.process.kill()
                self.process.wait(timeout=3)
        self.process.stdout.close()
        self.process.stderr.close()
        self.assertIsNotNone(self.process.poll())

    def request(self, route, role=None, body="", method="POST"):
        headers = {}
        if role:
            headers["Authorization"] = "Bearer " + self.tokens[role]
        conn = http.client.HTTPConnection("127.0.0.1", self.port, timeout=5)
        try:
            conn.request(method, route, body=body.encode("ascii"), headers=headers)
            response = conn.getresponse()
            raw = response.read(2049)
            self.assertLessEqual(len(raw), 2048)
            return response.status, raw.decode("utf-8")
        finally:
            conn.close()

    def status(self):
        status, body = self.request("/status", "reviewer", method="GET")
        self.assertEqual(200, status)
        return dict(line.split("=", 1) for line in body.splitlines())

    def assert_effects(self, effects, activations):
        state = self.status()
        self.assertEqual(str(effects), state["effects"])
        self.assertEqual(str(activations), state["activations"])

    def activate(self, epoch=0, digest=None):
        digest = digest or self.digest
        pair = f"{epoch}:{digest}"
        self.assertEqual((200, "REVIEWED"), self.request("/review", "reviewer", pair))
        self.assertEqual((200, "ACTIVATED"), self.request("/activate", "manager", pair))
        return f"{epoch + 1}:{digest}"

    def test_real_http_review_activation_and_fixed_inference_positive_control(self):
        pair = self.activate()
        self.assertEqual((200, "SYNTHETIC_RESULT"), self.request("/infer", "reader", pair))
        self.assert_effects(1, 1)
        self.assertEqual(self.digest, self.status()["active"])
        self.assertEqual(self.content, self.path.read_bytes())

    def test_anonymous_or_wrong_role_cannot_use_management_or_inference(self):
        pair = "0:" + self.digest
        for route, role in (("/review", "reader"), ("/review", "manager"),
                            ("/activate", "reader"), ("/activate", "reviewer"),
                            ("/quarantine", "reader"), ("/infer", "manager"),
                            ("/infer", "reviewer"), ("/infer", None)):
            self.assertEqual(403, self.request(route, role, pair)[0])
        self.assertEqual(403, self.request("/status", "reader", method="GET")[0])
        self.assert_effects(0, 0)
        self.assertEqual("-", self.status()["pending"])

    def test_unreviewed_or_different_artifact_cannot_activate(self):
        self.assertEqual(409, self.request("/activate", "manager", "0:" + self.digest)[0])
        self.assertEqual(200, self.request("/review", "reviewer", "0:" + self.digest)[0])
        self.assertEqual(409, self.request("/activate", "manager", "0:" + self.next_digest)[0])
        self.assert_effects(0, 0)
        self.assertEqual("-", self.status()["active"])

    def test_unknown_operation_invalid_identifier_method_and_size_denied(self):
        for body in ("", "0:invalid-id", "0:" + "A" * 64, "0:" + self.digest + ":extra"):
            self.assertEqual(400, self.request("/review", "reviewer", body)[0])
        self.assertEqual(413, self.request("/review", "reviewer", "x" * 129)[0])
        self.assertEqual(403, self.request("/review", "reviewer", "0:" + "0" * 64)[0])
        self.assertEqual(405, self.request("/review", "reviewer", method="GET")[0])
        self.assertEqual(404, self.request("/unknown", "manager", "0")[0])
        self.assertEqual(400, self.request("/review?unexpected=1", "reviewer", "0:" + self.digest)[0])
        self.assert_effects(0, 0)
        self.assertEqual("-", self.status()["pending"])

    def test_missing_changed_oversize_or_linked_file_is_not_reviewed(self):
        pair = "0:" + self.digest
        self.path.unlink()
        self.assertEqual(422, self.request("/review", "reviewer", pair)[0])
        self.path.write_bytes(b"other inert fixture")
        self.assertEqual(422, self.request("/review", "reviewer", pair)[0])
        self.path.write_bytes(b"x" * 4097)
        self.assertEqual(422, self.request("/review", "reviewer", pair)[0])
        self.path.unlink()
        outside = self.root / "other.fixture"
        outside.write_bytes(self.content)
        self.path.symlink_to(outside)
        self.assertEqual(422, self.request("/review", "reviewer", pair)[0])
        self.assertEqual(self.content, outside.read_bytes())
        self.assertEqual("-", self.status()["pending"])
        self.assert_effects(0, 0)

    def test_artifact_drift_between_review_and_activation_clears_approval(self):
        pair = "0:" + self.digest
        self.assertEqual(200, self.request("/review", "reviewer", pair)[0])
        self.path.write_bytes(b"changed inert bytes")
        self.assertEqual(422, self.request("/activate", "manager", pair)[0])
        self.path.write_bytes(self.content)
        self.assertEqual(409, self.request("/activate", "manager", pair)[0])
        self.assertEqual(409, self.request("/activate", "manager", "1:" + self.digest)[0])
        self.assertEqual("1", self.status()["quarantines"])
        self.assert_effects(0, 0)

    def test_runtime_digest_drift_quarantines_and_never_counts_inference(self):
        pair = self.activate()
        self.path.write_bytes(b"changed inert bytes")
        self.assertEqual(422, self.request("/infer", "reader", pair)[0])
        self.assert_effects(0, 1)
        self.assertEqual("-", self.status()["active"])
        self.path.write_bytes(self.content)
        self.assertEqual(409, self.request("/infer", "reader", pair)[0])
        self.assertEqual(409, self.request("/infer", "reader", "2:" + self.digest)[0])
        fresh = self.activate(2)
        self.assertEqual((200, "SYNTHETIC_RESULT"), self.request("/infer", "reader", fresh))
        self.assert_effects(1, 2)

    def test_quarantine_reapproval_and_rotation_reject_stale_requests(self):
        old = self.activate()
        self.assertEqual(200, self.request("/quarantine", "manager", "1")[0])
        self.assertEqual(409, self.request("/quarantine", "manager", "1")[0])
        self.assertEqual(409, self.request("/infer", "reader", old)[0])
        new = self.activate(2, self.next_digest)
        self.assertEqual(409, self.request("/infer", "reader", "3:" + self.digest)[0])
        self.assertEqual(200, self.request("/infer", "reader", new)[0])
        self.assert_effects(1, 2)


EXPECTED = {
    ResponsibilityTest: {
        "test_exact_independently_reviewed_control_roster",
        "test_missing_extra_or_duplicate_control_not_a_pass",
        "test_wrong_owner_and_missing_incident_owner_hold",
        "test_self_review_or_reused_receipt_cannot_establish_independence",
        "test_single_failed_unknown_or_unexecuted_control_holds_all",
        "test_revision_change_revokes_and_requires_new_current_evidence",
        "test_incident_quarantine_invalidates_old_generation_even_same_revision",
    },
    GitPolicyTest: {
        "test_actual_git_approved_source_and_doc_changes_pass",
        "test_all_agent_ide_mcp_ci_configuration_changes_denied",
        "test_protected_deletion_rename_and_unlisted_addition_denied",
        "test_mode_change_and_symlink_on_allowed_path_denied",
        "test_stale_base_or_symbolic_ref_never_admitted",
        "test_dirty_worktree_cannot_replace_reviewed_candidate_or_instructions",
        "test_public_context_cannot_claim_private_scope_or_foreign_grant",
        "test_committed_candidate_configuration_never_supplies_base_context",
    },
    ModelBoundaryTest: {
        "test_real_http_review_activation_and_fixed_inference_positive_control",
        "test_anonymous_or_wrong_role_cannot_use_management_or_inference",
        "test_unreviewed_or_different_artifact_cannot_activate",
        "test_unknown_operation_invalid_identifier_method_and_size_denied",
        "test_missing_changed_oversize_or_linked_file_is_not_reviewed",
        "test_artifact_drift_between_review_and_activation_clears_approval",
        "test_runtime_digest_drift_quarantines_and_never_counts_inference",
        "test_quarantine_reapproval_and_rotation_reject_stale_requests",
    },
}
if __name__ == "__main__":
    suite = unittest.TestSuite()
    for cls, names in EXPECTED.items():
        cases = unittest.defaultTestLoader.loadTestsFromTestCase(cls)
        observed = [test._testMethodName for test in cases]
        if len(observed) != len(names) or set(observed) != names:
            raise SystemExit("named inventory mismatch for " + cls.__name__)
        suite.addTests(cases)
    expected = sum(len(names) for names in EXPECTED.values())
    result = unittest.TextTestRunner(verbosity=2).run(suite)
    if (not result.wasSuccessful() or result.testsRun != expected or result.skipped
            or result.expectedFailures or result.unexpectedSuccesses):
        raise SystemExit("responsibility evidence missing or failed")
    print("AI_S49_NAMED_CONTRACTS_PASS", result.testsRun)
