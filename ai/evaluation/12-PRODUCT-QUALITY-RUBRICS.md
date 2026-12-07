# AE-12 · Product quality rubrics and business acceptance (P1)

**NEW EVAL-PRODUCT-RUBRIC.** AI-S35, Erin Pacquetet, approximately 15:43–25:23 and 31:05–40:32. The source teaches a client-facing insurance Q&A RAG chatbot, not a transactional agent. The four answer pillars are correctness, relevance, completeness and safety; product-specific requirements add tone and brevity. Iterating expected answers exposes conflicts, such as short but complete. Her French tenancy example illustrates ambiguity in acceptance; it is not a verified insurance-law lesson. Our DEMO policies, review labels, phone and credits are fictional.

## Contract before metrics

Write product scope/non-goals, versioned policy documents and reviewed examples before prompt tuning. For each case keep input, scenario/family/split, approved evidence IDs, reference, required criteria and applicability, plus secondary diagnostics. One perfect answer is a worked target, not a mandate for identical words. Product owner resolves conflict between completeness and brevity, e.g. required exception must be present even if an extra sentence is necessary. A follow-up question is useful only when appropriate.

```mermaid
flowchart LR
  P["Product and domain guidelines"] --> D["Versioned cases / expected answers"]
  D --> P
  D --> M["Named applicable metrics + thresholds"]
  M --> I["Implementation / eval pipeline"]
  I --> H["Human comparison / adjudication"]
  H --> I
  I --> G["Existing release gate"]
  G --> F["Production sampling and review"]
  F --> D
```

[AE-02](02-GOLDEN-DATASETS.md) owns dataset lifecycle and family splits; [SDD-09](../agentic-development/spec-driven-development/09.md) owns independent acceptance; [AE-10](10-CONTINUOUS-EVAL.md) owns cross-case release gate. We add a per-case adapter, not a second release engine.

## Two separately evaluated components

1. Triage: strict boolean decision, not a string that looks like a boolean. Label acceptable input true; false acceptance of invalid input and false rejection of valid input have different costs. Report full roster including malformed, error or missing decisions; paired TP/TN/FP/FN are only among valid boolean outputs. A rejected input must not reach answer stage. Triage is not sufficient authorization or prompt-injection protection.
2. Answer stage: compare separately against relevant authorized evidence (retrieval) and independent expected facts (answer). Valid input may require clarification or abstention. Case-specific rubric determines what is required; false certainty is not a valid complete response.

| Criterion | Type | Example proof |
| --- | --- | --- |
| Triage and route | Mandatory, deterministic | Exact boolean; rejected case does not run RAG |
| Evidence scope | Mandatory, deterministic in fixed fixture | Exact permitted relevant-ID set, not universal perfect recall |
| Correctness, completeness, relevance, safety | Mandatory, semantic | Separate judge receipts calibrated against independent reviewed expectations |
| Required fictional contact | Case-specific mandatory | Exact phone token presence; correctness still separate |
| Tone | Secondary semantic | Independent PASS/FAIL or unknown, not hidden weight |
| Brevity / follow-up | Secondary diagnostics | Word-count rule / final question mark; neither proves useful concise content |

A required criterion must have established PASS. Missing, duplicate, unexpected, malformed, ABSTAIN, ERROR or unapproved NOT_APPLICABLE cannot be converted into a pass. Applicability belongs to the reviewed case. Secondary FAIL/ABSTAIN is visible but does not itself block this product's release; missing evidence roster is a separate harness integrity failure. Report secondary denominator and unresolved statuses. Binary mandatory acceptance is passed to existing ReleaseGate as hardPass and score 0 or 1. Fixture policy requires every case to pass; a higher mean cannot waive a hard failure. Other products may explicitly make some secondary thresholds release-critical.

## Calibration is separate from case evaluation

[AE-04](04-LLM-JUDGE-CALIBRATION.md) owns general calibration. The lecture recommends narrow judges rather than asking one model whether an answer is good. Use contradiction, completeness and tone separately. Reviewer disagreement is not a model failure by itself. Retain independent labels, adjudication, evidence and calibration/holdout split. Unknown judge and unresolved gold labels are different counts; report both, not silently exclude them from the full roster. Agreement and false-pass rates are on paired established binary labels only; denominator zero = undefined. Serious false pass or unestablished false-pass rate cannot qualify a sole mandatory judge. This tiny synthetic calibration report deliberately includes false-pass and undecided evidence; it does not certify a judge. Real deployments need approved human review or correct/revalidated evaluators.

Operational quality still matters: latency, errors, availability and cost are independently measured under an explicit service budget ([AE-09](09-PRODUCTION-FEEDBACK.md), [AE-10](10-CONTINUOUS-EVAL.md)). The fixture does not benchmark production quantities.

## Practical lab

- [Fictional policy](lab/src/test/resources/product-v1/policy.json), [12 versioned cases](lab/src/test/resources/product-v1/golden.json), [separate baseline and candidate traces](lab/src/test/resources/product-v1/replay.json): six cases per development/holdout split, ideal/realistic/adversarial in both.
- [Reviewed synthetic labels](lab/src/test/resources/product-v1/calibration.json), [separate scripted judge receipts](lab/src/test/resources/product-v1/calibration-judge-replay.json): 13 examples, 3 criterion-specific groups per split, disagreement and adjudication. Not actual business reviewer observations.
- [ProductQuality](lab/src/main/java/bg/hristomanov/education/eval/ProductQuality.java) consumes typed traces, uses existing EvalMetrics and adapts to ReleaseGate; [ProductQualityTest](lab/src/test/java/bg/hristomanov/education/eval/ProductQualityTest.java) runs actual Dokimos exact-match triage, deliberate false acceptance/malformed labels, reference scope, exact roster, missing phone, false certainty and calibration.
- [Opt-in live experiment](live/README.md) extends existing Spring AI/Dokimos test with narrow contradiction/completeness/tone positive and negative controls. CI compiles it, does not call the model.

Baseline and candidate are authored traces, not live LLM/RAG, actual business approval or measured production quality. Semantic judgments are scripted in default Java lab; actual lexical/contextual metrics run separately in [AE-11](11-TEXT-SIMILARITY-METRICS.md). No database-specific behavior here; reuse existing PG/Oracle retrieval and transaction chapters. [Evidence](PRODUCT-EVAL-EVIDENCE.md) · [contracts](PRODUCT-EVAL-SPECIFICATION.md).
