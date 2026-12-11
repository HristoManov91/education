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

### Проверима транзакционна граница

Един TransactionTemplate обхваща inbox, effect, status и outbox. Външни network calls не участват в транзакцията.

<!-- education-snippet: lab/src/main/java/bg/hristomanov/education/agentic/ApprovalWorkflow.java#durable-approval -->
```java
public Outcome approve(Identity actor, String id, Approval approval) {
    return Objects.requireNonNull(tx.execute(transaction -> {
        Checkpoint checkpoint = find(actor.tenant(), id, true);
        if (checkpoint == null || !checkpoint.owner().equals(actor.user())) return Outcome.DENIED;
        List<Approval> prior = db.query("""
                SELECT event_id,revision,cents,accepted FROM aa_inbox
                WHERE tenant=? AND workflow_id=? AND event_id=?
                """, (rs, row) -> new Approval(rs.getString(1), rs.getLong(2), rs.getLong(3), rs.getBoolean(4)),
                actor.tenant(), id, approval.eventId());
        if (!prior.isEmpty()) return prior.getFirst().equals(approval) ? Outcome.REPLAY : Outcome.DENIED;
        if (checkpoint.status() != Status.WAITING || checkpoint.revision() != approval.revision()
                || checkpoint.cents() != approval.cents()) return Outcome.STALE;
        db.update("INSERT INTO aa_inbox VALUES (?,?,?,?,?,?)",
                actor.tenant(), id, approval.eventId(), approval.revision(), approval.cents(), approval.accepted());
        if (approval.accepted()) {
            db.update("INSERT INTO aa_effect VALUES (?,?,?)", actor.tenant(), id, checkpoint.cents());
        }
        Status status = approval.accepted() ? Status.ACCEPTED : Status.REJECTED;
        db.update("UPDATE aa_workflow SET status=? WHERE tenant=? AND id=?",
                status.name(), actor.tenant(), id);
        db.update("INSERT INTO aa_outbox VALUES (?,?,?,?)", actor.tenant(), id, approval.eventId(), status.name());
        return Outcome.APPLIED;
    }));
}
```

### PostgreSQL vs Oracle
PG17 test uses bigint, boolean, varchar and composite PK. Oracle19c has NUMBER(19,0) + explicit Java long bound, NUMBER(1) CHECK(0,1) for SQL boolean, VARCHAR2; Oracle23ai+ SQL BOOLEAN support is version-specific. SELECT FOR UPDATE and transactions exist on both, lock timeout/deadlock/error codes and DDL semantics differ; Oracle DDL implicit commit. Use Flyway/Liquibase per engine, same business invariants, separate real tests; no Oracle runtime claim. Need durable relay/idempotent consumer and external payment idempotency/reconciliation; local unique effect != exactly once external side effect. See [Outbox](../../spring/messaging/outbox-inbox/README.md), [Saga](../../spring/messaging/saga/README.md), [Idempotency](../../spring/reliability/idempotency/README.md).

### Separate recoverability contracts

[AS-07](../security/07-GUARDRAILS-APPROVAL.md) owns authenticated consent: exact pending payload, approver, current grant and validity. AA-08 owns durable local business state and transactional effects. [SA-HARNESS-13](spring-harness/13-DURABLE-CONFIRMATION.md) reuses the actual AA-08 schema and service; [LAR-09](langchain4j-runtime/09.md) adds two-process serialized agentic scope recovery; [ACT-06](../agentic-development/agent-control-theory/06.md) adds an actual typed local H2 workflow. Session restore, scope restore, workflow reopen and business commit are different proofs. A successful framework resume cannot establish exactly-once external effects. For a database-backed invariant reuse an independent engine-specific transaction test.

Decision: persist when human wait or restart matters, not every stateless read. Gain resume, audit and dedup; cost schema, migrations, retention, recovery. Alternative synchronous deterministic service when no wait. No external model or Kafka dependency in this lab.


Native Spring AI 2.1 confirmation integration reuses this actual ApprovalWorkflow and canonical schema: [SA-HARNESS-13](spring-harness/13-DURABLE-CONFIRMATION.md).

## LangChain4j advanced runtime extension

[LAR-01–11](langchain4j-runtime/09.md) extends this chapter with actual LangChain4j 1.22.0/beta32 runtime evidence. Original pure teaching policy remains canonical. Scripted inference; tagged cap/recovery limits documented, no live models or new database runtime.

[AA-15 MCP Tasks](15-MCP-TASKS.md) extends the wire lifecycle with persisted task status and PG row-lock tests. Task completion is not proof of business-effect idempotency; AA-08 remains canonical for the transaction/inbox/outbox contract.

## AI-S48 — governed software factory

[AGW-10](governed-workflows/10-SOFTWARE-FACTORY.md) adds a separate project queue lifecycle: committed STARTING, expiry into RECONCILE, independently confirmed existing run or terminal no-effect before a bounded retry, exact candidate integration and durable transition journal. [PG17/Oracle19c SQL and locking notes](governed-workflows/factory-lab/DATABASES.md) are engine-specific; Oracle remains manual. No claim of exactly-once remote effects.

## AI-S51 — Agent-ready API contracts

[AA-21](21-AGENT-READY-API.md) — The impact-plan fixture specializes approval to exact dependency roster and shared parent-row writer lock. It adds real PostgreSQL TOCTOU tests, not a duplicate general approval workflow.
