# AA-01 · AI Services & LangChain4j foundations

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 00:50–05:20. Вход: quote service трябва да разбере заявка за продукт, да извлече цена от достоверна система и да върне типизиран резултат. LLM stateless inference сам по себе си не пази conversation state. AI service обединява prompt, model, memory, RAG, tools, guardrails и context-specific skills. Не бъркаме retrieval (подаване на достоверни данни) с training, нито prompt с permission.

```mermaid
flowchart LR
  U[Input] --> P[Validated request and context]
  P --> M[Model / AI service]
  M --> O[Typed proposal and output validation]
  O --> D[Deterministic domain boundary]
  M --> T[Authorized tools]
  T --> D
```

Bad: free text becomes price or authorized discount. Good: trusted catalog lookup, cents/currency typed by domain; model may format or propose, deterministic checks validate. Memory scoped to user/tenant/conversation, RAG documents untrusted, tool arguments validated separately. Skills are on-demand procedural context, not grants; [AS-05/09/10](../security/README.md) already cover authorization and toxic flow. [Existing semantic cache](../../spring/ai/semantic-caching/README.md) distinct from chat memory and prefix cache.

Pinned LangChain4j 1.22.0/agentic 1.22.0-beta32: @Agent on interface, @UserMessage template, @V input, outputKey stores result in AgenticScope. Actual scripted ChatModel overrides doChat; Spring AI 2.0.3 ChatClient uses ChatModel.call(Prompt). [Framework tests](lab/src/test/java/bg/hristomanov/education/agentic/FrameworkAdaptersTest.java) verify invocation and data transfer, not semantic generation. Version pin: don't assume later features on older release.

Decision: use one AI service if one bounded inference is enough; no multi-agent ceremony for deterministic DB lookup. Benefit flexible language interface, cost uncertainty/security/context. Alternative plain typed controller/service. Proof: fake model + real framework, existing independent eval/security lessons. [Workshop AI Apps](https://quarkus.io/quarkus-workshop-langchain4j/), [LangChain4j](https://docs.langchain4j.dev/), [Spring AI](https://docs.spring.io/spring-ai/reference/).

For isolated 2.1 advisors and Session API see [SA-HARNESS-01](spring-harness/01-CHATCLIENT-CONTEXT.md).
