# Actual text similarity lab (AI-S35 / AE-11)

Uses the existing Evaluation module's fictional product references and observed answer replays. Not a new teaching module. [Theory](../../11-TEXT-SIMILARITY-METRICS.md) · [Product rubric](../../12-PRODUCT-QUALITY-RUBRICS.md).

Python 3.12; torch 2.7.1+cpu; [requirements](requirements.txt) pin primary libraries. Download only official DistilBERT config/tokenizer/safetensors at a fixed revision; verify SHA-256 before inference. No provider API or remote code; the script switches to offline model loading after download. Report resolved packages and model file digests. Network is needed for dependency/model download; inference is local. English tokenization/model; no claim about Bulgarian.

From this directory in a disposable virtual environment:

```bash
python -m pip install torch==2.7.1+cpu --index-url https://download.pytorch.org/whl/cpu
python -m pip install -r requirements.txt
python -m unittest -v test_text_metrics
python text_metrics.py --download --model-dir /tmp/ai-s35-distilbert --out ../target/product-eval/text-metrics.json
```

Rerun without --download using verified local model files. The 268 MB weights are not committed. CI checks eight controlled examples, twelve answer-stage replay text pairs and independent lexical/contextual calculations. BERTScore identity and empty cases are controls; semantic score is not a calibrated judge. The script prints real metrics and records configuration and report. Never substitute fabricated scores if weight acquisition fails.

Read the negation, precise paraphrase, number and missing-condition rows. Report BLEU on 0–100 vs ROUGE/BERTScore raw scales; do not average different quantities. Supported paraphrase may have lower similarity; a wrong answer can score highly. The Java mandatory rubric is not driven by these scores.
