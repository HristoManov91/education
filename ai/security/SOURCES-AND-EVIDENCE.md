# Sources and evidence

Checked 2026-11-29. Video: [AI Security Deep Dive, Securing Agents and AI Applications — Brian Vermeer](https://www.youtube.com/watch?v=5AaJ3H9fG6M). Read user-provided English auto-generated SRT, 00:00:03–02:30:12, 3349 cues. Timestamps approximate; transcript has recognition errors. Original source code/slides and live demonstrations were not reproduced; no full transcript is committed.

| Approx. video time | Source contribution | Canonical lesson / adaptation |
| --- | --- | --- |
| 00:05–00:16 | LLM building blocks, unpredictability, need to validate both ends | AS-01, AS-06; threat model and gateway are ours |
| 00:16–00:33 | Booking app, SQL injection, delayed memory mutation, HMAC | AS-03; adds revision binding, strict encoding, rotation and limits |
| 00:33–00:50 | RAG ingestion, filename/path issue, malicious document, screening | AS-04; adds scoped retrieval, quarantine and false-negative test |
| 00:50–01:03 | Tools with too much authority; identity from application | AS-05; our separate approval and Spring adapter |
| 01:03–01:24 | Direct prompt attacks, structured/role-play overrides, model limitations | AS-02, AS-06; no replication of model comparison |
| 01:24–01:42 | Markdown/HTML egress, input/output guardrails, sanitization agents, human review | AS-06–08; sink-specific policies, no actual browser attack |
| 01:42–01:47 | Security review vs deterministic tools and hooks | AS-11, 12; independent CI |
| 01:47–02:00 | MCP trust changes, local execution, sandboxing, composition | AS-09; adds transport/OAuth checks and toy data flow |
| 02:00–02:23 | External skills, formatter/checker demonstrations, repository and agent context risks | AS-10, 11; review, pin, provenance and sandbox |
| 02:23–02:30 | Q&A: trust, isolation, providers | AS-11, 13; risk assessment, no provider ranking |

## Additional verified public sources
| Source | Contribution |
| --- | --- |
| [OWASP LLM Top 10 2026](https://genai.owasp.org/top-10-for-llm-applications-2026/) · [2026 release](https://genai.owasp.org/resource/owasp-genai-llm-top-10-2026/) | 2026 risk IDs in AS-13; no 2025 mapping mixed in |
| [OWASP Agentic Top 10 2026](https://genai.owasp.org/top-10-for-agentic-applications-2026/) | ASI mapping and agent risks |
| [OWASP Prompt Injection Prevention](https://cheatsheetseries.owasp.org/cheatsheets/LLM_Prompt_Injection_Prevention_Cheat_Sheet.html) | Direct/indirect input, probabilistic screening limits, output handling, test outcomes |
| [MCP security best practices, 2025-11-25](https://modelcontextprotocol.io/specification/2025-11-25/basic/security_best_practices) | Consent, token audience/passthrough, SSRF, session, local server scope; version-pinned guide |
| [Spring AI tool calling](https://docs.spring.io/spring-ai/reference/api/tools.html) · [ToolContext 2.0.1](https://docs.spring.io/spring-ai/docs/2.0.1/api/org/springframework/ai/chat/model/ToolContext.html) | Trusted non-model context, tool exposure; actual adapter uses framework types |
| [Spring AI structured output](https://docs.spring.io/spring-ai/reference/api/structured-output.html) | Typed mapping, native schema and validation vs domain authorization |
| [Spring Security method authorization](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html) | External authorization and service checks |
| [JDK 25 Mac](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/javax/crypto/Mac.html) | HmacSHA256 JCA contract |

## Evidence strength
The lecture illustrates possible failure classes; its individual model performance/demo claims are not independently validated. Lab asserts code-level invariants with synthetic fixtures and mocked screening, not real provider attack resistance. Architectural notes (actual ingestion parsers/vector filters, KMS/DB, browser CSP, MCP OAuth, OS sandbox, real classifier, model red-team) require separate environment evidence. Source classification and the mapping to our booking case are our interpretation, not verbatim lecture or a comprehensive compliance claim.
