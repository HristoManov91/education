import unittest
from ci_gate import evaluate

COMMIT = "a" * 40
DIGEST = "sha256:" + "b" * 64

def reports():
    return [dict(kind=kind, subject=subject, status="PASS") for kind, subject in
            [("sast", COMMIT), ("secret_scan", COMMIT), ("sca", DIGEST),
             ("image_scan", DIGEST), ("signature", DIGEST)]]

class GateTest(unittest.TestCase):
    def test_complete_matching_evidence(self):
        self.assertTrue(evaluate(COMMIT, DIGEST, reports()))

    def test_missing_check(self):
        self.assertFalse(evaluate(COMMIT, DIGEST, reports()[:-1]))

    def test_scanner_error_and_failure(self):
        for status in ("ERROR", "FAIL", "SKIPPED", None):
            r = reports()
            r[0]["status"] = status
            self.assertFalse(evaluate(COMMIT, DIGEST, r))

    def test_wrong_artifact(self):
        r = reports()
        r[-1]["subject"] = "sha256:" + "c" * 64
        self.assertFalse(evaluate(COMMIT, DIGEST, r))

    def test_wrong_commit(self):
        r = reports()
        r[0]["subject"] = "d" * 40
        self.assertFalse(evaluate(COMMIT, DIGEST, r))

    def test_duplicate_even_if_pass(self):
        r = reports()
        self.assertFalse(evaluate(COMMIT, DIGEST, r + [r[0]]))

    def test_malformed_subject_or_report(self):
        self.assertFalse(evaluate(COMMIT, "latest", reports()))
        self.assertFalse(evaluate(COMMIT, DIGEST, [None]))
        self.assertFalse(evaluate(COMMIT, DIGEST, [{"kind": []}]))

    def test_unrecognized_check_does_not_substitute(self):
        r = reports()
        r[0]["kind"] = "other"
        self.assertFalse(evaluate(COMMIT, DIGEST, r))
