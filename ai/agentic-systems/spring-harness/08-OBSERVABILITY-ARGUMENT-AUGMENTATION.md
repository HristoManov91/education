# SA-HARNESS-08 · Explainability и observability

**Лекция 01:28–01:33.** Tool argument augmentation разширява schema с диагностично поле, извлича го в callback wrapper и може да го премахне преди реалния business method. Не е необходимо да добавяме диагностични параметри към домейн метода.

[AugmentedToolCallbackProvider proof](lab/src/test/java/bg/hristomanov/education/harness/EvaluationAndDelegationTest.java) използва actual 2.1 API: lookup(product), extra record justification, consumer вижда кратко обяснение, callback изпълнява fixture price lookup. Проверяваме schema presence, returned value, event и business call count. Diagnostic note е self-report от модела, не доказателство за неговия вътрешен reasoning; не е authorization или audit truth.

| Signal | Пример |
| --- | --- |
| Correlation | run/session/turn/tool call ID |
| Operational | model ID, advisor/attempt order, duration, retry/stop reason |
| Usage | input/output/cached tokens, model/tool counts |
| Decision | criterion, threshold, refusal, bounded explanation |
| Side effect | authoritative transaction/event ID, outcome |

Избягвай raw prompt/arguments, secrets, customer data и unbounded labels в metrics; redaction и retention са explicit. Вложени advisor trace tests доказват фактически calls, не remote inference latency. 2.1 release поправя logging issue — виж [security audit](00-DEPENDENCY-SECURITY.md). Не активирай prompt logging в production за удобство.

[Tool argument augmentation article](https://spring.io/blog/2025/12/23/spring-ai-tool-argument-augmenter-tzolov/), [observability reference](https://docs.spring.io/spring-ai/reference/observability/index.html).
