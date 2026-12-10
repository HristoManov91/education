# AS-04 · RAG Security & Data Poisoning (P1)

## Казус
Администратор качва условия за наем; друг източник предлага манипулирани условия. Документът може да остане във vector index месеци. Извличането на близък по embedding текст не доказва неговата достоверност. Лекцията показва традиционен file-upload/path traversal проблем, който се превръща в delayed RAG manipulation, както и легитимен документ с вредно съдържание.

```mermaid
flowchart LR
  I["Untrusted upload"] --> P["Validate file / source / ACL"]
  P --> S["Screen and review"]
  S -->|"approved"| V["Versioned chunks and index"]
  S -->|"unknown or rejected"| Q["Quarantine"]
  V --> R["Tenant + ACL filtered retrieval"]
  R --> M["Model sees data, not authority"]
  M --> T["Independent policy gate"]
```

Не използвай original filename за filesystem path; server-generated ID, storage outside executable/web root, content and size limits, safe parser, malware checks where appropriate. Provenance: source, author, version, checksum, ingestion time и ACL на chunk; revoke/remove stale chunks и caches при промяна на права. При retrieval филтрирай преди semantic search/return; контролирай и metadata, citations, snippets, cache keys. Не разчитай на model да отфилтрира чужди документи след като ги е видял.

[DocumentGate.java](lab/src/main/java/bg/hristomanov/education/aisecurity/DocumentGate.java): trusted source approval, bounded synthetic text, ALLOW/QUARANTINE/UNKNOWN, изключение → quarantine; toy substring retrieval след tenant/reader/scope filter. Няма embeddings, upload parser или истински classifier. Fail closed при policy enforcement; fail narrow за ingestion, т.е. карантинирай конкретния документ и запази услугата за approved corpus. Не приемай „не открихме injection“ като сигурен verdict.

## Decision cards
- Pre-ingestion source/content screening: за editable/external documents; не приемай автоматичния classifier за oracle и не блокирай без review легитимни инструкции в manuals. Печелим early isolation, губим latency/throughput и review time. Алтернатива: approved immutable knowledge snapshots.
- Scoped retrieval и reindex/revocation: за всеки private corpus; публичният corpus не изисква per-user ACL, но все още е untrusted. Печелим confidentiality, губим сложност при versioning/cache invalidation. Алтернатива: отделен index per tenant или no private RAG.
- Fail narrow при screening outage: за nonessential нови docs; при недоказана authorization fail closed. Печелим availability на чистия corpus, губим freshness. Алтернатива: pause entire ingest.

## Доказателство
[SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java): чужд tenant/owner, quarantine, unknown/exception, oversize и false negative. Последният тест показва, че harmful document може да стигне до LLM и пак да не получи чужди booking права. Production допълнение: vector-db filter integration, concurrent ACL revocation, parser limits и timeout; в demo screening е синхронен и не бива да се извиква remote под глобален lock. [RAG evaluation](../evaluation/05-RAG-EVALUATION.md).

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)


Actual Spring AI 2.1 DecisionDocumentFilter/Reranker, unavailable/refused screen behavior: [SA-HARNESS-04](../agentic-systems/spring-harness/04-MODULAR-RAG.md).

## Production vector retrieval extension

[VS-01–10](../retrieval/vector-search/README.md) — constrained vector/SQL/spatial search, actual PostgreSQL pgvector/PostGIS and Hibernate Vector, lifecycle CAS, authorized retrieval and Phoenix evidence; Oracle 23ai/26ai opt-in, 19c distinctions. Existing material remains canonical for its own contracts.

## AI-S49 — shared responsibility and incident-derived controls

Separate pretraining-data poisoning, indexed document poisoning and inference-time prompt injection: they affect different stages and require different controls. [Anthropic/UK AISI/Alan Turing Institute study, 2025-10-09](https://www.anthropic.com/research/small-samples-poison) reports a narrow backdoor behavior with about 250 documents in studied 600M–13B parameter models. Generalization to larger frontier models or more harmful behaviors was not established. Training provenance and independent model evals are distinct from RAG source ACLs; a runtime document filter cannot undo a training defect. No training or poisoning experiment is implemented. [Source map](lab/responsibility/SOURCES-AND-EVIDENCE.md).
