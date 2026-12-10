# SA-HARNESS-06 · Progressive tool discovery

**Лекция 01:18:44–01:28.** При стотици tools описанията увеличават prompt, latency, ambiguity и exposure. Progressive disclosure: първо малък discovery tool; моделът заявява нужната capability; index връща references; advisor добавя избраните definitions за следващата генерация. Това не е plugin installation или permission grant.

| Index | Подход | Trade-off |
| --- | --- | --- |
| RegexToolIndex | Pattern match | Евтино; lexical mismatch |
| LuceneToolIndex | Full-text retrieval | Ranking и lexical tuning |
| VectorToolIndex | Semantic match | Embeddings и index cost |
| DecisionToolIndex | Applicability/selection questions | Typed decision, допълнителен model call, abstention |

[ToolDiscoveryTest](lab/src/test/java/bg/hristomanov/education/harness/ToolDiscoveryTest.java) проверява реален ToolSearchToolCallingAdvisor: round 1 само toolSearchTool; round 2 toolSearchTool + lookup; weather не се разкрива. Regex catalog разделя trusted session keys и evict-ва отделно. Decision index може да върне zero applicable tools; empty index не извиква decision model. Използваме локален Regex и synthetic decision, Lucene/Vector са source-guided comparison, не изпълнени benchmarks. Token savings от сцената са единично наблюдение, не универсален процент.

Сигурност: index се изгражда от tools, вече разрешени за authenticated principal; session ID от доверен сървър, не произволен model/client input. Re-authorize при изпълнение. Tool description може да съдържа injection; visibility не е permission. Cache/eviction се обвързват с актуална tool-policy версия.

[Tool search reference](https://docs.spring.io/spring-ai/reference/api/tools/tool-search-tool.html), [AS-09 MCP Security](../../security/09-MCP-SECURITY.md).

## AI-S37 — legacy API wrapping extension

[AA-19](../19-DYNAMIC-API-SCHEMA-DISCOVERY.md) specializes progressive discovery to GraphQL schema coordinates, introspection and AST admission. Visibility is not authorization.

## AI-S51 — Agent-ready API contracts

[AA-21](../21-AGENT-READY-API.md) — Code Mode is not synonymous with discovery: a generated program needs separate isolation and per-call authorization; the bounded read-plan fixture intentionally executes no generated code.
