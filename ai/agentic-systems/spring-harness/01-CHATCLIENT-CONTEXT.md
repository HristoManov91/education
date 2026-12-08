# SA-HARNESS-01 · ChatClient, context и structured outputs

**Лекция 00:00–16:12.** Model invocation е stateless спрямо минали разговори, освен ако provider/application не достави контекст. ChatClient е orchestration facade: prompt, options, messages, advisors, tools → ChatModel → ChatResponse. Agent не е непременно автономна система. Harness управлява context plumbing около модел, който генерира следващ отговор.

```mermaid
flowchart LR
    U["Authenticated request"] --> C["Context assembly"]
    C --> A["Advisors"]
    A --> M["ChatModel"]
    M --> R["ChatResponse"]
    R --> V["Schema + business validation"]
    V --> O["Result"]
```

Контекстът е ограничен ресурс: system policy, текуща задача, history, RAG passages, tool schemas, previous results. Не бъркай model context window с persistent application state. Подготви minimal context на всяка стъпка; untrusted text не става system authorization. Structured output връща типизиран Java record чрез entity conversion; provider-native structured output зависи от възможностите на конкретния модел. JSON schema validation и ограничен retry могат да поправят shape, но не correctness.

[AdvisorLoopTest](lab/src/test/java/bg/hristomanov/education/harness/AdvisorLoopTest.java): първият отговор съдържа грешен тип на cents, вторият валиден record; отделният negative control връща формално валиден, но грешен price. Independent oracle е каталогът (14900 cents), не моделът. Refusal не се третира като schema error за автоматично повторение. Виж [AA-01](../01-AI-SERVICES.md) за общата архитектура.

**Въпрос за проверка:** ако model върне валиден record с чужд accountId, коя проверка трябва да спре операцията? Domain authorization, не JSON schema.

[ChatClient reference](https://docs.spring.io/spring-ai/reference/api/chatclient.html), [structured output](https://docs.spring.io/spring-ai/reference/api/structured-output-converter.html).

## Natural language query extension

[NLQ-01–09](../../retrieval/natural-language-query/README.md) — actual Spring AI extraction into bounded typed DSL, explicit reviewed filters and real PostgreSQL Specification/QueryDSL parity. This material remains canonical for its own contracts. No live model or Oracle runtime.

## AI-S38 — minimal local coding agent

[BBA-14](../../agentic-development/build-the-builder/14.md) adds deterministic compaction of complete tool-call pairs and preserves trusted ledger outside model-visible history.
