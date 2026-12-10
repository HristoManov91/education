# ACA-06 · Layered guardrails и transaction boundaries

P1 · [Maarten Vandeperre & Lutske van der Meer — AI without spaghetti: Clean architecture in the age of AI](https://www.youtube.com/watch?v=E--oDq3X74E), 36:00–38:55. Авторите разграничават technical input/output/prompt-injection controls от functional rules (нарочно забавната policy за pineapple pizza). Нашето правило е конкретно synthetic catalog policy: Kind.PIZZA + ingredient exactly pineapple, case-insensitive after trim, is invalid. Това не е универсално кулинарно правило или пълна multilingual allergen classifier; неправилна model classification може да изисква independent review.

| Boundary | Executable fixture | Production obligations |
| --- | --- | --- |
| Input/infrastructure | PNG only; 512 KiB; ImageIO decoder verifies format and max 2048×2048 pixels | Request limits before buffering, sandbox/decoder patches, content scanning, time/resource bounds |
| Model/output adapter | Max 8192 UTF-16 chars, exact JSON field set/types, refuse unsupported output, sanitized exception | Provider-side token limits, network deadlines, privacy, explicit retry budget |
| Application | Preview never writes; separately reviewed publish; reject ambient Spring transaction at composition root | Authenticated caller, approval binding, authorization, idempotency, external call outside DB lock |
| Domain | Required title/kind/ingredients/directions and narrow pizza rule | Trusted business ontology, independent source-fidelity checks |

An additional concrete finding from original [branch 05 importFromImage](https://github.com/luma-repositories/leo-by-lutske-and-maarten/blob/05-change-ocr-implementation-to-ai/backend/src/main/java/be/lutske/leolegacy/interfaceadapter/rest/RecipeImportResource.java): method has @Transactional and invokes extraction before persistence. Avoid keeping a DB transaction open during unpredictable external AI inference; a method without @Transactional can still join an ambient caller transaction.

```mermaid
sequenceDiagram
    participant U as Trusted caller
    participant P as Preview use case
    participant M as AI adapter
    participant W as Publish use case
    participant DB as PostgreSQL
    U->>P: preview outside transaction
    P->>M: validated image
    M-->>P: typed recipe
    P-->>U: proposal, zero writes
    U->>U: independent review
    U->>W: publish reviewed value
    W->>DB: begin / insert recipe and ingredients
    DB-->>W: commit or rollback
```

[RecipeApplication](lab/verification/src/main/java/bg/hristomanov/education/cleanai/wiring/RecipeApplication.java) is the explicit composition root with guard against ambient Spring transaction. [TransactionalRecipePublisher](lab/adapter-jdbc/src/main/java/bg/hristomanov/education/cleanai/adapterjdbc/TransactionalRecipePublisher.java) wraps only publication via TransactionTemplate; [JdbcRecipeCatalog](lab/adapter-jdbc/src/main/java/bg/hristomanov/education/cleanai/adapterjdbc/JdbcRecipeCatalog.java) requires actual transaction/resource. The decorator uses default REQUIRED propagation; guard prevents ambient transaction in this composition. Not a guarantee about callers bypassing the boundary, remote transactions, or raw JDBC use outside Spring. [PostgresRecipePublicationIT](lab/verification/src/test/java/bg/hristomanov/education/cleanai/verification/PostgresRecipePublicationIT.java) uses actual PostgreSQL 17/Testcontainers, Flyway V1 schema and JDBC transaction manager; verifies no transaction or DB resource during scripted model call, actual DB commit, later ingredient insert failure rolls back prior rows, no write on failure or ambient transaction. No real approval UI/durable state; explicit publish call represents already reviewed data. Reuse [AA-08 durable approval](../08-DURABLE-WORKFLOWS.md) for a real approval lifecycle.

## PostgreSQL / Oracle

The executable schema is [PostgreSQL V1](lab/adapter-jdbc/src/main/resources/db/aca/V1__recipe_catalog.sql), with UUID, VARCHAR, INTEGER and PK/FK. Oracle 19c would use RAW(16) (or consistently encoded VARCHAR2) for UUID, NUMBER for integral values, VARCHAR2(... CHAR/BYTE) with deliberately chosen length semantics and driver mapping. Java String.length counts UTF-16 code units, not DB bytes or Unicode code points; align validation with actual column constraints. Both engines have DML transaction/rollback; DDL implicit commit in Oracle differs from typical transactional PostgreSQL DDL. Keep engine-specific migrations and run real engine tests before deployment; Oracle here is design-only. [VM-25 Flyway](../../../database/sql-labs/docs/VM-25-FLYWAY-MIGRATIONS.md) and [AS-07 guardrails](../../security/07-GUARDRAILS-APPROVAL.md) remain canonical.

## Source-verified transaction decorator

<!-- education-snippet: lab/adapter-jdbc/src/main/java/bg/hristomanov/education/cleanai/adapterjdbc/TransactionalRecipePublisher.java#publish-transaction -->
```java
@Override public void publish(UUID id, Recipe reviewed) {
    transactions.executeWithoutResult(status -> publisher.publish(id, reviewed));
}
```

## AI-S45 — secure extraction and fidelity

[AS-15](../../security/15-SECURE-EXTRACTION.md) adds read-only extraction, strict financial validation and independent source evidence before an ACCEPTED proposal. The extraction result is not payment approval. PostgreSQL/Oracle transactional publication and real persistence evidence remain separate.

### AI-S50 — Embedded enterprise execution

[AA-20](../20-EMBEDDED-AI-EXECUTION.md) — No DB transaction across remote inference; current version and scope are checked again at publication.
