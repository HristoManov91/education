# AI-S38 · Minimal Java coding-agent lab

[BBA-13](../../13.md) · [BBA-14](../../14.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md) · [Local model runbook](LOCAL-MODEL.md).

Isolated Java 21 / Jackson 2.22.4 / JUnit 5.11.4; no Spring AI or provider SDK. Actual OpenAI-compatible SSE loopback fixture, actual Bash with fixed command recipes, javac/java on three exact preapproved Java candidate strings, independent protected behavior check, deterministic history compression, bounded execution. Actual JDK Trees resolves homonyms. Scripted responses are not inference. Runtime intentionally **cannot execute arbitrary commands or arbitrary generated source on host**. Workspace created by the lab in a temporary directory; no existing repository paths, host credentials or Docker socket. No unsafe execution of external code. Process controls are not isolation for hostile code.

```bash
mvn -B -ntp -f ai/agentic-development/build-the-builder/lab/minimal-agent/pom.xml clean test
```

Linux Bash and JDK21 required; network only Maven dependency resolution and local fixture HTTP. CI also reuses [canonical Docker isolation runner](../../../../security/sandbox/docker-lab/README.md) in a separate job. The existing runner tests actual containers, not the original Docker SBX/microVM or a containment guarantee for this Java runtime. No live model, paid API, Codex or database. The separate opt-in mode permits only read-only fixture recipes, never arbitrary Bash or code. CI results determine execution status.

The audit ledger keeps call IDs, recipe names, outcome and SHA-256 of structured result. It is an in-memory receipt list, not durable storage or full transcript retention. The semantic compiler probe bounds the caller's wait; interruption does not prove that every compiler thread stopped. Process descendant cleanup is best effort. No timing/throughput or inference-quality claims.
