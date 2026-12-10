# AA-02 · Deterministic workflows: sequential, parallel, conditional, loop

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 05:20–07:00, 09:20–11:45, 21–27. Sequence passes outputs to following agents; parallel independent workers join; conditional predicate selects route; bounded loop improves output. Model-produced content remains nondeterministic even if orchestration is deterministic.

```mermaid
flowchart LR
  A[Product] --> B[Price]
  A --> C[Stock]
  B --> J[Join validated facts]
  C --> J
  J --> Q[Quote]
```

Bad: let every worker modify a shared mutable map, then use partial result after one fails. Good: immutable state snapshot, declared inputs/outputs, distinct output keys, validated join before publish. [WorkflowEngine](lab/src/main/java/bg/hristomanov/education/agentic/WorkflowEngine.java) dispatches pure fixture computations through virtual threads, checks full batch budget and writes only on complete success. Latch test proves overlap, not performance gain. Failure consumes synthetic round cost and leaves previous state. No timeout/cancellation guarantee for arbitrary blocking worker; runtime deadlines and bulkheads separate. Conditional routes only from trusted predicate. Loop and quality budget implemented in [AA-06](06-ADAPTIVE-MODELS.md), not unbounded while(true) driven by a model.

[12 tests](lab/src/test/java/bg/hristomanov/education/agentic/WorkflowEngineTest.java) and [actual framework sequence](lab/src/test/java/bg/hristomanov/education/agentic/FrameworkAdaptersTest.java). LC4j sequenceBuilder typed flow shares outputKey via AgenticScope; actual planner SPI next. Context is per run, not global chat memory. For actual parallel builder/conditionalBuilder/loopBuilder use tag-specific APIs; the core teaching engine is not LC4j's implementation.

Decision: workflow if order/branch invariant known; parallel only independent read/computation or well-designed idempotent effects. Gain predictable orchestration, cost synchronization and lost flexibility. Alternative normal Java methods. Proof: concurrent latch, negative conflict, failure/limit. [Workshop step 2](https://quarkus.io/quarkus-workshop-langchain4j/section-2/step-02/).

[ADP-02 actual ADK hierarchy and bounded loop](design-patterns-extension/02.md) and [ADP-04 actual LC4j parallel mapper](design-patterns-extension/04.md) extend the runnable framework evidence.

## LangChain4j advanced runtime extension

[LAR-01–11](langchain4j-runtime/02.md) extends this chapter with actual LangChain4j 1.22.0/beta32 runtime evidence. Original pure teaching policy remains canonical. Scripted inference; tagged cap/recovery limits documented, no live models or new database runtime.

## Framework-neutral ownership and implementation choices

Typed records validate shape, not truth. The application owns the graph edges, bounded attempts, independent completion criteria and published state. A completed loop with a bad candidate is not success. A runtime that cancels, persists or joins steps does not automatically make business effects idempotent. Durable human decisions and transactional effect recovery belong to [AA-08](08-DURABLE-WORKFLOWS.md).

| Implementation | Distinct evidence |
| --- | --- |
| [ADP-02](design-patterns-extension/02.md) | Actual Google ADK hierarchy, stateDelta and loop cap |
| [LAR-02](langchain4j-runtime/02.md) | Actual LC4j parallel/conditional/loop builders and exact join |
| [BBA-03](../agentic-development/build-the-builder/03.md) | Koog typed graph with bounded repair and verified candidate |
| [ACT-06](../agentic-development/agent-control-theory/06.md) | Typed durable Workflow with local H2 reopen; version-specific supported subset |
| [AGW-06](governed-workflows/06-WORKFLOW-COMPILER.md) | Compile reviewed graph into deterministic Java procedure |

Use the smallest ordinary Java solution that preserves the required invariant. Read one relevant runtime extension after this shared theory, not all implementations as mandatory repeats.

### AI-S50 — Embedded enterprise execution

[AA-20](20-EMBEDDED-AI-EXECUTION.md) — Deterministic-first application orchestration, bounded model fallback and independent verification.
