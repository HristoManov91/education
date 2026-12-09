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

First CI on `00bb25d4`: all 12 Java contracts and actual projected Kubernetes identity passed. The SPIRE CLI printed `token(<SPIFFE ID>):` before the compact JWT; the original unscoped regex matched the dotted trust domain in that label. The correction parses the exact tagged v1.16.0 record and validates structural header/claims before actual Workload API signature/audience validation. Four parser regression tests run before the real probe. No raw SVID or join token is emitted. Existing Quarkus CDI CI failed on Maven Central HTTP 429 before tests; no dependency/version change made for that external failure.
