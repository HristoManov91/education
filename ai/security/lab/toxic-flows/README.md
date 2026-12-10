# AI-S47 — MCP toxic-flow and curated skill admission lab

[AS-09](../../09-MCP-SECURITY.md) · [AS-10](../../10-SKILLS-SUPPLY-CHAIN.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md) · [Manual scanner](SCANNER-RUNBOOK.md).

Standalone Java 25 with MCP Java SDK 2.2.0, existing compatible Spring Boot 4.2.0/Spring AI 2.1.0 starter for Tomcat/servlet dependencies; actual modern 2026-07-28 SDK server and client. Python 3.12+ standard library, POSIX file tests. No global dependencies or new curriculum module. Legacy 2025-11-25 MCP SDK wire remains in [SME-03](../../../evaluation/skills-mcp/03.md) and [AA-12](../../../agentic-systems/12-MCP-MODERN.md); this lab tests modern only.

```bash
cd ai/security/lab/toxic-flows
python3 test_package_gate.py
mvn -B -ntp -f java/pom.xml clean test
python3 verify_java_inventory.py
```

| Evidence family | Named checks |
| --- | ---: |
| Real MCP dispatch, scope, provenance, counters, tool identity and drift | 12 |
| Real local inert package inventory, exact scan receipts, registry | 16 |
| Total | 28 |

[FlowFixture](java/src/test/java/edu/toxic/FlowFixture.java) uses independent local Tomcat listeners, synthetic bearer mapping, genuine modern SDK tool discovery/calls, fixed response strings and a counter-only local publisher. No real data, actual mail, arbitrary output body, arbitrary endpoint or external effect. [FlowGateway](java/src/test/java/edu/toxic/FlowGateway.java) owns session labels, approved exact definitions and scopes. Fresh one-page tools/list refuses unexpected pagination. Definition digest covers SDK-known typed fields with stable object key order, not unknown fields dropped by SDK or semantic equivalence of arbitrary JSON Schema. Compiled fixture class snapshot bytes and inert launcher descriptor are checked on each call, **not** a remote service attestation, complete transitive binary closure or atomic list+call enforcement. The host can access SDK clients; the fixture is not a gateway service, network sandbox or authenticated external API. Tests are serial, no claims about concurrent revocation or in-flight rollback. Counters are independent from the gateway decision, not an external network monitor.

[Package gate](package_gate.py) reads every regular file in a small trusted-staged tree including hidden entries; bounds entry count, bytes and depth, rejects links/special files, empty directories, executable bits, non-UTF-8/control bytes and unapproved suffixes. Strict JSON config accepts only the fixed non-executable shape. Harmless comments/links/encoding mentions require separate review. This is intentionally narrower than Agent Skills standard: no parsing/executing arbitrary skill code, full dependency graph resolution, malware classifier, archive extraction, decoding or fetch. SHA-256 binds exact file paths, sizes, modes, bytes, origin and version. Root and approval/receipt are independently supplied; TOCTOU-resistant ingestion, authenticated provenance and containment are external requirements.

[Package tests](test_package_gate.py) use disposable files; the normalized scanner receipt is local synthetic data, not Snyk output. Any noninformational finding requires review under this sample policy. An updated clean report must be explicitly reapproved, and revocation prevents future activations. An activation is inert metadata, not permission to execute a script. No actual scanner, no real model, no paid requests, no live OAuth, no production data, no DB, no original attack payload or binary. CI is authoritative for runtime execution. Existing sandbox, authorization, workflow, and SkillsJars delivery lessons remain canonical.
