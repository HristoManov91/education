"""Regression tests for the pinned SPIRE CLI record boundary; no real secrets."""
import base64
import json
import unittest

from spire_probe import AUD, SUBJECT, TRUST, extract_jwt


def segment(value):
    return base64.urlsafe_b64encode(json.dumps(value).encode()).decode().rstrip("=")


def fixture_token(subject=SUBJECT):
    # Structurally compact but deliberately not a valid signature. Only parser tests.
    return segment({"alg": "RS256", "kid": "fixture"}) + "." + segment(
        {"sub": subject, "aud": [AUD], "exp": 9999999999}) + ".c2ln"


def output(token, subject=SUBJECT):
    # Matches printPrettyResult in pinned cmd/spire-agent/cli/api/fetch_jwt.go.
    return (f"token({subject}):\n\t{token}\n"
            f"hint({subject}):\n\tfixture\n"
            f"bundle(spiffe://{TRUST}):\n\t{{\"keys\":[]}}\n")


class SpireParserTest(unittest.TestCase):
    def test_domain_in_record_header_is_not_a_jwt(self):
        token = fixture_token()
        actual, claims = extract_jwt(output(token), SUBJECT)
        self.assertEqual(token, actual)
        self.assertEqual(SUBJECT, claims["sub"])
        self.assertEqual([AUD], claims["aud"])

    def test_missing_record_or_duplicate_record_is_not_success(self):
        for body in ("bundle(spiffe://" + TRUST + "):\n\t{}\n",
                     output(fixture_token()) * 2):
            with self.subTest(case=body[:6]), self.assertRaises(RuntimeError):
                extract_jwt(body, SUBJECT)

    def test_wrong_record_and_wrong_claim_subject_rejected(self):
        other = SUBJECT + "/other"
        for body in (output(fixture_token(), other),
                     output(fixture_token(other), SUBJECT)):
            with self.assertRaises(RuntimeError):
                extract_jwt(body, SUBJECT)

    def test_malformed_compact_or_non_json_segments_rejected(self):
        for token in ("", "a.b", TRUST, "a.b.c", "eyJ9.e30.c2ln"):
            with self.subTest(case=token), self.assertRaises(RuntimeError):
                extract_jwt(output(token), SUBJECT)


if __name__ == "__main__":
    unittest.main()
