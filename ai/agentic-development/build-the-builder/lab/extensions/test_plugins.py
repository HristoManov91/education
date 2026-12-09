import hashlib
import json
from pathlib import Path
import tempfile
import unittest
from catalog import Rejected
from plugins import (DATA_VAR, HERE, MCP_ID, PLUGIN_ID, PV, MV, ROOT_VAR,
                     SUPPORTED_NAMESPACE, expand, inspect, lint_authoring)

MANIFEST = {"$schema": PLUGIN_ID, "name": "education.fixture", "version": "1.0"}
SKILL = "---\nname: review\ndescription: Review fixture\n---\nHarmless notes.\n"


class PluginTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory(prefix="education-plugin-")
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name) / "plugin"
        self.data = Path(temp.name) / "data"
        self.root.mkdir()
        self.data.mkdir()
        (self.root / "skills/review").mkdir(parents=True)
        (self.root / "skills/review/SKILL.md").write_text(SKILL)
        (self.root / "bin").mkdir()
        (self.root / "bin/fixture").write_text("inert data; never executed")
        self.write("plugin.json", MANIFEST)

    def write(self, name, obj):
        (self.root / name).write_text(json.dumps(obj))

    def mcp(self, servers, **changes):
        config = {"$schema": MCP_ID, "mcpServers": servers}
        config.update(changes)
        self.write("mcp.json", config)
        return config

    def inspect(self):
        return inspect(self.root, self.data)

    def test_exact_upstream_schema_blobs_and_local_validation(self):
        expected = {"plugin.schema.json": "8fed0e1fe45d0464aee880d3fbab228b71ecfc1e",
                    "mcp.schema.json": "a9139a4259b932c60b5351c8d9da6a5c60c97646"}
        for name, sha in expected.items():
            body = (HERE / "schemas" / name).read_bytes()
            blob = b"blob " + str(len(body)).encode() + b"\0" + body
            self.assertEqual(sha, hashlib.sha1(blob).hexdigest())
        PV.check_schema(PV.schema)
        MV.check_schema(MV.schema)
        self.assertTrue(lint_authoring(MANIFEST, {"$schema": MCP_ID, "mcpServers": {}}))

    def test_authoring_strict_and_runtime_unknown_fields_are_distinct(self):
        manifest = {**MANIFEST, "inlineTools": [], "extensions": {
            "com.unknown.client": 7, SUPPORTED_NAMESPACE: {"mode": "metadata-only"}}}
        with self.assertRaisesRegex(Rejected, "plugin schema"):
            lint_authoring(manifest)
        self.write("plugin.json", manifest)
        result = self.inspect()
        self.assertEqual(("review",), result.skills)
        self.assertEqual({SUPPORTED_NAMESPACE: {"mode": "metadata-only"}}, result.extensions)
        self.assertIn("unknown manifest field: inlineTools", result.warnings)
        self.assertEqual({}, result.servers)
        self.write("plugin.json", {**MANIFEST, "extensions": "bad"})
        self.assertIn("ignored invalid extensions field", self.inspect().warnings)

    def test_bad_core_manifest_rejects_all_components(self):
        for manifest in ({"name": "fixture"}, {**MANIFEST, "$schema": "unknown"},
                         {**MANIFEST, "name": "bad--name"},
                         {**MANIFEST, "author": {"extra": "value"}}):
            self.write("plugin.json", manifest)
            with self.assertRaisesRegex(Rejected, "core plugin"):
                self.inspect()

    def test_fixed_skill_locations_and_invalid_skill_isolated(self):
        (self.root / "skills/bad").mkdir()
        (self.root / "skills/bad/SKILL.md").write_text(SKILL)
        (self.root / "skills/nested/deep").mkdir(parents=True)
        (self.root / "skills/nested/deep/SKILL.md").write_text(SKILL)
        (self.root / "SKILL.md").write_text(SKILL)
        result = self.inspect()
        self.assertEqual(("review",), result.skills)
        self.assertIn("invalid skill: bad", result.warnings)

    def test_mcp_envelope_and_per_server_failure_boundaries(self):
        good = {"type": "stdio", "command": "./bin/fixture"}
        config = self.mcp({"local": good, "bad": {"type": "stdio", "url": "https://example.invalid"},
                           "legacy": {"type": "sse", "url": "https://example.invalid/mcp"},
                           "remote": {"type": "streamable-http", "url": "https://example.invalid/mcp"}})
        with self.assertRaisesRegex(Rejected, "MCP schema"):
            lint_authoring(MANIFEST, config)
        result = self.inspect()
        self.assertEqual({"local", "remote"}, set(result.servers))
        self.assertIn("invalid MCP server: bad", result.warnings)
        self.assertIn("unsupported transport: legacy", result.warnings)
        self.assertEqual(("review",), result.skills)
        self.mcp({"local": good}, **{"$schema": "different-version"})
        result = self.inspect()
        self.assertEqual({}, result.servers)
        self.assertIn("invalid MCP component", result.warnings)
        self.assertEqual(("review",), result.skills)

    def test_placeholder_expansion_is_field_specific_and_single_pass(self):
        (self.data / "cache").mkdir()
        self.mcp({"local": {"type": "stdio", "command": "./bin/fixture",
                           "cwd": DATA_VAR + "/cache",
                           "args": [ROOT_VAR + "/bin/fixture", "$" + "{HOME}"],
                           "env": {"FIXTURE": DATA_VAR}},
                  "remote": {"type": "streamable-http", "url": "http://127.0.0.1:8080/mcp",
                             "headers": {"X-Note": DATA_VAR}}})
        result = self.inspect()
        plan = result.servers["local"]
        self.assertEqual(str(self.data / "cache"), plan["cwd"])
        self.assertEqual((str(self.root / "bin/fixture"), "$" + "{HOME}"), plan["args"])
        self.assertEqual(str(self.data), plan["env"]["PLUGIN_DATA"])
        self.assertEqual(str(self.root), plan["env"]["PLUGIN_ROOT"])
        self.assertEqual(DATA_VAR, result.servers["remote"]["headers"]["X-Note"])
        self.assertEqual(DATA_VAR + "/x", expand(ROOT_VAR + "/x", DATA_VAR, "/actual-data"))

    def test_path_containment_and_symlink_are_checked_without_launch(self):
        outside = self.data / "outside"
        outside.write_text("outside synthetic fixture")
        (self.root / "bin/link").symlink_to(outside)
        (self.root / "skills/link").mkdir()
        (self.root / "skills/link/SKILL.md").symlink_to(outside)
        self.mcp({"good": {"type": "stdio", "command": "./bin/fixture"},
                  "escape": {"type": "stdio", "command": "../data/outside"},
                  "link": {"type": "stdio", "command": "./bin/link"},
                  "cwd": {"type": "stdio", "command": "fixture", "cwd": DATA_VAR + "/../plugin"},
                  "shell": {"type": "stdio", "command": "fixture --arg"},
                  "reserved": {"type": "stdio", "command": "fixture", "env": {"PLUGIN_ROOT": "override"}}})
        result = self.inspect()
        self.assertEqual({"good"}, set(result.servers))
        self.assertEqual(("review",), result.skills)
        self.assertIn("invalid skill: link", result.warnings)
        for name in ("escape", "link", "cwd", "shell", "reserved"):
            self.assertIn("invalid MCP server: " + name, result.warnings)

    def test_remote_endpoint_and_headers_have_separate_semantic_checks(self):
        servers = {"ok": {"type": "streamable-http", "url": "http://127.0.0.1:8080/mcp"}}
        for name, url in (("plain", "http://example.invalid/mcp"),
                          ("fragment", "https://example.invalid/mcp#fragment"),
                          ("userinfo", "https://user@example.invalid/mcp")):
            servers[name] = {"type": "streamable-http", "url": url}
        servers["duplicate"] = {"type": "streamable-http", "url": "https://example.invalid/mcp",
                                "headers": {"X-Note": "a", "x-note": "b"}}
        servers["credential"] = {"type": "streamable-http", "url": "https://example.invalid/mcp",
                                 "headers": {"Authorization": "synthetic-placeholder"}}
        servers["newline"] = {"type": "streamable-http", "url": "https://example.invalid/mcp",
                              "headers": {"X-Note": "one\ntwo"}}
        self.mcp(servers)
        self.assertEqual({"ok"}, set(self.inspect().servers))

    def test_checked_in_example_package_is_valid_and_inert(self):
        example = HERE / "fixtures/example-plugin"
        plugin = json.loads((example / "plugin.json").read_bytes())
        mcp = json.loads((example / "mcp.json").read_bytes())
        self.assertTrue(lint_authoring(plugin, mcp))
        result = inspect(example, self.data)
        self.assertEqual("education.diagnostics", result.name)
        self.assertEqual(("review-report",), result.skills)
        self.assertEqual({"example-diagnostics"}, set(result.servers))
        self.assertEqual({"sidecar": "metadata-only"}, result.extensions[SUPPORTED_NAMESPACE])
        self.assertEqual((), result.warnings)

    def test_missing_optional_components_and_linked_manifest(self):
        (self.root / "skills/review/SKILL.md").unlink()
        (self.root / "skills/review").rmdir()
        (self.root / "skills").rmdir()
        self.assertEqual((), self.inspect().warnings)
        self.assertEqual((), self.inspect().skills)
        target = self.data / "manifest.json"
        target.write_text(json.dumps(MANIFEST))
        (self.root / "plugin.json").unlink()
        (self.root / "plugin.json").symlink_to(target)
        with self.assertRaisesRegex(Rejected, "symlink"):
            self.inspect()


if __name__ == "__main__":
    unittest.main()
