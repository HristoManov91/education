# AI-S40 — workload identity federation lab

[AIG-13](../../13.md) · [AIG-14](../../14.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [NotebookLM](NOTEBOOKLM.md) · [Platform](PLATFORM.md) · [Migration](MIGRATION.md).

Three independent tracks:
- Isolated Java 25 / Boot 4.2.0 / Spring AI 2.1.0. Local HTTP issuer/JWKS and two provider-shaped exchanges; RSA signatures, immutable mapping, key rotation, file rotation, bounded single-flight refresh, real Spring AI model HTTP with synthetic response, timeout/negative controls. No model provider is contacted.
- Actual disposable kind projected ServiceAccount volume and verification via Kubernetes TokenReview, wrong audience and unbound/no default token checks. Separate from existing gateway/CNI lab.
- Actual local SPIRE v1.16.0 server and agent with ephemeral trust bundle, one-time join token and Unix UID attestor, fetch/validate JWT-SVID and reject different audience or unregistered identity. No Kubernetes SPIRE deployment, CSI, discovery service or WIT integration; manual runbook.

```bash
mvn -B -ntp -f ai/agentic-systems/production-infrastructure/lab/workload-identity/java/pom.xml clean test
```

CI runs exact named tests and separate platform probes. Actual Quarkus provider and live cloud identity setup remain manual. Local server has a narrow fixture policy, not production OAuth AS or general JWT validator. No static API key, paid inference, Codex, DB or Oracle runtime.

Transport limits: the exchange path uses a bounded wait, no redirects and checks body length after receipt. The Spring AI tagged wrapper retains OkHttp redirect/connection recovery defaults, so the model fixture must be trusted and must not redirect; no production redirect or exactly-once model-call proof. The Spring test checks an actual 401 does not trigger an explicit SDK retry. The in-memory audit contains only bounded synthetic metadata, not a real audit sink.
