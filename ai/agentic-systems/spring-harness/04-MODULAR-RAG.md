# SA-HARNESS-04 · Modular RAG, filtering и reranking

**Лекция 28:50–58.** Naive stuffing включва твърде много context. RAG pipeline: query transformation (rewrite/expand), scoped retrieval, post-retrieval processing, augmentation и generation. Висока vector similarity означава сходство, не че текстът действително отговаря, не че е верен и не че е безопасен. Лекторът демонстрира оценка на relevance, answer evidence, contradiction и prompt injection; някои live demo опити са с проблеми, затова не извеждаме универсална метрика от тях.

| Стъпка | Цел | Failure contract |
| --- | --- | --- |
| Rewrite/expand | Улеснява retrieval | Пази original intent и ACL |
| Retrieve | Намери candidates | Tenant filter преди return |
| Filter | Оцени usefulness/injection | Refusal ≠ safe; high-risk fail closed |
| Rerank | Подреди answer evidence | Missing score ≠ 0 или confidence |
| Augment | Дай bounded evidence | Няма evidence → abstain |

[Actual DecisionDocumentFilter/Reranker tests](lab/src/test/java/bg/hristomanov/education/harness/RagDecisionTest.java) използват 2.1 API и scripted DecisionModel с известни labels. Relevant-only passage отпада, evidence passage остава, high injection score отпада. При unavailable injection screen default fail-open пропуска документа; failClosed(true) го изключва. Важно: ако injection check мине, но други questions са unavailable, библиотеката може да остави документа като unclassified; contradiction може да се tag-не като CONFLICTING, а не безусловно delete. Security policy не се делегира на classifier. Reranker поставя scored пред unscored. Няма vector DB/embedding или paid relevance benchmark тук. Измервай recall@k, precision@k, citation/groundedness и откази отделно.

Свързано: [RAG evaluation](../../evaluation/05-RAG-EVALUATION.md), [RAG security](../../security/04-RAG-SECURITY.md). [Spring AI RAG](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html), [Decision Models](https://docs.spring.io/spring-ai/reference/api/decision.html).
