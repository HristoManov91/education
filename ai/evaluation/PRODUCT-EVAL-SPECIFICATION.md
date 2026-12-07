# AI-S35 — product eval evidence contracts

| Contract | Observable evidence | Negative control |
| --- | --- | --- |
| PQ-01 | Exact 12 cases, 6 accepted, both splits and three scenarios in each, policy document ID roster | Family in multiple splits rejected |
| PQ-02 | Actual Dokimos 0.31.0 exact triage on full candidate roster; EvalMetrics confusion for valid booleans | False acceptance, string false, null; 2 malformed retained in total |
| PQ-03 | Existing ReleaseGate receives binary mandatory assessment for each case | Missing case, budget, wrong facts, unapproved retrieval, omitted required phone |
| PQ-04 | Exact semantic criterion roster and required PASS | Missing, duplicate, unexpected, ABSTAIN, ERROR, unapproved N/A; secondary FAIL/ABSTAIN diagnostic |
| PQ-05 | Contact token presence separate from meaning; refused path no RAG | Negated phone instruction and extra digit; retrieval despite refusal |
| PQ-06 | Independent synthetic reviewer/adjudicator records joined to exact judge receipts, per-criterion split calibration | False pass, disagreement, unadjudicated label, abstain/error; undefined denominator |
| TM-01 | Actual SacreBLEU, ROUGE-1/2/L; independent overlap/LCS and controlled BLEU oracle | Negation ranks above supported paraphrase lexically; wrong number and omission |
| TM-02 | Actual pinned pretrained DistilBERT BERTScore P/R/F1; independent hidden-state oracle | Weight hash mismatch blocks, empty response and identity controls, reject truncation |
| LJ-01 | Existing opt-in live test compiles with narrow contradiction/completeness/tone controls | Positive/negative pair per criterion; explicit opt-in and bounded calls; no CI inference |

Java: 6 new named JUnit methods, no skip, original 40 invocations preserved. Text metrics: 4 oracle unit tests and 20 scored pairs, including 12 product answer-stage replays. A pass confirms specified fixture evidence; it does not qualify a real-world model or establish human agreement. CI reports exact named methods, model checksum, versions and JSON metrics. No automatic release of a real product, no database behavior claim.
