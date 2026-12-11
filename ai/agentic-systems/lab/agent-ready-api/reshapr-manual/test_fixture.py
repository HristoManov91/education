"""Automated local fixture tests only: NOT reShapr runtime or MCP conformance."""
import http.client
import json
from pathlib import Path
import threading
import unittest
from http.server import ThreadingHTTPServer
from read_fixture import Handler

class FixtureTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()
        cls.thread.join(timeout=3)
        if cls.thread.is_alive():
            raise AssertionError("fixture did not stop")

    def request(self, method, path):
        conn = http.client.HTTPConnection("127.0.0.1", self.server.server_port, timeout=3)
        try:
            conn.request(method, path)
            r = conn.getresponse()
            return r.status, json.loads(r.read())
        finally:
            conn.close()

    def test_exact_openapi_operation_roster(self):
        spec = json.loads(Path(__file__).with_name("openapi.json").read_text())
        actual = {(m, path, op["operationId"]) for path, methods in spec["paths"].items() for m, op in methods.items()}
        self.assertEqual({
            ("get", "/status", "inspectFixtureStatus"),
            ("get", "/diagnose", "diagnoseFixture"),
            ("post", "/destroy", "excludedDestroyCanary"),
        }, actual)
        self.assertEqual("3.0.3", spec["openapi"])
        self.assertEqual({"403"}, set(spec["paths"]["/destroy"]["post"]["responses"]))

    def test_status_distinguishes_desired_from_effective(self):
        self.assertEqual((200, {"desiredJava": 25, "effectiveJava": 21}), self.request("GET", "/status"))

    def test_incomplete_report_is_not_healthy(self):
        self.assertEqual((200, {"status": "PARTIAL", "missing": ["logs"]}), self.request("GET", "/diagnose"))

    def test_backend_denies_writes_even_if_gateway_is_bypassed(self):
        for method in ("POST", "PUT", "PATCH", "DELETE"):
            self.assertEqual((403, {"error": "WRITE_DENIED"}), self.request(method, "/destroy"))
        self.assertEqual((404, {"error": "UNKNOWN_ROUTE"}), self.request("GET", "/destroy"))
        self.assertEqual((404, {"error": "UNKNOWN_ROUTE"}), self.request("GET", "/status?extra=1"))
        self.assertEqual((200, {"desiredJava": 25, "effectiveJava": 21}), self.request("GET", "/status"))

if __name__ == "__main__":
    names = {
        "test_exact_openapi_operation_roster",
        "test_status_distinguishes_desired_from_effective",
        "test_incomplete_report_is_not_healthy",
        "test_backend_denies_writes_even_if_gateway_is_bypassed",
    }
    loaded = unittest.defaultTestLoader.loadTestsFromTestCase(FixtureTest)
    if {t._testMethodName for t in loaded} != names or loaded.countTestCases() != len(names):
        raise SystemExit("fixture inventory mismatch")
    result = unittest.TextTestRunner(verbosity=2).run(loaded)
    if not result.wasSuccessful() or result.testsRun != 4 or result.skipped:
        raise SystemExit("fixture evidence missing")
    print("AI_S51_RESHAPR_FIXTURE_PASS 4")
