# AI-S45 — Secure extraction, consensus and mirror lab

[AS-15](../15-SECURE-EXTRACTION.md) · [AE-13](../../evaluation/13-CONSENSUS-STABILITY-MIRROR.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md).

Standalone Java 25/Maven module, LangChain4j 1.22.0 AI Services with actual input/output guardrail APIs and scripted ChatModel; Jackson 2.x strict parsing; Hibernate Validator 9.1.5.Final (actual Jakarta provider, ParameterMessageInterpolator without EL); JUnit 5.12.2. No change to root reactor/dependencies. All invoice examples, identities, expected facts, guardrail markers and model outputs are synthetic. No external provider, Ollama, paid inference, real invoice/payment, DB, MCP or arbitrary generated-code execution.

```bash
mvn -B -ntp -f ai/security/extraction-lab/pom.xml clean test
python3 ai/security/extraction-lab/verify_inventory.py
```

CI is authoritative for runtime evidence. Actual model calls here mean calls to the scripted ChatModel adapter in the genuine framework, not provider inference. Strict JSON parser/field checks are not a full JSON Schema engine; canary and marker checks are narrow literal controls, not security certification. Outer extraction call budget is fixed; no live provider deadline/token/monetary budget. Source review is a trusted synthetic input with independent literal facts, not authenticated production evidence or OCR. Mirror is deterministic reconstruction, not a live semantic judge. No financial operation exists in this module. Existing durable approval and engine-specific DB labs remain canonical.
