# ACA-02 · Use cases и accidental duplication

P1 · [Maarten Vandeperre & Lutske van der Meer — AI without spaghetti: Clean architecture in the age of AI](https://www.youtube.com/watch?v=E--oDq3X74E), 21:08–23:02. Различни user intentions не са непременно една и съща бизнес операция, дори да редактират една таблица. Примерът на автора е generic updatePerson, употребяван от много REST APIs. Промяна за една функционалност може да засегне други consumers. Accidental duplication означава, че два фрагмента изглеждат еднакви днес, но представляват различни знания и reasons to change.

| Intent | Preconditions | Effect |
| --- | --- | --- |
| Preview/import | Valid document, authorized extraction | Validated recipe proposal, no DB write |
| Publish | Trusted boundary has separately reviewed the proposal | Save recipe and ingredients atomically |

[ImportRecipeUseCase](lab/core/src/main/java/bg/hristomanov/education/cleanai/application/ImportRecipeUseCase.java) има само RecipeExtractionPort. [PublishRecipeUseCase](lab/core/src/main/java/bg/hristomanov/education/cleanai/application/PublishRecipeUseCase.java) има RecipeCatalogPort, без inference. Това е separation на use cases, не дублиране на recipe invariants: [Recipe](lab/core/src/main/java/bg/hristomanov/education/cleanai/domain/Recipe.java) е единственото място за domain validation.

```mermaid
flowchart LR
  D["Document"] --> I["Preview"]
  I --> E["Extraction port"]
  E --> R["Validated recipe proposal"]
  R --> H["Independent review / trusted command"]
  H --> P["Publish"]
  P --> C["Catalog port"]
```

[Core tests](lab/core/src/test/java/bg/hristomanov/education/cleanai/coretest/RecipeCoreTest.java) създават use cases чрез new, без Spring context/DB/LLM. Preview няма catalog dependency; publish не извиква model. Human review в lab е отделно synthetic trusted call, не production identity/consent service. За durable approval виж [AA-08](../08-DURABLE-WORKFLOWS.md), вместо да го реализираме повторно.

**Decision:** когато различните intents имат различни authorization, audit, business rules или lifecycle, отдели ги. Не прави клас за всяко trivial getter извикване само по convention. Общ invariant или истински shared domain concept се споделя; временно подобна оркестрация може да остане независима. Връзка: [Strategic DDD](../../../spring/architecture/strategic-ddd/README.md), [Design Debt](../../../spring/architecture/strategic-ddd/design-debt/README.md).
