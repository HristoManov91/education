# AS-SBX-01–09 · Agent sandbox architecture and secure execution

P1/P2 · Backend/platform/security engineer. Разширение на [AS-11](../11-SANDBOXING.md), [AS-09](../09-MCP-SECURITY.md) и [AE-FLEET](../../agentic-development/fleet/README.md), не нов scheduler. [Jean-Laurent de Morlhon — A Fleet of AI Agents, Each in Its Own Sandbox](https://www.youtube.com/watch?v=mnoUXIT4nMY): предоставен auto-generated SRT, 00:00:03–20:48, прегледан 2026-12-04. Четири въпроса: trust, repeat, run without me, build my own. Авторът представя Docker product architecture и вътрешна AI factory, не независимо security/efficiency измерване.

| ID | Урок | Диапазон по SRT / доказателство |
| --- | --- | --- |
| [AS-SBX-01](01-TRUST-BOUNDARIES.md) | Worktree/container/microVM | 03:20–08:50; architecture and real container lab |
| [AS-SBX-02](02-CREDENTIAL-BROKER.md) | Host credentials and proxy | 05:45–07:10; Java broker |
| [AS-SBX-03](03-RUNTIME-POLICIES.md) | Filesystem, network, resource policy | 05:15–08:55; real Docker proof |
| [AS-SBX-04](04-REPRODUCIBLE-KITS.md) | Kit descriptor, digest, requested capabilities | 09:00–11:08; digest/policy tests, manual v3 mixin |
| [AS-SBX-05](05-MCP-CAPABILITIES.md) | MCP Gateway and fine-grained access | 12:40–13:40; role/call-budget proof |
| [AS-SBX-06](06-LOCAL-CLOUD-LIFECYCLE.md) | Local/cloud, snapshot and lifecycle | 11:10–14:40, 20:05–20:43; manual shell only |
| [AS-SBX-07](07-FACTORY-HANDOFF.md) | AI Factory and artifact handoff | 14:40–20:05; Java receipt and existing fleet |
| [AS-SBX-08](08-HOSTILE-AGENT-THREAT-MODEL.md) | Hostile agent threat model and taxonomy | AI-S41; policy and evidence worksheet |
| [AS-SBX-09](09-RESIDUAL-ATTACK-PATHS.md) | Residual paths and artifact promotion | AI-S41; Git, Chromium and HTTP |

[Canonical contracts](SPECIFICATION.md) · [Evidence map](SOURCES-AND-EVIDENCE.md) · [NotebookLM and active recall](NOTEBOOKLM.md).

## Start here: executable proof
- [CredentialBroker](../lab/src/main/java/bg/hristomanov/education/aisecurity/sandbox/CredentialBroker.java) → [11 tests](../lab/src/test/java/bg/hristomanov/education/aisecurity/sandbox/CredentialBrokerTest.java).
- [SandboxAdmission](../lab/src/main/java/bg/hristomanov/education/aisecurity/sandbox/SandboxAdmission.java) → [6 tests](../lab/src/test/java/bg/hristomanov/education/aisecurity/sandbox/SandboxAdmissionTest.java).
- [ArtifactHandoff](../lab/src/main/java/bg/hristomanov/education/aisecurity/sandbox/ArtifactHandoff.java) → [5 tests](../lab/src/test/java/bg/hristomanov/education/aisecurity/sandbox/ArtifactHandoffTest.java).
- [Real Docker lab](docker-lab/README.md), [runner](docker-lab/verify_isolation.py), [CI](../../../.github/workflows/agent-sandbox.yml).
- [Manual SBX shell and kit exercise](MANUAL-SBX.md).

```bash
mvn -pl ai/security/lab test
EDUCATION_HOST_ONLY=synthetic-fixture python3 ai/security/sandbox/docker-lab/verify_isolation.py
```

Java 25 in existing AI Security reactor; 22 new named JUnit contracts. Docker runner uses only synthetic data and private local network, initial image pull and no provider credentials. Tests model host policies with fake transport, not a real credential vault/HTTPS proxy/MCP enforcement implementation. Container proof is actual OS/network behavior for specified fixtures, not a microVM escape test. sbx shell/kit build and cloud remain manual/unexecuted. No Codex, paid models, cloud provisioning, production access, database runtime or release. PostgreSQL/Oracle isolation applies as separate defense-in-depth and uses existing DB material.

## AI-S38 — minimal local coding agent

[BBA-13](../../agentic-development/build-the-builder/13.md) reuses the actual Docker fixture proof; a host process with a timeout, temporary directory or scrubbed environment is not a sandbox.

## AI-S41 — residual boundary proof

[AS-SBX-08/09](08-HOSTILE-AGENT-THREAT-MODEL.md) · [Independent labs](residual-lab/README.md) · [Source map](residual-lab/SOURCES-AND-EVIDENCE.md). Existing Docker/credential labs remain canonical; no new escape or model experiment.
