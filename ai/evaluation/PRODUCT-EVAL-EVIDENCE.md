# AI-S35 — source and evidence map

Reviewed 2026-12-07. [Erin Pacquetet — Measuring the Unmeasurable: Evaluating Generative AI in Practice](https://www.youtube.com/watch?v=Qdn-I3q50Ww), Devoxx. Exact supplied English auto-generated SRT reopened: 89,470 characters; 1,228 cues; 00:00:01.964–00:40:32.753. No full transcript copied. The source is a methodology lecture with an illustrative customer-facing insurance RAG chatbot, not a released benchmark or independently reproduced production system. No original executable repo confirmed.

| Approximate interval | Source contribution | Canonical destination |
| --- | --- | --- |
| 00:01–09:00 | POC-to-production trust, flexibility vs control, three-step eval | AE-01, AE-10 |
| 09:00–12:00 | Ideal, realistic, adversarial inputs | AE-02, AE-08 |
| 12:00–15:43 | Output vs operational quality; triage boolean then Q&A RAG, illustrative 60% | AE-03, AE-05, AE-12 |
| 15:43–25:23 | Four quality pillars, product constraints, multiple good answers, renter insurance example, dataset as business contract | AE-12 |
| 25:23–28:40 | Four metric families, similarity is not quality | AE-11, AE-04 |
| 28:40–33:00 | Narrow contradiction judge, human alignment | AE-04, AE-12 |
| 33:00–36:30 | Case-specific mandatory and secondary metrics | AE-12, AE-10 |
| 36:30–40:32 | Guidelines ↔ dataset, metrics/thresholds, pipeline ↔ human calibration, continuous maintenance | AE-12, AE-09/10 |

## Engineering extensions, sources and limitations

- [BLEU](https://aclanthology.org/P02-1040/), [ROUGE](https://aclanthology.org/W04-1013/), [BERTScore](https://openreview.net/forum?id=SkeHuCVFDr), [BERTScore v0.3.13 implementation](https://github.com/Tiiiger/bert_score/tree/v0.3.13), [SacreBLEU](https://github.com/mjpost/sacrebleu), [rouge-score 0.1.2](https://pypi.org/project/rouge-score/0.1.2/). Source calls these semantic metrics; lexical n-gram/LCS versus contextual matching distinction is our technical clarification. No paper benchmark reproduced.
- [DistilBERT pinned revision](https://huggingface.co/distilbert/distilbert-base-uncased/tree/12040accade4e8a0f71eabdb258fecc2e7e948be) and [safetensors file SHA-256](https://huggingface.co/distilbert/distilbert-base-uncased/blob/12040accade4e8a0f71eabdb258fecc2e7e948be/model.safetensors), 5e3f1108e3cb34ee048634875d8482665b65ac713291a7e32396fb18f6ff0063. Layer 5, no IDF/rescaling, CPU. English model; no general multilingual claim. Runtime pins and actual output evidence in dedicated workflow, no silent fallback to random weights.
- [Existing Dokimos 0.31.0](https://github.com/dokimos-dev/dokimos/tree/v0.31.0), Java 25; AE-03 and AE-04 own framework and calibration basics. Actual default deterministic framework; authored judge and answer replay only. Live specialized grader is opt-in and compile-only.
- [AE-12](12-PRODUCT-QUALITY-RUBRICS.md): separate fictional policy, reference cases, typed replay, reviewed-label receipts and judge observations; independent exact per-case roster and existing release adapter. All labels, business expectations and cases are synthetic; no measured human participants, insurance/legal guidance, live database, LLM or cloud calls. The lecture's French insurance statements and illustrative 60%, 91%, 93% scores are not our test results.
- [CI](../../.github/workflows/product-ai-evaluation.yml), [specification](PRODUCT-EVAL-SPECIFICATION.md), [text metric lab](lab/text-metrics/README.md). PR status and actual reports establish execution.
