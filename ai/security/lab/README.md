# Offline AI Security lab

Java 25, Maven, Spring AI 2.0.3, Spring Security (Boot 4.1.1 dependency management), JUnit. No paid model, credentials, network requests by tests, MCP processes, live endpoint or vector database. Maven requires dependencies locally or repository access for initial resolution.

From repository root:

```sh
mvn -pl ai/security/lab --no-transfer-progress test
mvn -pl ai/security/lab --no-transfer-progress verify
```

Five main classes: in-memory booking service, HMAC envelope, scoped document gate, deterministic boundary policies, Spring AI tool adapter. Two test classes. The Spring adapter maps a **previously validated** JWT authentication into ToolContext; fixture JWTs are not cryptographically verified. The module intentionally does not auto-register a model, HTTP endpoint, approval controller or tools. A production integration configures Resource Server, passes server-owned context, restricts tool registrations, calls approval from authenticated UI only, protects CSRF and transaction, and revalidates identity/permissions at the domain boundary. See [AS-05](../05-TOOL-AUTHORIZATION.md) and [AS-07](../07-GUARDRAILS-APPROVAL.md).

A controlled end-to-end live model experiment is optional future work using [existing opt-in eval harness](../../evaluation/live/README.md) and synthetic data; no live profile is added here. Tests deliberately simulate untrusted proposals, classifier failure and false negatives. The pure policies are not a real browser sanitizer, OAuth server, vector DB, network/sandbox engine or production crypto protocol. Use [production checklist](../PRODUCTION-CHECKLIST.md) for remaining implementation/verification.

Validation status at authoring: the local tool environment has JDK 21, no Maven and no GitHub network from the container. Maven/JDK 25 build and integration with existing reactor require GitHub Verify CI; do not claim passed until run evidence exists.

## AS-SBX — New offline host-side contracts

[Canonical contracts](../sandbox/SPECIFICATION.md) · [CredentialBrokerTest](src/test/java/bg/hristomanov/education/aisecurity/sandbox/CredentialBrokerTest.java) (11) · [SandboxAdmissionTest](src/test/java/bg/hristomanov/education/aisecurity/sandbox/SandboxAdmissionTest.java) (6) · [ArtifactHandoffTest](src/test/java/bg/hristomanov/education/aisecurity/sandbox/ArtifactHandoffTest.java) (5). Existing Maven command, fake credential/transport, real SHA-256 over fixture bytes, no LLM. Separate [Docker lab](../sandbox/docker-lab/README.md) is actual container proof, not microVM or MCP gateway execution.

Security patch context: [SA-HARNESS-00](../../agentic-systems/spring-harness/00-DEPENDENCY-SECURITY.md).
