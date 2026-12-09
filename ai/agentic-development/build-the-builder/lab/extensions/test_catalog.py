from dataclasses import replace
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
from pathlib import Path
import tempfile
import threading
import unittest

from catalog import (Approval, Catalog, Entry, INDEX, MAX_BYTES, Receipt, Rejected,
                     RuntimeIdentity, SCHEMA, Source, digest, pages, release_ready,
                     revalidation_required)

PATH = "/.well-known/agent-skills/review/SKILL.md"
OTHER = "/.well-known/agent-skills/notes/SKILL.md"
DATA = b"---\nname: review\ndescription: Review a fixture\n---\n# Review\nFixed teaching text.\n"
NOTES = b"---\nname: notes\ndescription: Read notes\n---\nFixed notes.\n"
ENTRY = Entry("review", "Review a fixture", "skill-md", PATH, digest(DATA))


def metadata(data=DATA, **changes):
    entry = dict(name="review", description="Review a fixture", type="skill-md",
                 url="review/SKILL.md", digest=digest(data))
    entry.update(changes)
    return json.dumps({"$schema": SCHEMA, "skills": [entry, dict(name="notes",
        description="Read notes", type="skill-md", url="notes/SKILL.md", digest=digest(NOTES))]}).encode()


class HttpFixture:
    def __enter__(self):
        self.data = {INDEX: metadata(), PATH: DATA, OTHER: NOTES}
        self.hits = []
        fixture = self

        class Handler(BaseHTTPRequestHandler):
            def log_message(self, *_):
                pass

            def do_GET(self):
                fixture.hits.append(self.path)
                if self.path not in fixture.data:
                    self.send_error(404)
                    return
                body = fixture.data[self.path]
                if body is None:
                    self.send_response(302)
                    self.send_header("Location", OTHER)
                    self.end_headers()
                    return
                self.send_response(200)
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)

        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.origin = f"http://127.0.0.1:{self.server.server_port}"
        return self

    def __exit__(self, *_):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=3)


class CatalogTest(unittest.TestCase):
    def test_metadata_discovery_and_jit_fetch_are_observed_over_http(self):
        with HttpFixture() as server:
            source = Source(origin=server.origin)
            catalog = Catalog(source)
            self.assertEqual((("review", "Review a fixture"), ("notes", "Read notes")), catalog.discover())
            self.assertEqual([INDEX], server.hits)
            self.assertEqual(len(server.data[INDEX]), source.bytes_read)
            approved = Approval(server.origin, ENTRY)
            self.assertEqual(DATA.decode(), catalog.load("review", approved))
            self.assertEqual([INDEX, PATH], server.hits)
            self.assertEqual(len(server.data[INDEX]) + len(DATA), source.bytes_read)
            self.assertNotIn(OTHER, server.hits)

    def test_cache_offline_and_wrong_origin_are_distinct(self):
        with HttpFixture() as server:
            catalog = Catalog(Source(origin=server.origin))
            catalog.discover()
            approved = Approval(server.origin, ENTRY)
            with self.assertRaisesRegex(Rejected, "not cached"):
                catalog.load("review", approved, offline=True)
            with self.assertRaisesRegex(Rejected, "approval"):
                catalog.load("review", Approval("http://127.0.0.1:1", ENTRY))
            self.assertEqual(DATA.decode(), catalog.load("review", approved))
            self.assertEqual(DATA.decode(), catalog.load("review", approved, offline=True))
            self.assertEqual(DATA.decode(), catalog.load("review", approved))
            self.assertEqual([INDEX, PATH], server.hits)

    def test_changed_bytes_and_updated_catalog_require_new_approval(self):
        with HttpFixture() as server:
            catalog = Catalog(Source(origin=server.origin))
            catalog.discover()
            approved = Approval(server.origin, ENTRY)
            new = DATA + b"\nNew reviewed revision."
            server.data[PATH] = new
            with self.assertRaisesRegex(Rejected, "integrity"):
                catalog.load("review", approved)
            self.assertFalse(catalog.cache)
            server.data[INDEX] = metadata(new)
            catalog.discover()
            with self.assertRaisesRegex(Rejected, "approval"):
                catalog.load("review", approved)
            current = Approval(server.origin, replace(ENTRY, digest=digest(new)))
            self.assertEqual(new.decode(), catalog.load("review", current))

    def test_actual_local_files_and_symlink_are_checked(self):
        with tempfile.TemporaryDirectory() as name:
            root = Path(name)
            folder = root / ".well-known/agent-skills/review"
            folder.mkdir(parents=True)
            (root / INDEX[1:]).write_bytes(metadata())
            (folder / "SKILL.md").write_bytes(DATA)
            source = Source(root=root)
            catalog = Catalog(source)
            catalog.discover()
            self.assertEqual(DATA.decode(), catalog.load("review", Approval(root.resolve().as_uri(), ENTRY)))
            (folder / "SKILL.md").unlink()
            (root / "other.txt").write_bytes(DATA)
            (folder / "SKILL.md").symlink_to(root / "other.txt")
            second = Catalog(Source(root=root))
            second.discover()
            with self.assertRaisesRegex(Rejected, "symlink"):
                second.load("review", Approval(root.resolve().as_uri(), ENTRY))

    def test_redirect_is_not_followed_and_oversize_is_denied(self):
        with HttpFixture() as server:
            catalog = Catalog(Source(origin=server.origin))
            catalog.discover()
            server.data[PATH] = None
            with self.assertRaises(Rejected):
                catalog.load("review", Approval(server.origin, ENTRY))
            self.assertNotIn(OTHER, server.hits)
            server.data[PATH] = b"x" * (MAX_BYTES + 1)
            with self.assertRaisesRegex(Rejected, "limit"):
                catalog.load("review", Approval(server.origin, ENTRY))
            self.assertFalse(catalog.cache)

    def test_invalid_schema_paths_and_duplicate_names_fail_discovery(self):
        with HttpFixture() as server:
            catalog = Catalog(Source(origin=server.origin))
            bad = [b'{"$schema":"unknown","skills":[]}', metadata(url="../review/SKILL.md"),
                   metadata(url="http://example.invalid/skill"), metadata(url="//example.invalid/skill"),
                   metadata(name="notes"), metadata(digest="sha256:bad")]
            for index in bad:
                server.data[INDEX] = index
                with self.assertRaises(Rejected):
                    catalog.discover()
            self.assertTrue(all(path == INDEX for path in server.hits))

    def test_frontmatter_mismatch_and_archive_do_not_activate(self):
        with HttpFixture() as server:
            data = DATA.replace(b"name: review", b"name: other")
            server.data[PATH] = data
            server.data[INDEX] = metadata(data)
            catalog = Catalog(Source(origin=server.origin))
            catalog.discover()
            with self.assertRaisesRegex(Rejected, "frontmatter"):
                catalog.load("review", Approval(server.origin, replace(ENTRY, digest=digest(data))))
            server.data[INDEX] = metadata(type="archive")
            catalog.discover()
            before = len(server.hits)
            with self.assertRaisesRegex(Rejected, "unsupported"):
                catalog.load("review", Approval(server.origin, replace(ENTRY, kind="archive")))
            self.assertEqual(before, len(server.hits))

    def test_failed_refresh_does_not_leave_stale_activation_authority(self):
        with HttpFixture() as server:
            catalog = Catalog(Source(origin=server.origin))
            catalog.discover()
            approved = Approval(server.origin, ENTRY)
            self.assertEqual(DATA.decode(), catalog.load("review", approved))
            server.data[INDEX] = b'{"$schema":"unknown","skills":[]}'
            with self.assertRaises(Rejected):
                catalog.discover()
            with self.assertRaisesRegex(Rejected, "approval"):
                catalog.load("review", approved, offline=True)

    def test_utf8_pages_reassemble_without_truncation_or_overbudget(self):
        text = "Знание 🧪" * 1500
        for limit in (4, 17, 6000):
            chunks = pages(text, limit)
            self.assertGreater(len(chunks), 1)
            self.assertEqual(text, "".join(chunks))
            self.assertTrue(all(0 < len(c.encode("utf-8")) <= limit for c in chunks))
        with self.assertRaises(Rejected):
            pages(text, 3)

    def test_runtime_changes_trigger_exact_regression_receipts(self):
        old = RuntimeIdentity("model-1", "harness-1", "prompt-1", "rules-1", "skills-1", "deps-1")
        roster = {"compile", "behavior"}
        receipts = tuple(Receipt(old, "oracle-1", name, "PASS", True) for name in sorted(roster))
        self.assertEqual("ELIGIBLE_FOR_HUMAN_REVIEW", release_ready(old, "oracle-1", roster, receipts))
        self.assertFalse(revalidation_required(old, old))
        for field in ("model", "harness", "prompt", "rules", "skills", "dependencies"):
            candidate = replace(old, **{field: "changed"})
            self.assertTrue(revalidation_required(old, candidate))
            with self.assertRaisesRegex(Rejected, "stale"):
                release_ready(candidate, "oracle-1", roster, receipts)
            current = tuple(replace(r, identity=candidate) for r in receipts)
            self.assertEqual("ELIGIBLE_FOR_HUMAN_REVIEW", release_ready(candidate, "oracle-1", roster, current))
        for invalid in (receipts[:1], receipts + receipts[:1],
                        (replace(receipts[0], status="FAIL"), receipts[1]),
                        (replace(receipts[0], independent=False), receipts[1]),
                        (replace(receipts[0], oracle="changed"), receipts[1])):
            with self.assertRaises(Rejected):
                release_ready(old, "oracle-1", roster, invalid)


if __name__ == "__main__":
    unittest.main()
