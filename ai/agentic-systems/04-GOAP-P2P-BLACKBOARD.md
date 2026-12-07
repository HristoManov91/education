# AA-04 · GOAP, P2P and Blackboard

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 11:45–20:25. GOAP (goal-oriented action planning) models agent inputs as preconditions, outputs as postconditions. Speaker shows graph and shortest path; nested loop possible inside one action. Our version finite monotonic fact keys, positive weights, uniform-cost search; not general nonmonotonic planning.

| Pattern | Control | Example |
| --- | --- | --- |
| GOAP | plan least-cost chain to goal | known PRICE means no price lookup |
| P2P | each ready agent based on available data | price/stock independent, quote waits |
| Blackboard | central conflict resolution | choose single applicable producer deterministically |

```mermaid
flowchart TD
  S[Initial facts] --> P[Available preconditions]
  P --> A[Applicable workers]
  A --> F[Validated new facts]
  F --> G{Goal holds?}
  G -->|no| P
  G -->|yes| D[Done]
```

Lecture's medical support blackboard is an illustration, not medical validation; use harmless quote case. [WorkflowEngine.goalPlan](lab/src/main/java/bg/hristomanov/education/agentic/WorkflowEngine.java) explores fact sets, costs 2+3+1=6, existing price → 4, missing stock path → empty. P2P readiness is modeled as waves, not distributed peer messaging; blackboard chooses by worker ID (library default in docs differs: declaration order). Conflict with two output writers fails closed; no work-ready action without goal is explicit NO_PLAN, although library termination semantics can differ. Keep facts provenance, TTL, version, typed schema and invalidation for real changing business state. Uniform-cost state space grows exponentially; only seven enum keys here.

Decision: GOAP for alternate routes with explicit preconditions and costs; not arbitrary external effects with irreversible changes. Blackboard when evolving state needs centralized decisions, P2P when independent ready producers. Benefit skip redundant work; cost planning/conflicts/state governance. Simpler fixed DAG/sequence. [Agentic patterns docs](https://docs.langchain4j.dev/tutorials/agents/). [Tests](lab/src/test/java/bg/hristomanov/education/agentic/WorkflowEngineTest.java) prove our restricted contracts, not actual library GOAP/P2P/blackboard implementation.

For an already known, approved graph rather than runtime exploration, see [AGW-06 graph-to-Java compiler](governed-workflows/06-WORKFLOW-COMPILER.md). Actual dependency topology and drift evidence are separate from goal search.

[ADP-03 actual framework GOAP](design-patterns-extension/03.md) adds LC4j 1.22.0-beta32 and ADK 1.16.0 runtime proof, DFS/A* and missing-output guard. Distinct from this restricted uniform-cost engine.

## LangChain4j advanced runtime extension

[LAR-01–11](langchain4j-runtime/06.md) extends this chapter with actual LangChain4j 1.22.0/beta32 runtime evidence. Original pure teaching policy remains canonical. Scripted inference; tagged cap/recovery limits documented, no live models or new database runtime.
