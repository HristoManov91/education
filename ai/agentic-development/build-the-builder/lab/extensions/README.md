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
