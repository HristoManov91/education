# AGW-07 · Drift detection и permission governance

P1 · [Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), 28:00–36:10. В demo се добавя пета exposure dimension — security findings. Старият committed workflow се отчита като drift, след което генерираният нов workflow няма security:read grant. Това е добра граница между graph design, code review/release и runtime permissions. Ние добавяме и проверка на runtime revocation.

| Ситуация | Нашият договор |
| --- | --- |
| Graph v2 + v1 artifact/release | Reject преди source/model call |
| Graph v2 + regenerated artifact + old approval | Reject |
| Reviewed v2 + missing security:read | Full preflight отказ, zero reads |
| Reviewed v2 + current grants | Пет fixed reads и една assessment |
| Отнемане на incident:read след contracts | Stop преди incident call |
| Отнемане на право за вече прочетени данни | Reject model disclosure при pre-model recheck |
| Отнемане по време на assessment | Reject final report egress; не може да върне вече изпратените данни |

[GovernedRuntime](lab/src/main/java/bg/hristomanov/education/governed/GovernedRuntime.java) проверява approved release identity + graph/compiler/source digests + independently approved skill metadata. Identity и current grants са trusted host inputs; не се подават от LLM. Full preflight проверява всички required capabilities, след това runtime rechecks before each source, before assessor и before report return. `RunSession` приема само следващия очакван step; липсващ/malformed/stale evidence не води до partial success. Source endpoint сам трябва да enforce-ва subject/tenant/customer permission при фактическото извикване; callback проверка не елиминира TOCTOU race между check и request. Съхраняване на immutable published revision и проверка на current trusted pointer са отговорност на caller; настоящият lab приема вече заредената current graph, не е distributed registry.

[10 tests](lab/src/test/java/bg/hristomanov/education/governed/GovernedRuntimeTest.java) и [Neo4j integration](lab/src/test/java/bg/hristomanov/education/governed/Neo4jGovernedWorkflowIT.java). Не добавяме permission чрез compiler. Grant е отделно одобрено решение; hash equality не е authentication. Demo release fixtures са synthetic и не са реално удостоверени approvals.

Връзки: [AS-05 tool authorization](../../security/05-TOOL-AUTHORIZATION.md), [AS-08 orchestration](../../security/08-SECURE-ORCHESTRATION.md), [AS-09 MCP](../../security/09-MCP-SECURITY.md), [AA-10 protocols](../10-MCP-A2A.md).
