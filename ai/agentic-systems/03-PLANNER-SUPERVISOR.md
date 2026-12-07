# AA-03 · Supervisor & pluggable Planner

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 05:45–11:45. Supervisor lets model propose next agent; planner SPI decides next action from context. Authors extracted previous workflow patterns behind same abstraction, composition and own planner.

In pinned tag 1.22.0, Planner has init(InitPlanningContext), firstAction/nextAction(PlanningContext), actions call/done/noOp/suspend and additional executionState/restoreExecutionState hooks. A Supplier creates a fresh planner for each execution; no shared mutable cursor. These extra state/resume hooks are verified in tagged source, not a verbatim slide API. [Planner](https://github.com/langchain4j/langchain4j/blob/1.22.0/langchain4j-agentic/src/main/java/dev/langchain4j/agentic/planner/Planner.java).

[Actual custom planner test](lab/src/test/java/bg/hristomanov/education/agentic/FrameworkAdaptersTest.java) calls plannerBuilder, uses cursor and supplied subagents, repeats same flow to check no cursor leak. It is intentionally not a durable planner (no state restoration implemented). [WorkflowEngine](lab/src/main/java/bg/hristomanov/education/agentic/WorkflowEngine.java) treats supervisor proposal as selected IDs; unknown agent, unmet prerequisites or conflicting output rejected before execution. Empty selection without goal returns NO_PLAN. Trusted goal/authorization independent from model's "done" text.

Bad: allow arbitrary tool names/arguments from supervisor, allow self-declared completion. Good: narrow registered operations, validated typed input, max invocations/cost/deadline, independent completion predicate. If a valid fixed sequence exists, no LLM planning required. Do not mix this runtime planner with coding task scheduler [AE-FLEET-02](../agentic-development/fleet/02-TASK-DAG.md).

Decision: dynamic planner only when route depends on uncertain evidence. Benefit flexibility/composability; cost model calls, risk and reproducibility. Alternative deterministic conditional or goal planner. Proof: real SPI + scripted model, invalid plan negatives; no live LLM supervisor.

[AGW-06](governed-workflows/06-WORKFLOW-COMPILER.md): once a known workflow is independently validated, compile a versioned graph to fixed Java calls; no model-owned control flow or automatic permission escalation.

## LangChain4j advanced runtime extension

[LAR-01–11](langchain4j-runtime/05.md) extends this chapter with actual LangChain4j 1.22.0/beta32 runtime evidence. Original pure teaching policy remains canonical. Scripted inference; tagged cap/recovery limits documented, no live models or new database runtime.
