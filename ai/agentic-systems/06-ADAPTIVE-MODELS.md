# AA-06 · Adaptive model selection and bounded review loop

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 21–31:55. Story demo chooses base model below 7.8, enhanced near goal, stops at 8.5. Author uses @ChatModelSupplier or programmatic per-scope model provider. These thresholds/model names are demonstration choices, not general optimum. Tagged [AgentBuilder](https://github.com/langchain4j/langchain4j/blob/1.22.0/langchain4j-agentic/src/main/java/dev/langchain4j/agentic/agent/AgentBuilder.java) has chatModel(Function<AgenticScope, ChatModel>).

Our fixture: three scores in tenths; sum >=255 and independent verified quality → stop, sum >=234 → enhanced if budget, else base. Cost per round includes edit and critiques; max edits and cumulative spend checked before invoke. A high unverified score is not success. Budget 10, base 2, enhanced 5: 233→234→255 verified costs 7; budget 4 at 234 stops without invocation. [DecisionPolicies](lab/src/main/java/bg/hristomanov/education/agentic/DecisionPolicies.java), [8 tests](lab/src/test/java/bg/hristomanov/education/agentic/DecisionPoliciesTest.java).

```mermaid
flowchart TD
  A[Review] --> B{Verified goal?}
  B -->|yes| D[Done]
  B -->|no| C{Budget and iterations?}
  C -->|no| X[Explicit incomplete result]
  C -->|yes| E[Select base or enhanced]
  E --> F[Edit and independent critique]
  F --> A
```

Do not retry uncertain side effects; use actual trusted model eligibility, privacy, token limits, cache pricing, worst-case holds and reconciliation from [AE-SCALE](../decision-engineering/scale/05-BUDGET-ENFORCEMENT.md), [cache-aware economics](../agentic-development/fleet/06-CACHE-ECONOMICS.md). This pure loop uses fixed fictional round costs, not wired to real ledger/provider or @ChatModelSupplier. A model change may invalidate cache and evaluation calibration. Stop on no improvement, unknown error or human decision in production.

Decision: adaptive escalation only when evidence shows cost/quality improvement. Alternative one adequate model + deterministic check. Benefit avoid needless expensive requests; cost routing/eval/latency. Proof synthetic boundary tests, no model comparison. [Workshop dynamic selection](https://quarkus.io/quarkus-workshop-langchain4j/section-2/step-07/).

[ADP-04 best-of-N](design-patterns-extension/04.md) adds fixed quote accounting and consistent judge selection across presentation order, with independent facts and bounded fallback. Not a real quality/cost benchmark.

## LangChain4j advanced runtime extension

[LAR-01–11](langchain4j-runtime/04.md) extends this chapter with actual LangChain4j 1.22.0/beta32 runtime evidence. Original pure teaching policy remains canonical. Scripted inference; tagged cap/recovery limits documented, no live models or new database runtime.
