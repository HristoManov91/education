# NotebookLM — Eval-Driven Development (BG audio)

Добави лекцията или предоставения SRT, evidence map, главите и lab README/code. Следвай [общия NotebookLM prompt](../../docs/NOTEBOOKLM-TECHNICAL-AUDIO-PROMPT.md).

Направи задълбочен технически аудио урок на български за Java backend Mid+ → Senior. Запази technical terms. Използвай conference assistant като общ казус. Обясни защо TDD/JUnit не изчезват, как се строи eval pyramid, golden datasets, deterministic vs judge, calibration/false pass, RAG retrieval vs generation, tool trace vs actual side effects, multi-turn schedule, security, production feedback, CI/cost. Включи схемите, overlap/parking/past session counterexamples и практическите тестове; отдели source claims от нашата адаптация и offline replay от live model. Не измисляй live scores или production guarantees; оценките 0.62/0.95 са демонстрационни от лекцията. За всяка техника problem, when/not, gains/cost, simpler alternative, evidence. Накрая 10 диагностични въпроса с pause за отговор.

[Sources](SOURCES-AND-EVIDENCE.md).
## AI-S35 supplement

Include [AE-11](11-TEXT-SIMILARITY-METRICS.md), [AE-12](12-PRODUCT-QUALITY-RUBRICS.md), [source map](PRODUCT-EVAL-EVIDENCE.md), [contracts](PRODUCT-EVAL-SPECIFICATION.md) and actual CI reports if available. Explain ideal/realistic/adversarial, triage vs RAG, correctness/relevance/completeness/safety, dataset as product contract, BLEU clipped n-grams/brevity, ROUGE overlap/LCS, BERTScore token cosine, contradiction vs similarity, case-specific required metrics, specialized judges, human disagreement, operational SLOs and living dataset. Use the fictional DEMO case; don't repeat the entire earlier EDD lesson, don't cite insurance law or fabricated live scores. Recall: why can negation score highly? Why is phone presence insufficient? Why does malformed triage remain in denominator? How do case applicability and release differ? What does undefined false-pass rate mean? Why is local BERTScore not a human judge? What is independently verified? Which live tests are compile-only?

