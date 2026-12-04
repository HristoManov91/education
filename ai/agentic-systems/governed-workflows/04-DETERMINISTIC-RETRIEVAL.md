# AGW-04 · Deterministic retrieval и typed decision models

P1 · [Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), 14:32–23:50. Авторът сравнява свободен tool loop за credit-increase с предварително определени десет Cypher lookups, business arithmetic в код и модел с ограничени options. Авторовият demo е наблюдение; няма достатъчно независими резултати, за да обявим универсално speedup или качество. Нашият harmless synthetic case е customer-exposure read-only review, без автоматично кредитно/финансово решение.

| Отговорност | Детерминистичен код | Модел |
| --- | --- | --- |
| Избор и ред на known sources | Да | Не |
| Tenant, grants, ownership | Да | Не |
| Суми и counts | Да | Не |
| Interpret evidence | Fixed input + approved instructions | Typed recommendation |
| Изпълнение на mutation | Не е разрешено в тази лаборатория | Няма tools |

[GovernedRuntime](lab/src/main/java/bg/hristomanov/education/governed/GovernedRuntime.java) използва четири required dimensions (contracts, outstanding invoices, incidents, services) и optional security при одобрена graph revision. Изисква точно едно typed evidence за всеки source, правилен tenant/customer/kind, explicit reference, source revision и time interval. Missing/ambiguous/stale evidence блокира execution; не превръщаме unavailable source в нулев риск. Snapshot е учебна фиксирана времева граница, не distributed consistent snapshot.

[DecisionAssessment](lab/src/main/java/bg/hristomanov/education/governed/DecisionAssessment.java) използва действителен Spring AI 2.1 DecisionModel, ChoiceQuestion и ChoiceAnswer. Едно извикване след complete evidence, options REVIEW / NO_ACTION / ESCALATE. Refusal/invalid response/provider exception → ESCALATE. Моделът няма callback за избор на tools, write operation или автоматично решение. NO_ACTION е само advisory label. Детерминистичният workflow не прави моделния verdict детерминистичен или непогрешим.

Не събираме unpaid invoices и contract-at-risk като обща сума: могат да се припокриват. В fixture 125000 cents unpaid и 900000 cents at-risk се пазят отделно; incident/service/security counts са други единици. [Tests](lab/src/test/java/bg/hristomanov/education/governed/GovernedRuntimeTest.java) и [real graph integration](lab/src/test/java/bg/hristomanov/education/governed/Neo4jGovernedWorkflowIT.java). За вече изучените API виж [AA-07](../07-DECISION-MODELS.md), [Spring AI evaluator](../spring-harness/07-EVALUATOR-OPTIMIZER.md).

Decision: когато source sequence и calculations са стабилни и проверени, encode them. При действително неизвестни проблеми остави bounded exploration с независима evaluation и същия authorization boundary.
