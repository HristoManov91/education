# AGW-03 · Agent trajectory mining: от опит към процедура

P1 · [Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), 09:20–14:35 и 21:50–23:50. Наблюдаваме различните tool sequences, свързваме ги с крайния резултат и търсим кандидати за повторяем процес. Популярността и ниската цена сами по себе си не доказват correctness.

```mermaid
flowchart TD
  T["All observed trajectories"] --> D["Discovery set: independent outcome labels"]
  D --> C["Candidate sequence"]
  C --> H["Disjoint held-out replay cases"]
  H --> G{"Hard checks and evaluation pass?"}
  G -->|no| X["Reject / investigate"]
  G -->|yes| R["Human review + release gate"]
```

В [TrajectoryKnowledge](lab/src/main/java/bg/hristomanov/education/governed/TrajectoryKnowledge.java) групираме по exact ordered operation list и context. Броим всички резултати, включително failure и UNKNOWN. Изискваме поне две независими synthetic cases и всички observed outcomes да са verified success. Между допустимите кандидати избираме най-къса последователност, после средна token cost и стабилен tie-break. Discovery не оптимизира произволни partial subsequences, не доказва causality и не претендира за глобален optimum.

Holdout изисква отделни case IDs и run IDs, същия context и реално наблюдаван replay на същата candidate sequence (в тестовете labels са предварително зададени fixtures). Не преизползваме discovery samples. Дори успешно валидираният кандидат е **eligible for review**, не автоматично deployed. Реален dataset трябва да съдържа трудни, неуспешни, гранични и security случаи; оцени quality, latency, cost, coverage и abstention по slice. Примерният минимум две наблюдения е за тест на механизма, не статистически достатъчен sample.

[Unit tests](lab/src/test/java/bg/hristomanov/education/governed/TrajectoryKnowledgeTest.java) и [Neo4j provenance tests](lab/src/test/java/bg/hristomanov/education/governed/Neo4jGovernedWorkflowIT.java): реално записани runs/positions/evaluation nodes, missing evaluation → UNKNOWN; чужда evaluation връзка се отхвърля. Без реален LLM или измерване на production productivity.

Каноничните evaluation принципи са в [AI Evaluation](../../evaluation/README.md) и [tool trajectory](../../evaluation/06-TOOL-TRAJECTORY.md). Новото тук е promotion candidate, а не нов evaluation framework.
