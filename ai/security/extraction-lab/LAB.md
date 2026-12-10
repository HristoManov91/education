# AI-S45 — Secure extraction, consensus and mirror lab

[AS-15](../15-SECURE-EXTRACTION.md) · [AE-13](../../evaluation/13-CONSENSUS-STABILITY-MIRROR.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md).

Standalone Java 25/Maven module, LangChain4j 1.22.0 AI Services with actual input/output guardrail APIs and scripted ChatModel; Jackson BOM 2.22.1 (aligned with the LangChain4j 1.22.0 parent) strict parsing; Hibernate Validator 9.1.5.Final (actual Jakarta provider, ParameterMessageInterpolator without EL); JUnit 5.12.2. No change to root reactor/dependencies. All invoice examples, identities, expected facts, guardrail markers and model outputs are synthetic. No external provider, Ollama, paid inference, real invoice/payment, DB, MCP or arbitrary generated-code execution.

```bash
mvn -B -ntp -f ai/security/extraction-lab/pom.xml clean test
python3 ai/security/extraction-lab/verify_inventory.py
```

CI is authoritative for runtime evidence. Actual model calls here mean calls to the scripted ChatModel adapter in the genuine framework, not provider inference. Strict JSON parser/field checks are not a full JSON Schema engine; canary and marker checks are narrow literal controls, not security certification. Outer extraction call budget is fixed; no live provider deadline/token/monetary budget. Source review is a trusted synthetic input with independent literal facts, not authenticated production evidence or OCR. Mirror is deterministic reconstruction, not a live semantic judge. No financial operation exists in this module. Existing durable approval and engine-specific DB labs remain canonical.

## Evidence map

| Family | Named JUnit methods |
| --- | ---: |
| [Strict parser, real Jakarta provider, money policy](src/test/java/edu/extraction/InvoiceValidationTest.java) | 9 |
| [Actual AI Services guards, bounded pipeline, typed verdicts](src/test/java/edu/extraction/GuardrailPipelineTest.java) | 14 |
| [Quorum, stability, independent mirror and source binding](src/test/java/edu/extraction/ConsensusMirrorTest.java) | 11 |
| Total | 34 |

[SecureExtraction](src/main/java/edu/extraction/SecureExtraction.java) owns the bounded pipeline; [StrictInvoiceJson](src/main/java/edu/extraction/StrictInvoiceJson.java), [InvoicePolicy](src/main/java/edu/extraction/InvoicePolicy.java), [Agreement](src/main/java/edu/extraction/Agreement.java) and [SourceVerification](src/main/java/edu/extraction/SourceVerification.java) separate syntax, domain constraints, quorum and fidelity. Quorum operates on pre-screened receipts, and verifiedQuorum additionally requires the exact source review. It does not run extra models or verify security attestations. Source review completeness and identity are trusted inputs, not inferred from a hash. Test-only ScriptedModel captures request objects to assert actual call counts; application audit contains only fixed events and counters. Real provider/framework logging, tracing, prompt retention, timeouts and transport retries require separate review. CI requires all 34 named cases and no skipped/error/failure receipts.

This standalone lab uses LAB.md rather than README.md at this depth so curriculum module discovery indexes the existing AS and AE modules only. No change to the curriculum verifier.
