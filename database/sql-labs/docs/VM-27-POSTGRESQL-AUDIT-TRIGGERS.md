# VM-27 · Transactional audit triggers vs Envers and CDC (P1)

## Production case
Multiple applications and maintenance scripts change business data, bypassing JPA listeners. Need committed old/new values regardless of writer. An independent log service invoked before commit may incorrectly record rolled-back state.

```sql
CREATE FUNCTION capture_audit() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  INSERT INTO audit_log(operation,before_value,after_value)
  VALUES(TG_OP,
    CASE WHEN TG_OP <> 'INSERT' THEN OLD.amount END,
    CASE WHEN TG_OP <> 'DELETE' THEN NEW.amount END);
  RETURN NULL;
END $$;
CREATE TRIGGER capture AFTER INSERT OR UPDATE OR DELETE ON audit_item
FOR EACH ROW EXECUTE FUNCTION capture_audit();
```

AFTER row trigger participates in transaction. INSERT has NEW, DELETE OLD, UPDATE both. Statement trigger fires once per statement; row trigger per affected row. Trigger writes roll back with domain data; it is NOT an independent record of attempted/failed changes, an immutable tamper-proof ledger, or durable cross-service delivery. TRUNCATE doesn't fire row DELETE triggers; privileged users can disable/change triggers; DDL not captured by row trigger. Protect audit schema/permissions, define retention and access controls, exclude/redact secrets/PII; capture actor from a trusted source (DB role may be shared by app, application-set context needs trust and pool reset). Add schema version and stable business identifier in production; demo table is intentionally minimal.

| Approach | Use when | Avoid/limits | Trade-off |
| --- | --- | --- | --- |
| DB row trigger | audit all normal DML writers in same DB | not failed attempts / not tamper-proof | atomic old/new; write cost, hidden DB coupling |
| Hibernate Envers | ORM entity history and revisions | bulk/native writes bypass ORM hooks | entity-aware history; ORM-specific |
| Transactional outbox | publish domain events reliably | not arbitrary row audit | explicit domain payload, relay/consumer complexity |
| CDC | capture committed changes from WAL | not synchronous validation, lag/retention | external stream; operational complexity |
| Independent security audit | capture denied attempts, external accountability | can't infer committed business state | separate trust/storage and correlation |

[PostgresSqlCorrectnessIT](../src/test/java/bg/hristomanov/education/sql/PostgresSqlCorrectnessIT.java) rowAuditTriggerCapturesOldNewAndRollsBackWithBusinessTransaction: insert 10, update to 20, tentative update to 30 logged inside TX then rolled back, delete; final audit records only committed INSERT/UPDATE/DELETE. Sequence gaps from rollback are allowed. Test does not implement actor identity, privileged tampering protection or CDC.

Sources: [Vlad PostgreSQL audit triggers](https://vladmihalcea.com/postgresql-audit-logging-triggers/) (index link, follow-up 429; primary evidence PG17), [trigger behavior](https://www.postgresql.org/docs/17/trigger-definition.html), [VM-27 auditing](../../../persistence/hibernate-performance/docs/VM-27-AUDITING-CDC.md). Oracle/MySQL trigger syntax and CDC remain separately verified/manual.

## Oracle 19c — сравнение на диалектите

Oracle 19c: DML row trigger използва :OLD/:NEW и INSERTING/UPDATING/DELETING, а нормалният audit insert участва в същата транзакция. PRAGMA AUTONOMOUS_TRANSACTION е отделен transaction contract: commit на audit може да оцелее при rollback на parent operation; не го използвай за история само на committed changes. Oracle DDL implicit commits са допълнителен риск при manual setup. За security audit/CDC не приравнявай trigger, Unified Auditing, LogMiner и Envers.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#audit). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.

## Audit lifecycle extension

[Entity listeners, audit metadata and revision history](../../../persistence/hibernate-performance/docs/VM-27-ENTITY-LISTENERS-AUDITING.md) — current ORM/Spring APIs, rollback and bypass boundaries, PostgreSQL/Oracle comparison.

## Practical extension: actor lifecycle and WAL versus audit

[VM-27 CDC](VM-27-CDC-LOG-DECODING-AND-RECOVERY.md) adds actual PG17 multi-row audit, unique audit IDs, transaction-local actor reset and logical decoding. Oracle19c manual trigger/outbox assertions use session-scoped CLIENT_IDENTIFIER with explicit clear (not authenticated user proof). Ordinary DML trigger audit and security auditing remain distinct. [Operations runbook](VM-27-CDC-OPERATIONS-RUNBOOK.md).

## Phase X source recheck
The original PostgreSQL audit trigger article was directly retrieved on 2026-12-01. Use stable audit event IDs rather than relying on (entity, operation, CURRENT_TIMESTAMP), which can collide within one transaction. See [source caveats](VM-13-NESTED-SQL-AND-IDENTITY.md) and existing CDC/audit tests; no duplicated fixture.
