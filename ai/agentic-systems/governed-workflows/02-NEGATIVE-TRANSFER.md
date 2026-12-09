# AGW-02 · Negative transfer и versioned memory

P1 · [Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), 04:39–08:50. Лекторът описва как memory за API v1 може да измести по-подходяща memory за API v2 при semantic similarity. Повече записи не означават по-добро решение; обратната връзка може да натрупва грешки.

```mermaid
flowchart LR
  Q["Current task + trusted context"] --> F["Tenant/task/API/policy/freshness filter"]
  M["Observed memories"] --> F
  F --> R["Rank only applicable verified candidates"]
  R --> A["Candidate or abstain"]
```

[TrajectoryKnowledge.recall](lab/src/main/java/bg/hristomanov/education/governed/TrajectoryKnowledge.java) първо филтрира exact context (tenant, task, API version, policy version), independently verified и expiry. След това подрежда по предварително зададен synthetic similarity и стабилен ID. Equality е нарочно строг teaching contract. Ако няма подходящ резултат, връща empty; не fallback-ва към несъвместима версия.

| Memory | Score (fixture) | Decision |
| --- | ---: | --- |
| API v1 | .98 | Reject: incompatible |
| Foreign tenant | .99 | Reject: scope |
| Стар policy | .97 | Reject: version |
| Непроверена / изтекла | 1.00 | Reject |
| API v2 / policy v2 | .91 | Eligible |

[Tests](lab/src/test/java/bg/hristomanov/education/governed/TrajectoryKnowledgeTest.java). Това е tenant-shared organizational knowledge, не private user memory. При production добави subject/role ACL, classification, source revoke, versioned schema, trusted review metadata и deletion propagation. Пазим provenance и failure labels; не превръщаме embedding score или повторен agent claim в authority.

Връзки: [AS-03 memory integrity](../../security/03-MEMORY-INTEGRITY.md), [AS-04 RAG security](../../security/04-RAG-SECURITY.md), [long-term memory](../spring-harness/12-LONGTERM-MEMORY.md), [semantic cache](../../../spring/ai/semantic-caching/README.md). Не дублираме тяхната storage/integrity логика; тук решаваме applicability на научена процедура.

## AI-S39 — cognitive ownership extension

[XP-09](../../agentic-development/extreme-programming/09.md) adds code-as-context contamination: silent Optional/default normalization is contract-specific, and observed fixture behavior is not a model contamination experiment.
