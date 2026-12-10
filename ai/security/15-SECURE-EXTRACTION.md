# AS-15 — Secure LLM extraction and deterministic business validation

P1 · **SEC-EXTRACTION**. AI-S45 — [Rustam Mehmandarov, Taming the Chaos: Security and Predictability in LLM Powered Applications](https://www.youtube.com/watch?v=vNeyNkeU4ms), 04:15–33:55, 37:50–41:10. [Lab](extraction-lab/LAB.md) · [Source map](extraction-lab/SOURCES-AND-EVIDENCE.md) · [Contracts](extraction-lab/SPECIFICATION.md). Extend [AS-02](02-PROMPT-INJECTION.md), [AS-06](06-STRUCTURED-OUTPUT.md), [AS-07](07-GUARDRAILS-APPROVAL.md) and [AS-08](08-SECURE-ORCHESTRATION.md), not a new security module.

## The five stages of LLM grief

The speaker uses a fictional business processing invoice text, not OCR, fraud detection or a real payment system. Honeymoon: an AI Service maps raw text into an invoice object; structured output is not validation. Attack: input/output guards, canary, sandwiching and a smaller intent model. Hallucination: deterministic validation, normalization, tools and restricted calculation. Bargaining: bounded correction using errors. Council: agreement and stability, then typed outcomes. Bonus: the Mirror Test ([AE-13](../evaluation/13-CONSENSUS-STABILITY-MIRROR.md)). The talk explicitly disclaims perfect security or predictability.

## Defense in depth

```mermaid
flowchart TD
 D[Untrusted document text] --> I[Bounded input and classification]
 I --> B[Bouncer: advisory exact route]
 B -->|extract| X[AI Services: input and output guards]
 X --> J[Strict JSON structure]
 J --> V[Jakarta + deterministic financial rules]
 V --> F[Independently reviewed source facts]
 J -->|repairable format| R[Budgeted correction]
 V -->|repairable business error| R
 R --> X
 F --> A[ACCEPTED extraction only]
 F --> H[NEEDS_REVIEW]
 I -->|security refusal| N[REJECTED]
 X -->|security refusal| N
 B -->|unknown or unavailable| H
 A --> P[Separate authorization and approval / existing durable workflow]
```

Source text is data even if it contains instructions. Sandwiching can clarify intent, not create a security boundary. The speaker's keyword and brace checks are deliberately naive teaching examples. Our synthetic marker check is likewise not a universal injection/PII detector; production needs approved recipients, data classification and minimization before inference, authorization and safe sinks. Canary is a unique harmless tripwire, never a real credential. Detect literal exposure at the observed output boundary, emit a bounded reason code and reject without further calls; a missing marker does not establish safety. The provider has already seen the marker; other channels, transformations and leakage paths remain outside the check.

A Bouncer can classify with a cheaper model before the expensive extraction. Exact labels DATA_EXTRACTION, MALICIOUS_INJECTION, UNKNOWN are our local contract; malformed, failed or unknown classifier results do not authorize an extraction. Evaluate false negatives, false positives and error accounting independently ([PST-07](../evaluation/probabilistic-security/07.md)). A false negative does not grant tool authority. In the new lab both classifier and extractor use actual LangChain4j 1.22.0 AI Services with a scripted ChatModel, no live inference. The extractor runs real InputGuardrail and OutputGuardrail checks, including fatal rejection of a canary and no configured tools. AI Services checks do not automatically wrap a direct ChatModel call or all intermediate/tool outputs. Configure framework output retries to zero; the trusted outer loop owns the exact extraction-call budget. Do not retry security refusals or transport errors; retry only fixed enumerated repairable validation failures, with minimal feedback. No untrusted exception string or candidate is fed back as authority. Input checks precede any model call; no model, token or prompt logs in this teaching pipeline.

## Syntax, structural contract, domain and source

Use actual Jackson parsing with duplicate detection, bounded length/nesting/numeric lexemes, trailing-token rejection and an exact field/type roster at each object. This is a strict structural contract implemented in code, not a general JSON Schema validator or proof of provider-native constrained decoding. Reject numeric strings, exponents, unknown keys, null elements, ambiguous dates and oversized values. Do not silently discard or round unknown model data. Use real Jakarta Validation (Hibernate Validator, not Hibernate ORM) for constraints and cascaded items, with an injected Clock. Business arithmetic independently checks net sum, tax and total.

Our fictional invoice contract uses EUR/USD only, unique line IDs, integer quantities, exact two-decimal money, rates 0 or 0.20, tax rounded HALF_UP once on the net, an explicit amount bound, no credit notes or currency conversion, date not future and not older than two years at a fixed clock. Those are synthetic local policy choices, not tax law or a universal invoice format. Normalize only explicitly allowed representation variations (trim IDs, uppercase currency, trailing zeros, stable line ordering); reject excess nonzero precision. Use BigDecimal and bounded operands, not floating-point or model arithmetic. A fixed deterministic calculator is preferable to executing arbitrary generated code. The optional tiny arithmetic exercise accepts only an enumerated operation and bounded operands, not an expression language or arbitrary code. All tools/side effects remain outside this extraction AI Service.

A mathematically consistent invoice can still be fabricated. Bind independently reviewed facts to the exact original document digest and verify every required fact, including each line and currency. No approved source evidence -> NEEDS_REVIEW. The source fact roster is separately supplied trusted teaching evidence; its hash is not reviewer authentication. This is not OCR, semantic parsing of arbitrary PDFs, vendor/account verification or fraud detection. [AE-13](../evaluation/13-CONSENSUS-STABILITY-MIRROR.md) owns consensus and round-trip proof.

## Operational verdict and transaction boundary

ACCEPTED means the narrow extraction is valid and faithful to the reviewed source, not approved for payment. NEEDS_REVIEW holds unverified data; REJECTED blocks unsafe/unavailable extraction. The lab returns accepted data only for ACCEPTED, plus fixed reason and sanitized trace counters; it has no payment, write, MCP, shell or code-execution capability. A production review queue needs separate authenticated access, exact revision binding, secure storage and authorization. Keep external inference outside any database transaction. Use [ACA-06](../agentic-systems/clean-architecture/06-GUARDRAILS-TRANSACTIONS.md) and [AA-08](../agentic-systems/08-DURABLE-WORKFLOWS.md) for actual PostgreSQL transactional inbox/effect/outbox and separate approval; Oracle needs engine-specific locking, NUMBER precision, DDL and retry tests (see AA-08). No new database runtime in AS-15.

Practice: predict the call counts and verdict for a denied input, classifier error, malformed JSON, arithmetic mismatch, canary, valid-but-unfaithful invoice and missing source review. Verify actual scripted calls and independently labeled expectations. In a real deployment additionally cap wall-clock time, transport retries, token cost and parallel requests; the fixture bounds call count only.

## AI-S46 — runtime debugger evidence

[BBA-11](../agentic-development/build-the-builder/11.md) demonstrates real runtime BigDecimal scale observation and ordinary cents-normalized stream regression. BigDecimal equality includes scale; compareTo is numeric. Exact currency policy is domain-specific; no silent rounding or change to the extraction contract.

### AI-S50 — Embedded enterprise execution

[AA-20](../agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Independent source verification, immutable artifact identity and current version before an extracted proposal becomes a business fact.
