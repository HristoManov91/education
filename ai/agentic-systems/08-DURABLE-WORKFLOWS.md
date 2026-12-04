# AA-08 · Durable workflows and human approval

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 42:20–43:58. Quarkus Flow pause/resume, Kafka events and persistent workflows. [Workshop step 04](https://quarkus.io/quarkus-workshop-langchain4j/section-3/step-04/) uses Kafka CloudEvents and in-memory trip state; [step 05](https://quarkus.io/quarkus-workshop-langchain4j/section-3/step-05/) introduces PostgreSQL persistence. Workflow instance state, business proposal state, AgenticScope/planner state and chat memory are different stores. Do not claim an arbitrary mid-agent LLM/tool call resumes exactly once.

```mermaid
stateDiagram-v2
  [*] --> WAITING: persist proposal
  WAITING --> ACCEPTED: matching authorized approval
  WAITING --> REJECTED: matching authorized rejection
  ACCEPTED --> [*]
  REJECTED --> [*]
```

Our implementation is Spring Boot/JdbcTemplate/TransactionTemplate, not Quarkus Flow. Persist quote before human wait (no open transaction); event carries exact revision/cents, stable event ID. Authenticated tenant+owner must match. Row SELECT FOR UPDATE serializes competing decisions. In one DB transaction: inspect duplicate, insert inbox, local acceptance effect (only if approved), change terminal state, insert outbox. Exact replay returns REPLAY; different payload same event denied; stale revision/amount/terminal denied. Rollback all on DB failure. [Code](lab/src/main/java/bg/hristomanov/education/agentic/ApprovalWorkflow.java), [six PostgreSQL17 IT](lab/src/test/java/bg/hristomanov/education/agentic/PostgresApprovalWorkflowIT.java) close and restart actual Spring context against same DB; race competing decisions and fail final outbox insert. Not a process crash mid-provider-call or Kafka relay proof.

### PostgreSQL vs Oracle
PG17 test uses bigint, boolean, varchar and composite PK. Oracle19c has NUMBER(19,0) + explicit Java long bound, NUMBER(1) CHECK(0,1) for SQL boolean, VARCHAR2; Oracle23ai+ SQL BOOLEAN support is version-specific. SELECT FOR UPDATE and transactions exist on both, lock timeout/deadlock/error codes and DDL semantics differ; Oracle DDL implicit commit. Use Flyway/Liquibase per engine, same business invariants, separate real tests; no Oracle runtime claim. Need durable relay/idempotent consumer and external payment idempotency/reconciliation; local unique effect != exactly once external side effect. See [Outbox](../../spring/messaging/outbox-inbox/README.md), [Saga](../../spring/messaging/saga/README.md), [Idempotency](../../spring/reliability/idempotency/README.md).

Decision: persist when human wait or restart matters, not every stateless read. Gain resume, audit and dedup; cost schema, migrations, retention, recovery. Alternative synchronous deterministic service when no wait. No external model or Kafka dependency in this lab.
