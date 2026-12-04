# AGW-01 · Context Graph и enterprise knowledge layer

P1 · [Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), 02:00–13:00, 22:00–24:00 и 38:40–40:24. Agent run произвежда наблюдаеми сигнали: извикани инструменти, резултати, грешки, действия, evaluation. Историята става полезна, когато можем да свържем наблюдение с обект, версия, източник и независимо проверен резултат. Не приемаме генериран reasoning за достоверен запис на вътрешни мисли; записваме наблюдаеми събития и явно предоставени обосновки.

| Подход | Основна употреба | Граница |
| --- | --- | --- |
| Документи / skills | Четими правила и инструкции | Нужни index, версия, provenance |
| Vector store | Semantic retrieval | Similarity не доказва applicability |
| Knowledge graph | Типизирани entities и relationships | Изисква модел и data quality |
| Context graph | Свързва история, решения, доказателства и контекст | Не е универсален стандартизиран формат |
| Fine-tuning | Промяна на model behavior | Не е заместител на актуални records и authorization |

Нашият пример е property graph в Neo4j, не реплика на оригиналната демонстрация.

```mermaid
flowchart LR
  R["AGWRun"] -->|HAS_STEP| I["AGWInvocation: position"]
  R -->|EVALUATED_BY| E["AGWEvaluation: outcome + reference"]
  W["AGWWorkflow: tenant + revision"] -->|INCLUDES| S["AGWStep"]
  S -->|DEPENDS_ON| D["Other step"]
  S -->|USES| T["AGWSource: system + capability"]
  S -->|INTERPRETED_BY| K["AGWSkill: version + digest"]
  C["AGWCustomer"] -->|HAS_EVIDENCE| F["AGWFact: source revision + time + reference"]
```

[Neo4jExposureStore](lab/src/main/java/bg/hristomanov/education/governed/Neo4jExposureStore.java) зарежда определена версия, проверява целостта на връзките и реконструира ordered trajectories. [Реални integration tests](lab/src/test/java/bg/hristomanov/education/governed/Neo4jGovernedWorkflowIT.java) проверяват dependency traversal, чужда evaluation връзка и отделянето на tenant. `elementId` се ползва само за сравнение в конкретното прочитане, не като дългосрочен идентификатор.

Не всяка връзка е доказателство: разрешени типове, независима evaluation, source revisions, retention, access control и review са application responsibilities. Графът е модел на наличното знание, не непогрешима истина. Продължение: [negative transfer](02-NEGATIVE-TRANSFER.md), [Neo4j](05-NEO4J-CYPHER.md). Връзка към [Session / memory](../spring-harness/03-SESSION-COMPACTION-RECALL.md).
