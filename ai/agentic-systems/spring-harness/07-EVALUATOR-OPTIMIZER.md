# SA-HARNESS-07 · Evaluator–optimizer и decision guardrails

**Лекция 01:33:34–01:46:39.** Generator създава candidate, evaluator оценява критерии; optimizer може да повтори със feedback. Rule/schema checks проверяват deterministic contracts; LLM judge оценява сложна semantics, DecisionModel judge връща типизирани yes/no, score или choice answers. Probability е model output, не calibrated guarantee. Refusal е отделен тип, не false или 0.

```mermaid
flowchart LR
    G["Generate"] --> E["Evaluate against explicit criteria"]
    E --> D{"Accept?"}
    D -->|yes| B["Independent domain check"]
    D -->|no| L{"Budget remaining?"}
    L -->|yes| G
    L -->|no| X["Abstain / explicit failure"]
```

[BoundedJudge fixture](lab/src/test/java/bg/hristomanov/education/harness/EvaluationAndDelegationTest.java) използва actual DecisionModel и recursive advisor с max attempts. Два candidates: първият low probability, вторият high; independent expected EUR 149, exact call count. Low scores след лимита водят до explicit failure. Marked refusal не се retry-ва/оценява. Този малък read-only advisor повтаря generation; full feedback-driven optimization изисква controlled update на prompt без да нарушава trust boundary. Не claim-ваме реална quality improvement или judge accuracy от scripted fixture. Tool calls requiring confirmation не трябва да се retry-ват като text candidates. Guardrails не заместват business rules, authentication или authorization.

За независими datasets и evaluator drift виж [AI Evaluation](../../evaluation/README.md). [Decision API](https://docs.spring.io/spring-ai/reference/api/decision.html).
