# AI Security — Securing Agents and AI Applications

> P1 · Java 25 / Spring AI 2.0.3 · defensive engineering. По [Brian Vermeer — AI Security Deep Dive](https://www.youtube.com/watch?v=5AaJ3H9fG6M), предоставен auto-generated SRT (~2:30:12). Нашият booking case, diagrams, lab и тестове са авторска адаптация, не оригиналният demo. [Source map](SOURCES-AND-EVIDENCE.md).

## Вход: AI booking assistant
Потребителят чете и отменя своя резервация. Добавяме conversation memory, RAG условия, tool calling, output rendering. Изведнъж всяко поле, съдържащо текст, може да повлияе на поведението на модела. Моделът няма право да решава identity, ownership, business policy или consent. Външни tools/skills също могат да бъдат supply-chain риск.

```mermaid
flowchart LR
  C["Untrusted memory / RAG / tool results"] --> M["Model proposes"]
  U["Authenticated user"] --> M
  M --> P["Deterministic policy gateway"]
  U --> A["Independent approval UI"]
  A --> P
  P -->|"scope / owner / rules / approval"| S["Domain service"]
  P -->|"denial"| D["No unauthorized effect"]
  M --> O["Safe output / egress policy"]
```

## Учебен ред

| ID | Глава |
| --- | --- |
| AS-01 | [AI Security Fundamentals & Threat Modeling](01-THREAT-MODELING.md) |
| AS-02 | [Direct & Indirect Prompt Injection](02-PROMPT-INJECTION.md) |
| AS-03 | [Chat Memory Integrity & Poisoning](03-MEMORY-INTEGRITY.md) |
| AS-04 | [RAG Security & Data Poisoning](04-RAG-SECURITY.md) |
| AS-05 | [Tool Calling, Authorization & Excessive Agency](05-TOOL-AUTHORIZATION.md) |
| AS-06 | [Structured Outputs & Secure Output Handling](06-STRUCTURED-OUTPUT.md) |
| AS-07 | [Guardrails & Human-in-the-loop](07-GUARDRAILS-APPROVAL.md) |
| AS-08 | [Secure Agent Architecture & Orchestration](08-SECURE-ORCHESTRATION.md) |
| AS-09 | [MCP Security & Toxic Flows](09-MCP-SECURITY.md) |
| AS-10 | [Agent Skills & Supply Chain Security](10-SKILLS-SUPPLY-CHAIN.md) |
| AS-11 | [Secure Agentic Development & Sandboxing](11-SANDBOXING.md) · [AS-SBX-01–07 hands-on extension](sandbox/README.md) |
| AS-12 | [Security Testing, Red Teaming & CI/CD](12-SECURITY-TESTING.md) |
| AS-13 | [OWASP AI Security & Production Checklist](13-OWASP-PRODUCTION.md) |
| AS-14 | [MCP CIMD and resource binding](14-MCP-CIMD.md) |
| AS-15 | [Secure LLM extraction & deterministic business validation](15-SECURE-EXTRACTION.md) |

## README → code and evidence

| Capability | Code | Tests |
| --- | --- | --- |
| Trusted identity, scopes, ownership and approval | [BookingGateway.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BookingGateway.java), [SpringBookingTools.java](lab/src/main/java/bg/hristomanov/education/aisecurity/SpringBookingTools.java) | [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java), [SpringBookingToolsTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SpringBookingToolsTest.java) |
| Persistent memory integrity | [ConversationIntegrity.java](lab/src/main/java/bg/hristomanov/education/aisecurity/ConversationIntegrity.java) | [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java) |
| Scoped RAG / quarantine / failure policy | [DocumentGate.java](lab/src/main/java/bg/hristomanov/education/aisecurity/DocumentGate.java) | [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java) |
| Typed proposal / output / flow / grant / budget | [BoundaryPolicies.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BoundaryPolicies.java) | [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java) |

[Offline lab](lab/README.md) · [Exercises](EXERCISES.md) · [Production checklist](PRODUCTION-CHECKLIST.md) · [NotebookLM](NOTEBOOKLM-PROMPT.md).

## AS-SBX-01–07 — Sandbox architecture

[Credential broker, kit/runtime admission, artifact handoffs and real Docker isolation](sandbox/README.md). 22 new named offline Java contracts in existing lab plus dedicated Docker runner. SBX microVM and V3 kit build remain manual; no cloud/LLM.

## P1/P2 допълнение — SEC-08

[AI coding security & cloud posture](../../spring/security/SEC-08-AI-CLOUD-POSTURE.md) свързва настоящите AS-05/10/11/12 labs с Maven provenance, signing, DevSecOps и vendor-neutral CNAPP/ASPM. Не дублираме AI authorization tests и не заявяваме live cloud scan.

## Граници
Default Maven lab няма LLM calls, external tools, credentials или vector DB. Spring adapter използва реални framework types; тестовете му са директни adapter calls, не HTTP/JWT validation/model dispatch. Това е deterministic security-boundary lab. Няма claims за model robustness, live red-team results или production-ready deployment. Existing [AI Evaluation](../evaluation/README.md), [Agentic Development](../agentic-development/README.md), [Threat modeling](../../spring/security/threat-modeling/README.md), [OAuth2/MCP](../../spring/security/bootiful-security/OAUTH2-BFF-MCP.md) остават canonical за своя scope.

## Изход
Обясни защо LLM не е authorization layer; разграничи memory integrity от safe content; защити retrieval и tool execution; опиши approval/egress/supply chain/CI controls. При всеки модел, tool, corpus или policy change повтаряй threat model и negative regression. Не приемай merged lesson за усвоено знание.

[SA-HARNESS security audit](../agentic-systems/spring-harness/00-DEPENDENCY-SECURITY.md) documents the November 2026 Spring AI fixes and resolved dependency guard; new 2.1 examples are isolated.

[PST-01–12 — probabilistic security testing](../evaluation/probabilistic-security/README.md): Tiberius fixture replay, error/empty-slice controls, exact risk bounds, paired synthetic fairness. Hard authorization remains canonical here.

[AIG-01–12 — Production agent infrastructure](../agentic-systems/production-infrastructure/README.md): workload identity, RFC 8693-inspired signed delegation, actual mTLS fixture, gateway MCP/HTTP policy and CNI path tests. Complements AS; actual SPIRE and Substrate manual.

[AS-14](14-MCP-CIMD.md) extends AS-09 with OAuth client identity; actual local signed JWT resource-server and separate CIMD policy fixture, no live authorization server.

## AI-S45 — secure extraction and source fidelity

[AS-15](15-SECURE-EXTRACTION.md) and [AE-13](../evaluation/13-CONSENSUS-STABILITY-MIRROR.md) share the [standalone extraction lab](extraction-lab/LAB.md): actual LangChain4j 1.22.0 guardrails with scripted inference, strict JSON, Jakarta validation, exact money arithmetic, bounded correction, whole-record quorum, fixed source facts and typed verdicts. 34 named contracts; CI authoritative. Existing authorization, durable effects and probabilistic-security labs remain canonical. No actual payment, live model or DB.

## AI-S47 — actual MCP toxic-flow and curated skill admission

[AS-09](09-MCP-SECURITY.md) and [AS-10](10-SKILLS-SUPPLY-CHAIN.md) extended without another chapter. [Standalone lab](lab/toxic-flows/README.md): genuine MCP Java SDK 2.2.0 modern 2026-07-28 loopback server/client, exact definition/artifact snapshot/launcher admission, qualified tool identity, cumulative session provenance, independent call/effect counters and real-file inventory/scan receipt/registry lifecycle. 28 named contracts (12 Java, 16 Python); CI authoritative. Scanner is manual-only; no real model, external connector, attack payload, production data or DB. Existing legacy wire, OAuth, sandbox, SkillsJars and package schema labs remain canonical.

## AI-S49 — shared responsibility and incident-derived engineering controls

[AS-01](01-THREAT-MODELING.md) extended without another chapter. [Independent responsibility lab](lab/responsibility/README.md) and [historical case/source map](lab/responsibility/SOURCES-AND-EVIDENCE.md): eight-control evidence roster, actual Git configuration integrity and scoped base-context, actual Java HTTP model-artifact review/activation/quarantine/inference fixture. 23 named tests, CI authoritative. Existing Chromium, Docker, MCP, OPA, approval and Git promotion evidence reused. No actual historical exploit, Ollama or model execution, real credentials or database.
