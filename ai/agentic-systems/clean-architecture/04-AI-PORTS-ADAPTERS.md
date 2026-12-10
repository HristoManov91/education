# ACA-04 · AI ports и provider-independent multimodal adapters

P1 · [Maarten Vandeperre & Lutske van der Meer — AI without spaghetti: Clean architecture in the age of AI](https://www.youtube.com/watch?v=E--oDq3X74E), 12:00–18:40, 23:40–25:40, 34:00–35:10. Original OCR/Tess4J output was poor on a handwritten recipe, then a multimodal AI extraction was more readable in the demo. This is not a controlled OCR/LLM accuracy benchmark. Original branch 05 already defines [RecipeExtractionService](https://github.com/luma-repositories/leo-by-lutske-and-maarten/blob/05-change-ocr-implementation-to-ai/backend/src/main/java/be/lutske/leolegacy/application/service/RecipeExtractionService.java); our lab strengthens that separation.

[RecipeExtractionPort](lab/core/src/main/java/bg/hristomanov/education/cleanai/port/out/RecipeExtractionPort.java) defines an application-owned contract, not the SDK's ChatClient or a generic complete(prompt) method. [RecipeDocument](lab/core/src/main/java/bg/hristomanov/education/cleanai/application/RecipeDocument.java) provides bounded defensive-copy bytes and MIME; [Recipe](lab/core/src/main/java/bg/hristomanov/education/cleanai/domain/Recipe.java) is provider-independent typed result.

| Adapter | Actual API |
| --- | --- |
| [SpringAiRecipeExtractor](lab/adapter-ai/src/main/java/bg/hristomanov/education/cleanai/adapterai/SpringAiRecipeExtractor.java) | Spring AI 2.1.0 ChatClient / UserMessage / Media, injected scripted ChatModel |
| [LangChainRecipeExtractor](lab/adapter-ai/src/main/java/bg/hristomanov/education/cleanai/adapterai/LangChainRecipeExtractor.java) | LangChain4j core 1.22.0 ChatModel / TextContent / ImageContent, injected scripted model |
| Core test stub | Same Java port; demonstrates substitutability without any AI SDK |

Both actual adapters validate PNG and pass real image bytes to the model API. Shared [RecipeJson](lab/adapter-ai/src/main/java/bg/hristomanov/education/cleanai/adapterai/RecipeJson.java) checks exact JSON fields, no duplicate/extra/missing keys, correct JSON types, size and supported enum. Domain constructor validates recipe. Provider-specific exceptions become a sanitized ExtractionFailed. No tools, network requests or provider starters in the examples; the injected client/model in production still needs appropriate policy, timeout, token and privacy controls. The prompt asks for transcription without invention; it cannot guarantee faithful reading. Original OCR native engine and external model inference are not executed.

[AdapterBehaviorTest](lab/verification/src/test/java/bg/hristomanov/education/cleanai/verification/AdapterBehaviorTest.java) independently checks media MIME/bytes for both libraries, equivalent domain values and failure cases. Test image text and scripted answers are synthetic. We demonstrate actual message construction and parsing, not model image recognition accuracy. For AI service primitives see [AA-01](../01-AI-SERVICES.md) and [SA-HARNESS-01](../spring-harness/01-CHATCLIENT-CONTEXT.md).

### AI-S50 — Embedded enterprise execution

[AA-20](../20-EMBEDDED-AI-EXECUTION.md) — Model port returns a proposal, not a verified business fact; host owns routing, scope and effects.
