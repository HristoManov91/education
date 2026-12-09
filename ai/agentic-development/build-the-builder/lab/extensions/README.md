# AI-S43 — extension lifecycle lab

[BBA-15](../../15.md) · [BBA-16](../../16.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md).

Python 3.12+ with pinned teaching dependencies (jsonschema, PyYAML, Playwright). Local files and loopback HTTP: metadata-only discovery, digest-bound activation/cache, UTF-8 paging and synthetic regression gate; actual official v1.0.0 schema validation and additional package admission rules. Dynamic swarm plan validation is a pure policy model. Actual managed local child process and typed session bridge; actual Chromium panel via the trusted fixture host. No provider, Codex, external agent, vendor CLI or DB runtime. Neither network restriction nor subprocess setup is a production sandbox. No arbitrary scripts, executable plugin command, archives, real credentials or external endpoints.

```bash
cd ai/agentic-development/build-the-builder/lab/extensions
python3 -m pip install -r requirements.txt
python3 -m unittest -v test_catalog.py test_plugins.py test_plans.py test_sidecar.py
python3 -m playwright install --with-deps chromium
python3 -m unittest -v test_browser.py
```

CI is authoritative for runtime evidence. Schema files are copied verbatim from the upstream versioned schema directory; see [vendor notice](schemas/NOTICE.md). Versioned fixtures are narrower than standards; no KungFu compatibility or complete Agent Plugins client conformance. Vendor CLI/Antigravity/Paint Studio remain manual reference study; no paid inference.

[Example portable package](fixtures/example-plugin/plugin.json): inert Agent Plugins 1.0.0 metadata, one skill, one declared but never contacted loopback MCP endpoint and client-specific sidecar metadata. Local inspection is exercised in CI; this package is not installed or executed. The independent inventory requires 10 catalog, 10 plugin, 5 plan, 9 sidecar HTTP/process and 2 browser scenarios (36 total). Dependency installation may use public package registries; runtime tests only contact owned local fixtures. The in-memory sidecar grants expire after 120 seconds and are discarded on restart; there is no durable delivery or automatic replay.

CI regression: the initial Chromium tests used wait_for_function, whose string evaluation was rejected by the panel's strict CSP. The test now uses Playwright locator assertions for observable UI states and verifies the response CSP retains script-src and connect-src self without unsafe-eval or unsafe-inline. Both actual HTTP round-trip and wrong-session assertions remain required. No CSP bypass or worker-policy change.
