# ACA-05 · Behavioral compatibility и model migration

P1 · [Maarten Vandeperre & Lutske van der Meer — AI without spaghetti: Clean architecture in the age of AI](https://www.youtube.com/watch?v=E--oDq3X74E), 23:40–24:20 и 34:25–35:10. Авторите подчертават, че same Java contract or endpoint URL does not imply same model behavior. Смяна на provider, model/version, prompt/template, inference engine/version or decoding options е dependency change. Не приемаме compile success за release acceptance.

| Gate | Example |
| --- | --- |
| Compilation / dependency graph | Adapter implements RecipeExtractionPort |
| Shape | Exact object with title, kind, ingredients, directions |
| Domain | Required values, lengths, catalog pizza policy |
| Behavior | Independently labeled source image → expected ingredients, title, kind, directions |
| Operational/security | Approved endpoint, data classification, tool scope, timeout/usage/cost |

[AdapterBehaviorTest](lab/verification/src/test/java/bg/hristomanov/education/cleanai/verification/AdapterBehaviorTest.java) has two different positive recipe images and expected domain values. Same test oracle applies to Spring AI and LangChain4j. Negative fixture is valid JSON and valid Recipe, but cheese replaces tomato: independent expected ingredients fail. This test proves the evaluation mechanism, not actual accuracy of a new provider. Other negatives exercise unknown enum, extra/duplicate/missing fields, trailing content, wrong scalar type, oversized output, refusal and provider exception.

## Migration procedure

Freeze current artifact/model identifier and parameters, prompt version/hash, schema version, tool catalog, runtime version and golden corpus revision. Replay held-out representative examples for old/new approved endpoints; assess field-level fidelity, refusal and safety, not exact prose if semantics permit multiple correct answers. Compare by slice (handwritten, multilingual, missing fields, malicious embedded text). Report sample size, uncertainty, costs and failure classes. Shadow read-only calls only with approved data sharing and budget; never duplicate mutations or expose additional sensitive data. Use a staged rollout and rollback pointer to last validated combination. Compile-time pass cannot authorize rollout. 

Reuse [AI Evaluation](../../evaluation/README.md), [golden datasets](../../evaluation/02-GOLDEN-DATASETS.md) and [model routing](../../decision-engineering/scale/06-MODEL-ROUTING.md). We intentionally do not create a second eval framework or run live comparisons. The two examples and scripted fixtures are too small for statistical quality claims.
