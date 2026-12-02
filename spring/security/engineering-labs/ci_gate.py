"""Small synthetic release evidence policy, NOT a vulnerability scanner or attestation verifier."""
import re

REQUIRED = {"sast": "commit", "secret_scan": "commit", "sca": "digest",
            "image_scan": "digest", "signature": "digest"}

def evaluate(commit, digest, reports):
    if not isinstance(commit, str) or not re.fullmatch(r"[a-f0-9]{40}", commit):
        return False
    if not isinstance(digest, str) or not re.fullmatch(r"sha256:[a-f0-9]{64}", digest):
        return False
    if not isinstance(reports, list):
        return False
    seen = set()
    for report in reports:
        if not isinstance(report, dict):
            return False
        kind = report.get("kind")
        if not isinstance(kind, str) or kind not in REQUIRED or kind in seen:
            return False
        seen.add(kind)
        expected = commit if REQUIRED[kind] == "commit" else digest
        if report.get("subject") != expected or report.get("status") != "PASS":
            return False
    return seen == set(REQUIRED)
