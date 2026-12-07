# AE-11 · Text similarity metrics — BLEU, ROUGE and BERTScore (P1)

**NEW EVAL-TEXT-METRICS.** AI-S35, Erin Pacquetet, approximately 25:23–28:40. The talk groups BLEU, ROUGE and BERTScore as semantic metrics and warns that similarity is not quality. The technical distinction and executable comparisons below are our extension. See [AE-03](03-DETERMINISTIC-DOKIMOS.md) for exact matching and [AE-05](05-RAG-EVALUATION.md) for grounding, correctness and retrieval.

## What each metric measures

| Metric | Mechanism | Lab configuration |
| --- | --- | --- |
| BLEU | Clipped n-gram precision, geometric mean, brevity penalty | SacreBLEU 2.5.1; 0–100; 13a tokenizer; exponential smoothing; effective order for sentence scores |
| ROUGE-1/2 | Unigram/bigram overlap, precision, recall and F1 | rouge-score 0.1.2; English tokenizer, no stemming; 0–1 |
| ROUGE-L | Longest common subsequence, not necessarily contiguous | Same library, P/R/F1 |
| BERTScore | Greedy maximum cosine matches between contextual token embeddings | bert-score 0.3.13; pinned English DistilBERT layer 5; no IDF, no baseline rescaling; raw cosine-based scores |

For BLEU-4, p_n is clipped matching candidate n-grams divided by candidate n-grams of order n. For single reference length r and candidate length c > 0, BP = exp(min(0, 1 − r/c)). Without smoothing, a zero precision makes the geometric mean zero. BLEU = BP × exp(sum(log(p_n))/4), commonly displayed multiplied by 100. Corpus BLEU pools counts before computing the score, not a mean of sentence BLEU. Record both signatures. Effective order and smoothing for short sentences change the result.

ROUGE-N uses multiset intersection rather than distinct word sets. Precision = overlap / candidate count; recall = overlap / reference count; F1 is their harmonic mean. For ROUGE-L use longest common subsequence length. The library returns zero for empty inputs; no-answer should be evaluated separately. These are not retrieval metrics over document IDs.

BERTScore encodes tokens, computes pairwise normalized cosine, averages best reference matches for each candidate token (P) and best candidate matches for reference tokens (R), then F1 = 2PR/(P+R). Encoder/layer, tokenizer, IDF, special-token weighting, truncation and baseline rescaling matter. Raw scores may be negative; not probabilities. The independent oracle follows the pinned implementation's special-token behavior (zero aggregation weight but available match targets).

```mermaid
flowchart LR
  R["Reviewed reference"] --> T["Tokenize"]
  C["Candidate answer"] --> T
  T --> N["Clipped n-grams / LCS"]
  T --> B["Contextual token vectors"]
  N --> X["BLEU / ROUGE"]
  B --> Y["Greedy cosine P/R/F1"]
  X --> D["Diagnostics only"]
  Y --> D
  R --> H["Independent facts and product rubric"]
  C --> H
```

## Counterexamples and use

Synthetic DEMO covers a fire loss only when reported within 30 days. Changing "covers" to "never covers" or 200 demo credits to 2000 can retain substantial overlap while reversing meaning. A valid paraphrase can have lower lexical similarity than an invalid answer. A short answer can omit a condition. BERTScore is not contradiction detection, entailment, safety or source verification. A month is not necessarily exactly 30 days; the lab distinguishes a loose paraphrase from the precise supported one.

Use similarity to investigate text-generation regressions or translation/summarization with appropriate references. Do not select an insurer-facing answer by BLEU/ROUGE/BERTScore or apply universal thresholds. For fixed numbers, IDs or phrases prefer deterministic checks; open semantic criteria need [AE-04](04-LLM-JUDGE-CALIBRATION.md) and [AE-12](12-PRODUCT-QUALITY-RUBRICS.md). Compare fixed case/slice/version roster. No Bulgarian performance claim from an English-only model.

## Executable evidence

[Text metrics lab](lab/text-metrics/README.md) runs eight controlled examples and twelve answer-stage replays, checks exact pretrained safetensors SHA-256, rejects overlength inputs instead of silent truncation, compares lexical metrics to independent multiset/LCS/BLEU formulas and contextual P/R/F1 on one negation pair to direct Transformers hidden-state cosine. Weight download only; inference local and offline. No LLM judge, fine-tuning, provider or production benchmark.

References: [BLEU, 2002](https://aclanthology.org/P02-1040/), [ROUGE, 2004](https://aclanthology.org/W04-1013/), [BERTScore, ICLR 2020](https://openreview.net/forum?id=SkeHuCVFDr), [BERTScore v0.3.13](https://github.com/Tiiiger/bert_score/tree/v0.3.13), [SacreBLEU](https://github.com/mjpost/sacrebleu), [ROUGE library](https://pypi.org/project/rouge-score/0.1.2/), [pinned DistilBERT](https://huggingface.co/distilbert/distilbert-base-uncased/tree/12040accade4e8a0f71eabdb258fecc2e7e948be). [AI-S35 evidence map](PRODUCT-EVAL-EVIDENCE.md).
