import unittest

from sidecar import Denied, Manager, request


def event(id="evt-1", kind="note", text="fixed fixture"):
    return {"id": id, "type": kind, "text": text}


class SidecarTest(unittest.TestCase):
    def test_real_child_ready_and_owned_cleanup(self):
        with Manager() as manager:
            proc = manager.proc
            directory = manager.temp.name
            self.assertIsNone(proc.poll())
            status, health = request(manager.origin, "/health")
            self.assertEqual(200, status)
            self.assertEqual({"ready": True, "generation": manager.generation}, health)
        self.assertIsNotNone(proc.poll())
        from pathlib import Path
        self.assertFalse(Path(directory).exists())
        self.assertFalse(manager.tokens)

    def test_actual_bidirectional_http_messages_and_session_isolation(self):
        with Manager() as manager:
            self.assertEqual(201, manager.messages("alpha", "ui", event())[0])
            self.assertEqual(201, manager.messages("alpha", "agent", event(kind="diagnostic"))[0])
            self.assertEqual("note", manager.messages("alpha", "agent")[1]["messages"][0]["type"])
            self.assertEqual("diagnostic", manager.messages("alpha", "ui")[1]["messages"][0]["type"])
            self.assertEqual([], manager.messages("beta", "ui")[1]["messages"])
            self.assertEqual([], manager.messages("beta", "agent")[1]["messages"])

    def test_session_role_and_origin_are_independent_authorization_checks(self):
        with Manager() as manager:
            token = manager.tokens["alpha"]["ui"]
            for session, role, supplied in (("beta", "ui", token), ("alpha", "agent", token),
                                             ("alpha", "ui", "wrong"), ("alpha", "ui", None)):
                self.assertEqual(403, manager.messages(session, role, token=supplied)[0])
            self.assertEqual(403, manager.messages("alpha", "ui", event(),
                                                  browser_origin="http://example.invalid")[0])
            self.assertEqual(403, manager.messages("alpha", "ui", event(), browser_origin=None)[0])
            self.assertEqual(403, manager.messages("alpha", "agent", event(kind="diagnostic"),
                                                  browser_origin=manager.origin)[0])
            self.assertEqual([], manager.messages("alpha", "agent")[1]["messages"])
            self.assertEqual(201, manager.messages("alpha", "ui", event())[0])

    def test_exact_payload_and_bounded_body_have_no_effect(self):
        with Manager() as manager:
            for bad in ({"id": "evt", "text": "fixture"}, {**event(), "extra": True},
                        event(text=""), event(text="x" * 1001),
                        b'{"id":"one","id":"two","type":"note","text":"fixture"}'):
                self.assertEqual(400, manager.messages("alpha", "ui", bad)[0])
            self.assertEqual(403, manager.messages("alpha", "ui", event(kind="diagnostic"))[0])
            self.assertEqual(413, manager.messages("alpha", "ui", b"x" * 4097)[0])
            self.assertEqual([], manager.messages("alpha", "agent")[1]["messages"])

    def test_duplicate_retry_conflict_and_queue_limit_are_observed(self):
        with Manager() as manager:
            self.assertEqual((201, {"sequence": 1, "duplicate": False}),
                             manager.messages("alpha", "ui", event()))
            self.assertEqual((200, {"sequence": 1, "duplicate": True}),
                             manager.messages("alpha", "ui", event()))
            self.assertEqual(409, manager.messages("alpha", "ui", event(text="changed"))[0])
            for i in range(2, 5):
                self.assertEqual(201, manager.messages("alpha", "ui", event(id=f"evt-{i}"))[0])
            self.assertEqual(429, manager.messages("alpha", "ui", event(id="evt-5"))[0])
            messages = manager.messages("alpha", "agent")[1]["messages"]
            self.assertEqual([1, 2, 3, 4], [m["sequence"] for m in messages])
            self.assertEqual("fixed fixture", messages[0]["text"])
            self.assertEqual(201, manager.messages("beta", "ui", event())[0])

    def test_concurrent_retries_are_idempotent_within_one_session(self):
        from concurrent.futures import ThreadPoolExecutor
        with Manager() as manager:
            with ThreadPoolExecutor(max_workers=8) as pool:
                results = list(pool.map(lambda _: manager.messages("alpha", "ui", event()), range(8)))
            self.assertEqual(1, sum(status == 201 for status, _ in results))
            self.assertEqual(7, sum(status == 200 and result["duplicate"] for status, result in results))
            self.assertEqual([1], [m["sequence"] for m in manager.messages("alpha", "agent")[1]["messages"]])

    def test_client_rejects_noncanonical_origin_before_network(self):
        for origin in ("http://127.0.0.1:123@fixture.invalid", "http://127.0.0.1:123/path",
                       "http://127.0.0.1:99999", "http://localhost:123"):
            with self.assertRaisesRegex(Denied, "fixed local"):
                request(origin, "/health")

    def test_crash_recovery_reissues_grants_and_does_not_replay_messages(self):
        with Manager() as manager:
            old_proc, old_generation = manager.proc, manager.generation
            old_token = manager.tokens["alpha"]["ui"]
            self.assertEqual(201, manager.messages("alpha", "ui", event())[0])
            old_proc.kill()
            old_proc.wait(timeout=3)
            manager.recover()
            self.assertIsNot(old_proc, manager.proc)
            self.assertIsNone(manager.proc.poll())
            self.assertNotEqual(old_generation, manager.generation)
            self.assertEqual(403, manager.messages("alpha", "ui", token=old_token)[0])
            self.assertEqual([], manager.messages("alpha", "agent")[1]["messages"])
            self.assertEqual((201, {"sequence": 1, "duplicate": False}),
                             manager.messages("alpha", "ui", event()))

    def test_restart_budget_exhaustion_and_no_recovery_while_running(self):
        with Manager(restart_limit=1) as manager:
            with self.assertRaisesRegex(Denied, "stopped"):
                manager.recover()
            manager.proc.kill()
            manager.proc.wait(timeout=3)
            manager.recover()
            manager.proc.kill()
            manager.proc.wait(timeout=3)
            with self.assertRaisesRegex(Denied, "budget"):
                manager.recover()
            self.assertIsNone(manager.origin)
            self.assertEqual({}, manager.tokens)
            with self.assertRaisesRegex(Denied, "not ready"):
                manager.messages("alpha", "ui")


if __name__ == "__main__":
    unittest.main()
