# Agentic design pattern catalog — selection guide

Based on [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 05–23, 28–37 and [official agentic docs](https://docs.langchain4j.dev/tutorials/agents/). Patterns can nest; prefer deterministic functions when model not needed.

| Pattern | Control | When useful | Main failure / guard | Proof |
| --- | --- | --- | --- | --- |
| AI service | one typed call | classification/extraction | hallucination / schema+oracle | [AA-01](01-AI-SERVICES.md) |
| Sequence | fixed order | dependent enrichment | missing input / validation | [AA-02](02-WORKFLOW-PATTERNS.md) |
| Parallel | fixed fanout/join | independent reads | partial results, race / isolated outputs | AA-02 |
| Conditional | predicate | deterministic branch | wrong predicate / boundary tests | AA-02 |
| Loop | repeated action | bounded improvement | endless retries / iteration+budget+goal | [AA-06](06-ADAPTIVE-MODELS.md) |
| Supervisor | LLM chooses action | genuinely unclear route | invented/unsafe actions / allowlist + executor | [AA-03](03-PLANNER-SUPERVISOR.md) |
| GOAP | pre/postconditions, goal | alternate paths | unreachable goal, invalidated facts / replan | [AA-04](04-GOAP-P2P-BLACKBOARD.md) |
| P2P | readiness by data | independent producers | duplicate triggers, conflicts / stable keys | AA-04 |
| Blackboard | central conflict policy | incremental shared knowledge | quiescence not goal / explicit termination | AA-04 |
| Voting | aggregate independent answers | multi-dimensional critique | common bias / independent evidence | [AA-05](05-VOTING-DEBATE-BDI.md) |
| Debate | critique rounds, judge | competing hypotheses | convergence not truth / cap+oracle | AA-05 |
| BDI | beliefs/desires/intentions | dynamic priorities | unsafe preemption / safe checkpoint | AA-05 |
| Decision Router | typed decision scores | multi-intent | uncalibrated scores / abstain+auth | [AA-07](07-DECISION-MODELS.md) |

Use this table to choose the smallest sufficient pattern. Goal-oriented planning here is finite monotonic fact search; it does not replace stateful saga. Voting/debate and BDI additions from docs are not all demonstrated live in lecture. Pattern availability and APIs depend on experimental version. Current docs may include later patterns; pinned tag source wins. [Reliability](09-RELIABILITY-OBSERVABILITY.md), [durability](08-DURABLE-WORKFLOWS.md), [security](../security/README.md).
