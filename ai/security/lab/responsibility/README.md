# AI-S49 — shared responsibility and protected execution boundaries

[AS-01](../../01-THREAT-MODELING.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [Responsibility worksheet](RESPONSIBILITY.md) · [Contracts](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md).

Java 21+ (CI Temurin 25), standard jdk.httpserver module, Python 3 standard library, Git with SHA-1 object-format support, Linux/macOS POSIX files/processes. No Maven, third-party packages, Docker, GPU, actual Ollama, vulnerable historical releases or model credentials. All data are inert fixed synthetic fixtures. Do not substitute user repos or real artifacts.

```bash
cd ai/security/lab/responsibility
python3 test_responsibility.py
```

| Evidence | Named cases |
| --- | ---: |
| Shared responsibility and generation-bound evidence | 7 |
| Real immutable Git object and context checks | 8 |
| Actual Java loopback HTTP and artifact lifecycle | 8 |
| Total | 23 |

[policy.py](policy.py) independently verifies a fixed roster of eight owner/verifier/incident-owner/revision/generation/receipt/outcome tuples. These are synthetic inputs: no verification of real provider attestation or policy deployment. Quarantine/revision change invalidates prior receipts. It is not a durable distributed decision service and does not directly control the other fixture's HTTP server.

Actual Git tests create disposable synthetic repositories, inspect exact base/head tree paths, blob IDs and modes, deny all paths except two fixed application/document paths, and accept only a direct child of the reviewed base. No candidate code/build/hook is executed. Unknown config paths denied by default; this is a fixed fixture, not a full vendor configuration discovery engine. Scoped host grants select approved base blobs, not the dirty worktree or candidate config. No public/private mixed context transfer. It is not a general RAG/taint policy, Git sandbox or protected branch enforcement.

[ModelBoundary.java](ModelBoundary.java) runs a separate owned Java process on an ephemeral loopback port. Three independently generated synthetic role tokens, fixed exact operations and strict digest/epoch arguments. Only the trusted host's two approved digests can resolve an inert file in the fixture store. Actual regular-file checks, NOFOLLOW_LINKS, bounded reads and SHA-256 at review, activation and use. Review and activation are separate; an active artifact can be quarantined and requires a new review. A mismatch at activation or use invalidates current epoch and pending/active state. A fixed synthetic inference response increments an independent server counter only after admission. The server never loads a model, writes model data, fetches a URL or executes a user command. It accepts only harmless fixed-size requests from the harness. Tokens are local fixture grants, not production authentication; trusted static staging, no hostile concurrent filesystem writer, no TLS, body-read deadline or resource isolation guarantee. The process is serial and in-memory; no persistent epoch across restart or exactly-once effect. Use production authenticated identity, immutable staging, external egress/resource controls, independent evidence and real service policy at execution.

The independent runner compiles the Java source, runs actual HTTP requests, owns its child process cleanup and asserts exact counters/receipts. All 23 named methods are required without skips. CI is authoritative; no local runtime pass claimed before successful execution. Existing [Docker](../../sandbox/03-RUNTIME-POLICIES.md), [Chromium/egress/Git promotion](../../sandbox/09-RESIDUAL-ATTACK-PATHS.md), [MCP toxic flows](../toxic-flows/README.md) and [OPA factory](../../../agentic-systems/governed-workflows/factory-lab/README.md) remain canonical.

Historical vulnerability and real Ollama deployment review remain manual. No original attack payload, command injection execution, training poisoning, private source disclosure, live model, paid requests, actual IDE, GitHub mutation, DB runtime or production security certification.
