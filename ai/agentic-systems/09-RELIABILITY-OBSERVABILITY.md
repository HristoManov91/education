# AA-09 · Fault tolerance, guardrails and observability

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 24–28, 38–42:20. Quarkus SmallRye/MicroProfile fault tolerance annotations and Dev UI topology/execution details, LGTM stack, Langfuse and LangSmith discussed. Speaker screenshot cost is a single demonstration, not production benchmark. Distinguish topology (what could run) from trace (what actually ran), model usage and bill; do not sum overlapping durations as wall time.

| Concern | Required boundary/evidence |
| --- | --- |
| Retry | known transient, idempotent read; cap, backoff/jitter, deadline |
| Timeout | caller deadline is not guarantee work stopped |
| Bulkhead | bounded fan-out/queue, separate provider and DB pools |
| Guardrails | input/output/tool args, actual auth and side effects in domain service |
| Telemetry | run/task/agent/attempt/model/version, status, duration, input/output/cache usage, cost where known; no raw sensitive payload |
| Eval | independently labeled outcome and adversarial cases; trace is not quality |

[RemoteBoundary.read](lab/src/main/java/bg/hristomanov/education/agentic/RemoteBoundary.java) returns explicit fallback indicator + attempt/outcome trace for known transient read. Authorization exceptions propagate immediately; no retry of uncertain write. [4 tests](lab/src/test/java/bg/hristomanov/education/agentic/RemoteBoundaryTest.java) include route checks. Tiny deterministic retry loop no actual timeout/backoff/circuit breaker/telemetry export; use canonical [fault tolerance](../../spring/reliability/fault-tolerance/README.md), [OTel runtime](../../spring/observability/otel-agent-demo/README.md), [security](../security/README.md), [AI evaluation](../evaluation/README.md). Application should enforce max rounds/tool calls and cost, preserve cancellation status and reconciliation.

Decision: add observability and fault policy proportionate to effect risk; don't log customer prompt or secrets by default. Benefit diagnose actual execution, cost storage/latency/privacy. Alternative simple structured logs and manual review for low-volume service. Proof existing real infrastructure tests plus narrow local policy. No actual Langfuse/SmallRye benchmark or AI cost invoice.

## LangChain4j advanced runtime extension

[LAR-01–11](langchain4j-runtime/10.md) extends this chapter with actual LangChain4j 1.22.0/beta32 runtime evidence. Original pure teaching policy remains canonical. Scripted inference; tagged cap/recovery limits documented, no live models or new database runtime.

### AI-S50 — Embedded enterprise execution

[AA-20](20-EMBEDDED-AI-EXECUTION.md) — Atomic multi-resource admission, queue cancellation and unknown terminal outcomes; observe reconciliation.
