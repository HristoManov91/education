# SA-HARNESS-05 · Tool calling internals и loop limits

**Лекция 01:05–01:18.** Общият runtime tool loop, correlation, budgets и authorization contract са в [AFP-04](../first-principles/04.md). Тук разглеждаме конкретната реализация. ToolCallingAdvisor в 2.1 reuses copied advisor chain и complete turn history за управление на tool loop. Model-visible history може да се съкращава отделно от accounting.

```mermaid
flowchart TD
    M["Model generation"] --> Q{"Tool calls?"}
    Q -->|no| F["Final response"]
    Q -->|yes| G{"Authorized and budget available?"}
    G -->|no| X["Reject / stop"]
    G -->|yes| H{"Confirmation required?"}
    H -->|yes| P["Pause"]
    H -->|no| T["Execute callback"]
    T --> R["Correlated tool response"]
    R --> M
```

2.1 defaults: max calls per tool 40, total 150; лимитът се реконструира от history на текущия turn. Manager може да throw ToolCallLimitExceededException или да върне error response според policy; advisor може да превърне stop в generation. Това са per-turn limits, не глобалният budget от AFP-04. Строго ограничи allowed callbacks и disable name-resolution fallback в isolated boundary.

[ToolLoopTest](lab/src/test/java/bg/hristomanov/education/harness/ToolLoopTest.java) проверява реални manager/advisor API, response feedback, maxCallsPerTool(1) при два последователни calls, confirmation whole-reply pause. За потвърждение и replay виж [SA-HARNESS-13](13-DURABLE-CONFIRMATION.md). За domain authorization виж [AS-05](../../security/05-TOOL-AUTHORIZATION.md).

[Tool calling reference](https://docs.spring.io/spring-ai/reference/api/tools.html).

## AI-S38 — minimal local coding agent

[BBA-13/14](../../agentic-development/build-the-builder/13.md) contrasts explicit framework-free OpenAI-compatible streaming loop and fixed command executor with the existing Spring manager.
