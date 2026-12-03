import copy
from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET

from verify_test_inventory import EvidenceError, preserve_baseline, verify


class InventoryTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.report = self.root / "target/surefire-reports/TEST-example.ContractTest.xml"
        self.report.parent.mkdir(parents=True)
        self.suite = {"report": str(self.report.relative_to(self.root)),
                      "class": "example.ContractTest", "required": ["alpha", "beta"],
                      "allowAdditional": False}
        self.manifest = {"version": 1, "suites": [self.suite]}

    def write(self, names=("alpha", "beta"), **attrs):
        tree = ET.Element("testsuite", {"name": self.suite["class"],
                          "tests": str(len(names)), "errors": "0", "failures": "0", "skipped": "0"} | attrs)
        for name in names:
            ET.SubElement(tree, "testcase", classname=self.suite["class"], name=name)
        self.save(tree)
        return tree

    def save(self, tree):
        ET.ElementTree(tree).write(self.report, encoding="utf-8")

    def reject(self, reason):
        with self.assertRaisesRegex(EvidenceError, reason):
            verify(self.root, self.manifest)

    def test_exact_inventory(self):
        self.write()
        self.assertEqual(2, verify(self.root, self.manifest))

    def test_replacement_same_count(self):
        self.write(("alpha", "gamma"))
        self.reject("missing tests")

    def test_additional_allowed(self):
        self.write(("alpha", "beta", "gamma"))
        self.suite["allowAdditional"] = True
        self.assertEqual(3, verify(self.root, self.manifest))

    def test_additional_disallowed(self):
        self.write(("alpha", "beta", "gamma"))
        self.reject("unexpected tests")

    def test_missing_report(self):
        with self.assertRaises(FileNotFoundError):
            verify(self.root, self.manifest)

    def test_duplicate(self):
        self.write(("alpha", "alpha"))
        self.reject("duplicate testcase")

    def test_empty_or_wrong_count(self):
        self.write((), tests="0")
        self.reject("count mismatch")
        self.write(("alpha",), tests="2")
        self.reject("count mismatch")

    def test_wrong_suite_or_class(self):
        self.write(name="example.Other")
        self.reject("wrong suite")
        tree = self.write()
        tree[0].set("classname", "example.Other")
        self.save(tree)
        self.reject("invalid test identity")

    def test_nonzero_or_missing_counters(self):
        for attr in ("errors", "failures", "skipped"):
            self.write(**{attr: "1"})
            self.reject(attr)
            tree = self.write()
            del tree.attrib[attr]
            self.save(tree)
            self.reject(attr)

    def test_hidden_failed_skipped_or_flaky_case(self):
        for tag in ("failure", "error", "skipped", "flakyFailure", "rerunError"):
            tree = self.write()
            ET.SubElement(tree[1], tag)
            self.save(tree)
            self.reject("status")

    def test_bad_xml(self):
        self.report.write_text("<testsuite")
        with self.assertRaises(ET.ParseError):
            verify(self.root, self.manifest)

    def test_dtd_is_forbidden(self):
        self.report.write_text('<!DOCTYPE testsuite><testsuite/>')
        self.reject("DTD")

    def test_empty_or_duplicate_manifest(self):
        self.manifest["suites"] = []
        self.reject("No required suites")
        self.manifest["suites"] = [self.suite, self.suite]
        self.reject("Duplicate report")

    def test_path_escape(self):
        self.suite["report"] = "../outside.xml"
        self.reject("Invalid report path")

    def test_baseline_requires_old_test_names_and_reports(self):
        old = copy.deepcopy(self.manifest)
        self.suite["required"] = ["alpha", "gamma"]
        with self.assertRaisesRegex(EvidenceError, "Removed required test"):
            preserve_baseline(old, self.manifest)
        self.suite["required"] = ["alpha", "beta"]
        self.suite["allowAdditional"] = True
        with self.assertRaisesRegex(EvidenceError, "Relaxed"):
            preserve_baseline(old, self.manifest)
        self.suite["allowAdditional"] = False
        self.suite["report"] = "other.xml"
        with self.assertRaisesRegex(EvidenceError, "Removed required report"):
            preserve_baseline(old, self.manifest)

    def test_baseline_accepts_new_required_method(self):
        old = copy.deepcopy(self.manifest)
        self.suite["required"].append("gamma")
        preserve_baseline(old, self.manifest)

    def test_failsafe_uses_same_contract(self):
        self.suite["report"] = "target/failsafe-reports/TEST-example.ContractTest.xml"
        self.report = self.root / self.suite["report"]
        self.report.parent.mkdir(parents=True)
        self.write()
        self.assertEqual(2, verify(self.root, self.manifest))


if __name__ == "__main__":
    unittest.main()
