# Independent contracts — AI-S45

| ID | Contract | Evidence |
| --- | --- | --- |
| EX-01 | Pre-model input admission; actual input guard denies before extractor call | GuardrailPipelineTest |
| EX-02 | Bouncer allowed/denied/unknown/error; false negative cannot override later guard | GuardrailPipelineTest |
| EX-03 | Actual output guard detects literal synthetic canary; no retry or leaked audit | GuardrailPipelineTest |
| EX-04 | Strict JSON actual parser, exact fields/types, bounds, no duplicate or trailing tokens | InvoiceValidationTest |
| EX-05 | Actual Jakarta provider + Clock and nested line constraints | InvoiceValidationTest |
| EX-06 | Explicit money policy, exact arithmetic, allowed normalization, duplicate lines | InvoiceValidationTest |
| EX-07 | Only recoverable format/business failures consume bounded correction attempts | GuardrailPipelineTest |
| EX-08 | Exact source digest and complete independently reviewed facts mandatory | GuardrailPipelineTest / ConsensusMirrorTest |
| EX-09 | Whole-record consensus over frozen unique roster; no missing/error denominator shrink | ConsensusMirrorTest |
| EX-10 | Stability separate from accuracy, per-field and whole-record counts | ConsensusMirrorTest |
| EX-11 | Mirror round-trip and missing/changed/unsupported facts; advisory score cannot override | ConsensusMirrorTest |
| EX-12 | Typed verdict with accepted data only on success; no payment capability; sanitized trace | GuardrailPipelineTest |

Fixtures only. No live model or provider, actual payment, automatic promotion, external DB or universal security claim.
