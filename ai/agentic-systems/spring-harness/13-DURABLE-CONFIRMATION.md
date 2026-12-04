# SA-HARNESS-13 · Native tool confirmation и durable resume

**GA follow-up към лекцията, не твърдение за октомврийски live demo.** Spring AI 2.1 `@Tool(requiresConfirmation = true)` и ToolCallingManager поддържат pause на целия reply преди side effect, ако е нужно потвърждение. Всички pending calls трябва да имат explicit decisions; rejected call не се изпълнява и получава tool response. Fresh manager може да resume-не от trusted stored prompt/reply и decisions. Framework не удостоверява identity и не прави произволен business method idempotent.

```mermaid
sequenceDiagram
    participant H as Harness
    participant S as Session / checkpoint
    participant U as Authenticated approver
    participant D as AA-08 domain transaction
    H->>H: manager requires confirmation
    H->>S: persist trusted pending reply
    U->>H: explicit decision for stored action
    H->>S: reload exact proposal
    H->>D: approve with owner, revision, event id
    D->>D: lock + inbox/effect/outbox
    D-->>H: APPLIED or REPLAY
```

[ToolLoopTest](lab/src/test/java/bg/hristomanov/education/harness/ToolLoopTest.java): паузира whole batch, deny leaves counters zero, incomplete/unknown decisions reject, replay on naive tool causes duplicate effect (negative control). [PostgresSessionIT](lab/src/test/java/bg/hristomanov/education/harness/PostgresSessionIT.java) uses actual session JDBC repository; rebuild Spring context, retrieve stored assistant tool call, reject чужд tenant at domain load, allow only stored confirmation, invoke twice; [existing AA-08 ApprovalWorkflow](../lab/src/main/java/bg/hristomanov/education/agentic/ApprovalWorkflow.java) atomically writes inbox, effect, outbox once. [Canonical schema](../lab/src/main/resources/education/agentic/approval-schema.sql) is shared with the existing PG tests; no duplicate implementation.

Това е fixture с trusted actor/event/revision/amount и едно approved action. Не claim-ваме production approval UI или durable workflow engine за произволни multi-tool calls. В production bind decision към exact pending payload, approver, TTL, tenant, policy version и revision; protect storage from user modification; re-authorize on resume; recover gaps between session log and domain commit via idempotency/outbox. За отказ persist rejection explicitly; не bypass-вай failure. Oracle остава [AA-08 design boundary](../08-DURABLE-WORKFLOWS.md), няма Oracle runtime test.

[Tool confirmation reference](https://docs.spring.io/spring-ai/reference/api/tools/tool-call-confirmation.html).
