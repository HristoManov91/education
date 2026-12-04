# SA-HARNESS-11 · Subagents и context segregation

**Лекция 02:15:56–02:26.** Parent agent делегира специализирана задача; child получава свой system prompt, allowed tools, model и minimal inputs. Детайлен child context не е нужно да се връща целият — return summary/evidence. Това е capability boundary и resource boundary, не само prompt engineering.

```mermaid
flowchart LR
    P["Parent context + budget"] --> D["Scoped delegation"]
    D --> C["Child: separate ChatClient + tools"]
    C --> S["Bounded summary"]
    S --> P
```

[Actual nested ChatClient test](lab/src/test/java/bg/hristomanov/education/harness/EvaluationAndDelegationTest.java) изгражда child без parent-only marker, child вижда само fixture product P1, parent получава tool result. Броим parent/child calls; няма shared memory или live LLM. Това е custom delegation adapter. Community TaskTool/TaskTools използва named subagent configurations и backend integrations; не claim-ваме изпълнена actual TaskTool интеграция. За production: server-selected subagent, no implicit escalation, explicit depth/concurrency/time/token caps, cancellation propagation, isolate sessions, return structured evidence and refusal. Parallel fan-out не означава shared mutable conversation state.

Свързано: [AA-02 patterns](../02-WORKFLOW-PATTERNS.md), [agent sandbox architecture](../../agentic-development/README.md). [TaskTools upstream docs](https://github.com/spring-ai-community/spring-ai-agent-utils/blob/v0.14.0/docs/tools/TaskTools.md).
