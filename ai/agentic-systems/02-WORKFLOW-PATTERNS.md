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
