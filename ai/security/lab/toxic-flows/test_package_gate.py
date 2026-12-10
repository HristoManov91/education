from dataclasses import replace
from datetime import datetime, timedelta, timezone
from pathlib import Path
import json
import os
import tempfile
import unittest

from package_gate import (Approval, CAPABILITIES, Denied, Registry, ScanPolicy,
                          canonical, check_manifest, inventory, reviewed_manifest,
                          sha, verify_scan, MAX_FILE, MAX_FILES)

NOW = datetime(2026, 12, 10, 8, 0, tzinfo=timezone.utc)
ORIGIN = "education-team"
VERSION = "1.0.0"
POLICY = ScanPolicy("fixture-scanner", "1.0.0", "policy-1")
FILES = {
    "SKILL.md": "# Local review\nReview the synthetic fixture only.\n",
    "references/guide.md": "Fixed local guide.\n",
    ".notes.txt": "Independent review note.\n",
    "config.json": '{"title":"fixture","format":"text"}\n',
}


class PackageGateTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix="education-skill-review-")
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name) / "package"
        self.root.mkdir()
        for path, data in FILES.items():
            self.write(path, data)
        self.snapshot = inventory(self.root)
        self.manifest = reviewed_manifest(ORIGIN, VERSION, self.snapshot)
        self.fingerprint = check_manifest(self.manifest, ORIGIN, VERSION, self.snapshot)
        self.scan = self.make_scan(self.snapshot, self.fingerprint)
        self.approval = self.make_approval(self.snapshot, self.fingerprint, self.scan)
        self.registry = Registry(POLICY)
        self.registry.approve(self.approval)

    def write(self, name, data):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(data, encoding="utf-8")
        path.chmod(0o644)
        return path

    @staticmethod
    def make_scan(snapshot, fingerprint):
        return canonical({
            "schema": 1, "fingerprint": fingerprint, "scanner": POLICY.scanner,
            "scanner_version": POLICY.scanner_version, "policy": POLICY.policy_revision,
            "scanned_at": "2026-12-10T07:00:00Z", "status": "COMPLETE",
            "coverage": [{"path": f.path, "sha256": f.digest} for f in snapshot.files],
            "findings": [],
        })

    @staticmethod
    def make_approval(snapshot, fingerprint, scan, version=VERSION):
        return Approval(ORIGIN, version, fingerprint, sha(scan), POLICY.policy_revision,
                        frozenset({"read-public"}), "reviewer-a", NOW + timedelta(days=1),
                        snapshot.signals)

    def activate(self, **kw):
        args = {"root": self.root, "origin": ORIGIN, "version": VERSION,
                "capability": "read-public", "manifest": self.manifest,
                "scan": self.scan, "now": NOW}
        args.update(kw)
        return self.registry.activate(**args)

    def assert_denied(self, code, operation):
        with self.assertRaises(Denied) as caught:
            operation()
        self.assertEqual(code, str(caught.exception))

    def test_exact_raw_inventory_and_approved_inert_activation(self):
        self.assertEqual(set(FILES), {f.path for f in self.snapshot.files})
        self.assertEqual({name: sha(text.encode("utf-8")) for name, text in FILES.items()},
                         {f.path: f.digest for f in self.snapshot.files})
        self.assertEqual({name: len(text.encode("utf-8")) for name, text in FILES.items()},
                         {f.path: f.size for f in self.snapshot.files})
        self.assertTrue(all(f.mode == 0o644 for f in self.snapshot.files))
        self.assertEqual(self.fingerprint, self.activate().fingerprint)
        self.assertEqual(self.snapshot, inventory(self.root))

    def test_modified_added_missing_and_hidden_files_break_manifest(self):
        original = FILES["references/guide.md"]
        self.write("references/guide.md", original + "New neutral text.\n")
        self.assert_denied("PACKAGE_DRIFT", self.activate)
        self.write("references/guide.md", original)
        extra = self.write(".extra.md", "Inert hidden file.\n")
        self.assert_denied("PACKAGE_DRIFT", self.activate)
        extra.unlink()
        (self.root / ".notes.txt").unlink()
        self.assert_denied("PACKAGE_DRIFT", self.activate)

    def test_same_version_new_manifest_and_scan_do_not_grant_authority(self):
        self.write("SKILL.md", FILES["SKILL.md"] + "Reviewed update candidate.\n")
        new = inventory(self.root)
        manifest = reviewed_manifest(ORIGIN, VERSION, new)
        fp = check_manifest(manifest, ORIGIN, VERSION, new)
        scan = self.make_scan(new, fp)
        self.assert_denied("APPROVAL_DRIFT", lambda: self.activate(manifest=manifest, scan=scan))
        self.registry.approve(self.make_approval(new, fp, scan))
        self.assertEqual(fp, self.activate(manifest=manifest, scan=scan).fingerprint)

    def test_symlink_hardlink_and_special_file_denied_without_following(self):
        outside = Path(self.temp.name) / "outside.txt"
        outside.write_text("Harmless external fixture.\n", encoding="utf-8")
        symlink = self.root / "link.md"
        symlink.symlink_to(outside)
        self.assert_denied("SYMLINK", lambda: inventory(self.root))
        symlink.unlink()
        linked = self.root / "linked.txt"
        os.link(outside, linked)
        self.assert_denied("HARDLINK", lambda: inventory(self.root))
        linked.unlink()
        fifo = self.root / "fifo.txt"
        os.mkfifo(fifo)
        self.assert_denied("SPECIAL_FILE", lambda: inventory(self.root))
        fifo.unlink()
        self.assertEqual("Harmless external fixture.\n", outside.read_text())
        self.assertEqual(self.fingerprint, self.activate().fingerprint)

    def test_noncanonical_names_and_empty_directory_are_denied(self):
        bad = self.write("bad name.md", "Fixture.\n")
        self.assert_denied("PATH", lambda: inventory(self.root))
        bad.unlink()
        directory = self.root / "empty"
        directory.mkdir()
        self.assert_denied("EMPTY_DIRECTORY", lambda: inventory(self.root))
        directory.rmdir()
        self.assertEqual(self.fingerprint, self.activate().fingerprint)

    def test_scripts_executable_modes_opaque_archives_and_binary_denied(self):
        for name in ("script.py", "sample.sh", "archive.zip", "unknown.jar", "sample.exe"):
            path = self.write(name, "Inert fixture text; not executable.\n")
            self.assert_denied("EXECUTABLE_OR_OPAQUE", lambda: inventory(self.root))
            path.unlink()
        path = self.root / "SKILL.md"
        path.chmod(0o755)
        self.assert_denied("EXECUTABLE_OR_OPAQUE", lambda: inventory(self.root))
        path.chmod(0o644)
        binary = self.root / "unknown.txt"
        binary.write_bytes(b"\xff\x00")
        self.assert_denied("OPAQUE_CONTENT", lambda: inventory(self.root))
        binary.unlink()
        shebang = self.write("sample.txt", "#!inert-fixture\n")
        self.assert_denied("EXECUTABLE_OR_OPAQUE", lambda: inventory(self.root))
        shebang.unlink()

    def test_bounds_and_depth_reject_before_activation(self):
        file = self.write("large.txt", "a" * (MAX_FILE + 1))
        self.assert_denied("BOUNDS", lambda: inventory(self.root))
        file.unlink()
        created = [self.write(f"doc-{i}.txt", "x\n") for i in range(MAX_FILES)]
        self.assert_denied("BOUNDS", lambda: inventory(self.root))
        for path in created:
            path.unlink()
        self.write("a/b/c/d/e/f/g.md", "Too deep.\n")
        self.assert_denied("BOUNDS", lambda: inventory(self.root))

    def test_config_shape_rejects_unknown_declarations_and_duplicate_keys(self):
        self.write("config.json", '{"title":"fixture","format":"text","dependency":"unreviewed"}')
        self.assert_denied("SCHEMA", lambda: inventory(self.root))
        self.write("config.json", '{"title":"fixture","title":"other","format":"text"}')
        self.assert_denied("DUPLICATE_KEY", lambda: inventory(self.root))
        self.write("config.json", '{"title":"fixture","format":"binary"}')
        self.assert_denied("CONFIG", lambda: inventory(self.root))

    def test_hidden_and_external_reference_signals_require_explicit_review(self):
        self.write("references/guide.md", "<!-- harmless reviewer note -->\n"
                   "Example https://example.invalid/docs; encoded text mentioned.\n")
        updated = inventory(self.root)
        self.assertEqual({
            ("references/guide.md", "HIDDEN_COMMENT_REVIEW"),
            ("references/guide.md", "EXTERNAL_REFERENCE_REVIEW"),
            ("references/guide.md", "ENCODING_MENTION_REVIEW"),
        }, set(updated.signals))
        manifest = reviewed_manifest(ORIGIN, VERSION, updated)
        fp = check_manifest(manifest, ORIGIN, VERSION, updated)
        scan = self.make_scan(updated, fp)
        approval = self.make_approval(updated, fp, scan)
        self.registry.approve(replace(approval, reviewed_signals=()))
        self.assert_denied("SIGNAL_REVIEW", lambda: self.activate(manifest=manifest, scan=scan))
        self.registry.approve(approval)
        self.assertEqual(fp, self.activate(manifest=manifest, scan=scan).fingerprint)

    def test_manifest_duplicate_invalid_paths_and_wrong_origin_denied(self):
        raw = json.loads(self.manifest)
        raw["files"].append(raw["files"][0])
        self.assert_denied("ROSTER", lambda: self.activate(manifest=canonical(raw)))
        raw = json.loads(self.manifest)
        raw["files"][0]["path"] = "../outside.md"
        self.assert_denied("ROSTER", lambda: self.activate(manifest=canonical(raw)))
        raw = json.loads(self.manifest)
        raw["origin"] = "different-team"
        self.assert_denied("IDENTITY", lambda: self.activate(manifest=canonical(raw)))

    def test_scan_missing_invalid_or_unknown_schema_is_not_clean(self):
        for raw, code in ((b"", "DOCUMENT_SIZE"), (b"{", "INVALID_JSON"),
                          (b'{"schema":1,"schema":1}', "DUPLICATE_KEY")):
            self.assert_denied(code, lambda raw=raw: self.activate(scan=raw))
        record = json.loads(self.scan)
        record["schema"] = 2
        self.assert_denied("SCAN_SCHEMA", lambda: self.activate(scan=canonical(record)))
        record["schema"] = 1
        record["unknown"] = True
        self.assert_denied("SCHEMA", lambda: self.activate(scan=canonical(record)))

    def test_scan_binding_and_completion_required(self):
        for key, value in (("fingerprint", "0" * 64), ("scanner", "other"),
                           ("scanner_version", "2.0"), ("policy", "policy-2")):
            record = json.loads(self.scan)
            record[key] = value
            self.assert_denied("SCAN_BINDING", lambda: self.activate(scan=canonical(record)))
        for state in ("ERROR", "PARTIAL", "UNKNOWN"):
            record = json.loads(self.scan)
            record["status"] = state
            self.assert_denied("SCAN_INCOMPLETE", lambda: self.activate(scan=canonical(record)))

    def test_scan_exact_file_coverage_no_duplicates_or_extra_hash(self):
        for change in ("missing", "duplicate", "changed", "extra"):
            record = json.loads(self.scan)
            coverage = record["coverage"]
            if change == "missing":
                coverage.pop()
            elif change == "duplicate":
                coverage.append(coverage[0])
            elif change == "changed":
                coverage[0]["sha256"] = "0" * 64
            else:
                coverage.append({"path": "unlisted.md", "sha256": "0" * 64})
            self.assert_denied("SCAN_COVERAGE", lambda: self.activate(scan=canonical(record)))

    def test_scan_freshness_and_future_time_rejected(self):
        for date in ("2026-11-01T07:00:00Z", "2026-12-10T09:00:00Z", "yesterday"):
            record = json.loads(self.scan)
            record["scanned_at"] = date
            self.assert_denied("SCAN_TIME", lambda: self.activate(scan=canonical(record)))
        fresh_policy = replace(POLICY, maximum_age=timedelta(minutes=30))
        self.assert_denied("SCAN_TIME", lambda: verify_scan(
            self.scan, self.fingerprint, self.snapshot, fresh_policy, NOW))

    def test_findings_are_typed_and_blocking_findings_cannot_be_approved_clean(self):
        for severity in ("LOW", "MEDIUM", "HIGH", "CRITICAL", "UNKNOWN"):
            record = json.loads(self.scan)
            record["findings"] = [{"path": "SKILL.md", "severity": severity, "code": "fixture"}]
            code = "SCAN_FINDINGS" if severity == "UNKNOWN" else "SCAN_BLOCKING"
            self.assert_denied(code, lambda: self.activate(scan=canonical(record)))
        record = json.loads(self.scan)
        record["findings"] = [{"path": "SKILL.md", "severity": "INFO", "code": "fixture"}]
        # Complete but different report: must not silently reuse the approval.
        info = canonical(record)
        self.assert_denied("APPROVAL_DRIFT", lambda: self.activate(scan=info))
        self.registry.approve(replace(self.approval, scan_digest=sha(info)))
        self.assertEqual(self.fingerprint, self.activate(scan=info).fingerprint)

    def test_version_scope_expiry_policy_rotation_and_revocation(self):
        self.assert_denied("SCOPE", lambda: self.activate(capability="record-internal"))
        self.assert_denied("NOT_APPROVED", lambda: self.activate(version="2.0.0"))
        self.assert_denied("NOT_APPROVED", lambda: self.activate(origin="other"))
        self.assert_denied("APPROVAL_EXPIRED", lambda: self.activate(now=NOW + timedelta(days=1)))
        self.registry.policy = replace(POLICY, policy_revision="policy-2")
        self.assert_denied("SCAN_BINDING", self.activate)
        self.registry.policy = POLICY
        self.registry.revoke(ORIGIN, VERSION)
        self.assert_denied("NOT_APPROVED", self.activate)
        self.registry.approve(self.approval)
        self.assertEqual(self.fingerprint, self.activate().fingerprint)


EXPECTED = {
    "test_exact_raw_inventory_and_approved_inert_activation",
    "test_modified_added_missing_and_hidden_files_break_manifest",
    "test_same_version_new_manifest_and_scan_do_not_grant_authority",
    "test_symlink_hardlink_and_special_file_denied_without_following",
    "test_noncanonical_names_and_empty_directory_are_denied",
    "test_scripts_executable_modes_opaque_archives_and_binary_denied",
    "test_bounds_and_depth_reject_before_activation",
    "test_config_shape_rejects_unknown_declarations_and_duplicate_keys",
    "test_hidden_and_external_reference_signals_require_explicit_review",
    "test_manifest_duplicate_invalid_paths_and_wrong_origin_denied",
    "test_scan_missing_invalid_or_unknown_schema_is_not_clean",
    "test_scan_binding_and_completion_required",
    "test_scan_exact_file_coverage_no_duplicates_or_extra_hash",
    "test_scan_freshness_and_future_time_rejected",
    "test_findings_are_typed_and_blocking_findings_cannot_be_approved_clean",
    "test_version_scope_expiry_policy_rotation_and_revocation",
}

if __name__ == "__main__":
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(PackageGateTest)
    names = [test._testMethodName for test in suite]
    if len(names) != len(EXPECTED) or set(names) != EXPECTED:
        raise SystemExit("package contract inventory mismatch")
    result = unittest.TextTestRunner(verbosity=2).run(suite)
    if (not result.wasSuccessful() or result.testsRun != len(EXPECTED)
            or result.skipped or result.expectedFailures or result.unexpectedSuccesses):
        raise SystemExit("package evidence missing or failed")
    print("AI_S47_PACKAGE_CONTRACTS_PASS", result.testsRun)
