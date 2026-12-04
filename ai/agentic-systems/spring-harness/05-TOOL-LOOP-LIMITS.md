# SA-HARNESS-05 · Tool calling internals и loop limits

**Лекция 01:05–01:18.** Model предлага call ID, tool name, JSON arguments; application разрешава callback и изпълнява. Резултатът се връща като tool response със съответния ID; моделът може да поиска нов инструмент или да завърши. Tool schema е описание, не ACL. ToolCallingAdvisor в 2.1 reuses copied advisor chain и complete turn history за управление на tool loop. Model-visible history може да се съкращава отделно от accounting.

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

2.1 defaults: max calls per tool 40, total 150; лимитът се реконструира от history на текущия turn. Manager може да throw ToolCallLimitExceededException или да върне error response според policy; advisor може да превърне stop в generation. Нито една от тези опции не е глобален лимит за wall time, token spend, nested loops или external effects. Строго ограничи allowed callbacks и disable name-resolution fallback в isolated boundary. Tool retry за mutations изисква idempotency.

[ToolLoopTest](lab/src/test/java/bg/hristomanov/education/harness/ToolLoopTest.java) проверява реални manager/advisor API, response feedback, maxCallsPerTool(1) при два последователни calls, confirmation whole-reply pause. За потвърждение и replay виж [SA-HARNESS-13](13-DURABLE-CONFIRMATION.md). За domain authorization виж [AS-05](../../security/05-TOOL-AUTHORIZATION.md).

[Tool calling reference](https://docs.spring.io/spring-ai/reference/api/tools.html).
