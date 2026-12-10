# AI-S45 — sources and evidence

[Lecture: Taming the Chaos — Rustam Mehmandarov](https://www.youtube.com/watch?v=vNeyNkeU4ms). Exact supplied auto-generated SRT reopened 2026-12-10: 84,639 characters/bytes, 1,179 cues, 00:00:03.274–48:35.319. Captions misrecognize LangChain4j, Jakarta, council, canary and Ollama. Approximate ranges.

| Time | Conference observation | Placement |
| --- | --- | --- |
| 04:15–08:34 | Five stages and fictional invoice, structured output not validation | AS-15 |
| 08:40–14:25 | Simple input, length, PII, canary and format checks | AS-15; AS-02/06 |
| 14:29–18:50 | Sandwiching and defense limitations | AS-15; AS-02 |
| 18:53–24:58 | Bouncer, layered defenses and structural format/schema | AS-15 |
| 25:09–27:05 | Deterministic business rules and normalization | AS-15 |
| 27:07–32:57 | Function calling, expression/code execution and MCP | AS-15 (fixed functions only) |
| 33:00–33:55 | Feedback and bounded correction | AS-15 |
| 33:56–37:46 | Council, agreement, repeated runs, temperature/seed | AE-13 |
| 37:50–41:10 | Typed outcomes, goal contracts, observability | AS-15; ACT |
| 41:11–42:48 | Mirror reconstruction and comparison | AE-13 |
| 43:14–48:35 | Summary, original repo and optional local Ollama | AS-15/AE-13 |

[Original companion repository](https://github.com/mehmandarov/llm-security-and-predictability), inspected POM blob e7072e7e75e1c18aaa6842d96b5ff071703e480a (Java25, LangChain4j 1.22.0, HV 9.1.5.Final), [StrictValidator](https://github.com/mehmandarov/llm-security-and-predictability/blob/main/src/main/java/com/mehmandarov/llmvalidation/chapter3_validation/StrictValidator.java), [SafeExtractionPipeline](https://github.com/mehmandarov/llm-security-and-predictability/blob/main/src/main/java/com/mehmandarov/llmvalidation/chapter5_consensus/SafeExtractionPipeline.java), [MultiModelConsensus](https://github.com/mehmandarov/llm-security-and-predictability/blob/main/src/main/java/com/mehmandarov/llmvalidation/chapter5_consensus/MultiModelConsensus.java) blob b69519176c80a63e64b5491a2e1ad0a15b64682a, [StabilityAnalyzer](https://github.com/mehmandarov/llm-security-and-predictability/blob/main/src/main/java/com/mehmandarov/llmvalidation/chapter5_consensus/StabilityAnalyzer.java), [MirrorVerifier](https://github.com/mehmandarov/llm-security-and-predictability/blob/main/src/main/java/com/mehmandarov/llmvalidation/chapter6_bonus_mirror/MirrorVerifier.java) blob 56fdb423bf7861aca231e884a815fe28c41fdf23. Evolving default branch, not necessarily stage revision. Original project GPLv3; no original code, slides or transcripts copied. No original tests or Ollama run. The whole-record quorum, fixed source fact oracle, safe typed reasons, Clock, strict JSON and bounded calculator are independent adaptations.

Tagged framework source inspected: [InputGuardrail 1.22.0](https://github.com/langchain4j/langchain4j/blob/1.22.0/langchain4j-core/src/main/java/dev/langchain4j/guardrail/InputGuardrail.java), [OutputGuardrail](https://github.com/langchain4j/langchain4j/blob/1.22.0/langchain4j-core/src/main/java/dev/langchain4j/guardrail/OutputGuardrail.java), [OutputGuardrailsConfig](https://github.com/langchain4j/langchain4j/blob/1.22.0/langchain4j-core/src/main/java/dev/langchain4j/guardrail/config/OutputGuardrailsConfig.java), [AiServices](https://github.com/langchain4j/langchain4j/blob/1.22.0/langchain4j/src/main/java/dev/langchain4j/service/AiServices.java), [guardrails docs](https://docs.langchain4j.dev/tutorials/guardrails/). [Jakarta Validation](https://jakarta.ee/specifications/validation/), [Hibernate Validator](https://hibernate.org/validator/), [Jackson](https://github.com/FasterXML/jackson-core), [BigDecimal Java25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/math/BigDecimal.html), [OWASP prompt injection](https://genai.owasp.org/llmrisk/llm01-prompt-injection/), [excessive agency](https://genai.owasp.org/llmrisk/llm06-excessive-agency/). Not current-version claims. No actual provider reliability, cost, prompt-injection attack reproduction or financial correctness outside the fixed domain contract.

Version alignment: [LangChain4j parent 1.22.0](https://github.com/langchain4j/langchain4j/blob/1.22.0/langchain4j-parent/pom.xml) pins Jackson BOM 2.22.1; the isolated lab aligns it. [Hibernate Validator 9.1 releases](https://hibernate.org/validator/releases/9.1/) confirms the original companion's 9.1.5.Final release. No claim these are the latest versions.
