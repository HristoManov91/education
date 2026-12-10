# AS-06 · Structured Outputs & Secure Output Handling (P1)

## Казус
Моделът връща booking proposal като JSON или генерира Markdown за browser. Valid JSON може да е семантично невалиден или да поиска чужда резервация. Markdown/HTML с remote image може да предизвика browser request и да разкрие данни дори без JavaScript. Не изпращай secrets към renderer или LLM.

Раздели три слоя: syntax/schema → domain invariants → authorization. Strict parser: reject unknown fields, duplicates, size/depth limits, missing/invalid enum/ID. Spring AI 2.0.1 entity mapping дава typed object; provider-native schema и validation/retries са допълнителни reliability options (провери provider support). Schema compliance не е entitlement. [BoundaryPolicies.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BoundaryPolicies.java) validate е post-decode domain validation, не JSON parser.

Output handling е sink-specific: HTML text node escaping; ако Markdown е нужен, използвай maintained parser/sanitizer, disable raw HTML, remote images/automatic links, restrict allowed protocols/destinations, CSP като defense-in-depth; не смесвай escaping за HTML, attribute, JS или URL. SQL → parameterized statement; command → fixed tool/typed args, без shell; URLs → explicit allowlist плюс SSRF safeguards. Server-side redaction и data minimization преди generation са по-силни от постфилтър. [BoundaryPolicies.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BoundaryPolicies.java) htmlText е само text-node escape; не се подава към Markdown renderer.

## Decision cards
Strict schema + domain validation: за machine-consumed outputs; за свободен текст няма нужда от rigid business schema, но safe render остава. Печелим explicit contract, губим retry latency/compatibility; алтернатива fixed form or deterministic parser. Plain text renderer: когато не е нужна богата визуализация, най-малко attack surface; губим formatting. Rich renderer изисква security integration tests, не само regex. Не използвай arbitrary output като executable code.

## Evidence
[SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java): malformedModelArgumentsRejected, htmlTextEscapesMarkup, foreign authorization. HTML escaping test е чиста функция; не доказва CSP или browser network suppression. Strict JSON parser integration и actual browser tests остават production follow-up. [Spring AI structured output](https://docs.spring.io/spring-ai/reference/api/structured-output.html).

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)

## Natural language query extension

[NLQ-01–09](../retrieval/natural-language-query/README.md) — actual Spring AI extraction into bounded typed DSL, explicit reviewed filters and real PostgreSQL Specification/QueryDSL parity. This material remains canonical for its own contracts. No live model or Oracle runtime.

## AI-S41 — residual boundary controls

[AS-SBX-09](sandbox/09-RESIDUAL-ATTACK-PATHS.md) adds actual Chromium evidence for fixed local image loading, constrained Markdown, escaping and CSP. No universal sanitizer proof.

## AI-S45 — secure extraction and fidelity

[AS-15](15-SECURE-EXTRACTION.md) adds actual strict Jackson parsing and structural checks (duplicate, unknown, missing fields, types and bounds), followed by real Jakarta Validation and independent financial arithmetic. Valid syntax/domain does not establish source fidelity.
