# VM-14/23/24/25 — UPSERT, MERGE and restartable bulk import/export

> Практическо разширение на [atomic UPSERT](VM-24-ATOMIC-UPSERT.md), [JDBC batch rewrite](VM-14-JDBC-BATCH-REWRITE.md), [Hibernate batching/bulk](../../../persistence/hibernate-performance/docs/VM-14-BATCH-BULK.md) и [migrations](VM-25-FLYWAY-MIGRATIONS.md). [8 real PG17 integration tests](../src/test/java/bg/hristomanov/education/sql/PostgresBulkImportIT.java); [Oracle19c manual lab](../sql/oracle/vm116-upsert-bulk-import.sql) and [exercises](../EXERCISES-BULK-IMPORT.md). Oracle manual-only; no Oracle/JDBC bulk runtime or benchmark. [Database index](../../README.md).

## 1. Production case — importing inspection protocols from a second system

A scheduled job receives many source rows, including repeated business IDs, older revisions, duplicates and occasional invalid input. Another writer may already have changed the same target. A naïve importer checks SELECT then INSERT/UPDATE for each row and commits every successful JDBC batch; retry after a crash can silently overwrite newer data or count the same record twice. A source file that failed to extract might even be mistaken for an empty complete snapshot, causing accidental deletes.

Separate the input format, business key, conflict policy, transaction size and restart identity. Decide whether the input is a **full state snapshot** or **incremental changes**. The lab uses a full-state value per record, a monotonic source revision, non-null (tenant_id,ref) key and integer amount, not a financial ledger or delta accumulation.

~~~mermaid
flowchart TD
    F["Bounded CSV chunk + trusted tenant/job identity"] --> S["Load into staging"]
    S --> V["Validate values and duplicate revisions"]
    V --> R{"Conflict?"}
    R -->|yes| X["Reject / rollback chunk"]
    R -->|no| D["Deterministic one row per business key"]
    D --> U["Version-guarded UPSERT / MERGE"]
    U --> C["Target writes + job receipt in one transaction"]
    C --> A["Commit then acknowledge / checkpoint"]
~~~

Keep job/chunk identity, input fingerprint and transform-version scope stable. The teaching transaction claims a receipt and locks one existing tenant owner before staging. All relevant writers must follow this owner protocol for the precheck to remain valid; direct external writers that bypass it can invalidate the reasoning. In real systems use a documented shared lock/CAS protocol, immutable source revision history or an atomic conflict policy. No cross-database commit guarantee.

## 2. INSERT, ON CONFLICT, MERGE and JPA merge are different operations

| Mechanism | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Insert if absent | INSERT ... ON CONFLICT(key) DO NOTHING | MERGE WHEN NOT MATCHED, or INSERT and handle exact unique constraint |
| Atomic insert/update | ON CONFLICT(key) DO UPDATE ... WHERE | MERGE WHEN MATCHED THEN UPDATE ... WHERE / WHEN NOT MATCHED THEN INSERT; concurrent absent-key race still possible |
| Set-based synchronization | MERGE (since PG15) | MERGE |
| Per-row result | INSERT ... RETURNING; PG17 MERGE RETURNING / merge_action() | DML RETURNING INTO for supported INSERT/UPDATE/DELETE; no MERGE RETURNING in 19c |
| Delete absent source | PG17 WHEN NOT MATCHED BY SOURCE | no direct 19c equivalent; explicit scoped DELETE NOT EXISTS when source is complete |
| Duplicate source | repeated target update in one statement fails (21000) | deterministic MERGE, cannot update same row repeatedly; ORA-30926 possible |
| Key constraints | immediate unique index/constraint, not deferrable arbiter | immediate unique constraint; duplicate ORA-00001 |
| Failed statement | explicit TX failed until rollback/savepoint | ordinarily statement rollback; earlier work may remain |

The original Vlad article from 2017 predates PG MERGE and current Hibernate HQL. Do not equate PG17 MERGE with ON CONFLICT or Hibernate EntityManager.merge with SQL MERGE. JPA merge copies entity state into a managed entity; it does not promise atomic upsert SQL. Hibernate 7.4 HQL also supports insert ... on conflict (provider extension), translating according to dialect. For example, conceptually:

~~~java
session.createMutationQuery("""
    insert into ImportRow (id, value) values (:id, :value)
    on conflict (id) do update set value = excluded.value
    """).setParameter("id", id).setParameter("value", value).executeUpdate();
~~~

ImportRow is illustrative, not the lab entity. Verify generated SQL, version/audit/managed-state and constraint/concurrency semantics on the real dialect. A translated Oracle MERGE does not inherit PG ON CONFLICT's concurrency guarantee. Existing [bulk optimistic locking](../../../persistence/hibernate-performance/docs/VM-14-BULK-OPTIMISTIC-LOCKING.md) proves the danger of bulk DML bypassing @Version; the new tests use actual native SQL, not an HQL/Oracle runtime claim.

### Find or create versus update on conflict

~~~sql
-- PostgreSQL17
INSERT INTO vm116_bulk_state(tenant_id,ref,revision,amount)
VALUES (10,'existing',3,35)
ON CONFLICT(tenant_id,ref) DO NOTHING
RETURNING revision;
~~~

No returned row means no inserted row; not a missing database key. If the operation is get-or-create, read the current row in a subsequent statement at READ COMMITTED and verify business key/fingerprint; account for concurrent deletion or retry as specified by business policy. A single statement combining insert-do-nothing with fallback SELECT can miss a newly committed concurrent row because its statement snapshot predates that commit. Do not issue dummy UPDATE just to obtain RETURNING: it can fire triggers, create versions, lock rows and emit CDC. ON CONFLICT without a specific conflict target for DO NOTHING can ignore an unintended unique conflict; be explicit. Validate key normalization: PG empty string differs from NULL, Oracle treats empty VARCHAR2 as NULL. Never confuse accepted duplicate with authorization or payment idempotency.

For latest full-state synchronization, use explicit version guard:

~~~sql
-- PostgreSQL17
INSERT INTO vm116_bulk_state AS t(tenant_id,ref,revision,amount)
VALUES (10,'existing',3,35)
ON CONFLICT(tenant_id,ref) DO UPDATE
SET revision=EXCLUDED.revision,amount=EXCLUDED.amount
WHERE t.revision<EXCLUDED.revision
RETURNING revision;
~~~

No row returned if an equal/older revision is ignored, even though conflict row may be locked. Compare the current value when a repeated revision has a conflicting payload; never silently last-write-wins unless business rule explicitly permits it. The lab's separate version guard test checks changed vs unchanged results, while staged import checks fingerprint/revision consistency under an owner lock. An additive delta ("balance += amount") needs event-level idempotency and cannot be made safe by replacing an amount based only on revision. See [CDC](VM-27-CDC-LOG-DECODING-AND-RECOVERY.md).

## 3. Concurrency is not solved simply by one statement

~~~mermaid
sequenceDiagram
    participant A as TX A
    participant DB as Unique business key
    participant B as TX B
    A->>DB: INSERT new key (uncommitted)
    B->>DB: ON CONFLICT or MERGE same key
    Note over B,DB: B waits on A
    A->>DB: COMMIT
    alt PG ON CONFLICT DO UPDATE at RC
        DB-->>B: Conflict branch updates row
    else PG17 MERGE chose unmatched INSERT
        DB-->>B: 23505 unique violation
    end
~~~

Both PG and Oracle preserve uniqueness through constraints. PG ON CONFLICT DO UPDATE provides insert-or-update behavior under READ COMMITTED unless independent errors intervene. PG17 MERGE does not guarantee retrying the match as an UPSERT conflict branch when concurrent INSERT wins. The new PG test establishes first uncommitted insert, starts the competing statement on another physical connection, observes the lock dependency through pg_blocking_pids, then commits A. It expects ON CONFLICT success and PG17 MERGE SQLSTATE 23505. Timeout is a bounded test guard, not measured performance. Under higher isolation serialization failures may need a whole transaction retry. Existing [two-worker UPSERT tests](../src/test/java/bg/hristomanov/education/sql/PostgresUpsertLabIT.java) remain separate.

Oracle19c analogous MERGE absent-key race can raise ORA-00001 after wait. Test actual Oracle driver/DB and exact constraint; do not assume "MERGE retries internally". [Manual two-session exercise](../EXERCISES-BULK-IMPORT.md) and [transaction lab](../../transaction-labs/ORACLE-TRANSACTION-EXERCISES.md). For duplicate intended get-or-create, rollback failed business unit and read/verify in fresh transaction; for true transient concurrency failure use bounded retry with correct idempotency. PostgreSQL 23505 leaves explicit transaction failed; Oracle ordinary statement error may leave earlier DML pending, which is not permission to commit partial work. Oracle MERGE update cannot modify target columns used in ON. Oracle ON should represent identity, and use matched UPDATE WHERE for the version policy. Putting the version test in ON may make an existing key look absent and cause a duplicate insert.

## 4. Set-based staging, duplicate sources and deletion safety

Multiple source records for the same key are common. Neither PG upsert nor MERGE defines an arbitrary source winner for repeated target update. Reject contradictory payload for the same business revision; permit exact duplicates; choose highest revision with deterministic tie-breaker after validation:

~~~sql
SELECT ref,revision,amount FROM (
  SELECT ref,revision,amount,
         ROW_NUMBER() OVER (PARTITION BY ref ORDER BY revision DESC,line_no DESC) rn
  FROM vm116_bulk_stage
) ranked WHERE rn=1;
~~~

The source has one trusted tenant per chunk; in a multi-tenant staging table partition and filter by tenant/job too. Do not use line number as a business version: it breaks across retransmission/reordered files. Use PK/unique constraints on target, reject malformed key/type/range, check same-current-revision mismatch. When available, use immediate uniqueness on source identity/history. The PG fixture rejects repeated source updates with SQLSTATE 21000 for both commands, and validates all before applying stage. Oracle MERGE is deterministic, so repeated matches are invalid as a general contract even if some no-op duplicate cases appear to pass. Do not rely on a particular ORA-30926 outcome or ordering.

PG17 MERGE supports multiple action branches and merge_action() with RETURNING. Oracle19c MERGE can DELETE WHERE only a matched row updated by that statement (predicate uses updated values); not equivalent to PG17 NOT MATCHED BY SOURCE. For a complete snapshot, a separate scoped DELETE WHERE NOT EXISTS with transaction/owner protocol may be necessary on Oracle; use explicit tenant, complete-source manifest, expected counts/threshold, review and transaction. Never delete missing rows from incremental data, failed/partial snapshot or unvalidated empty extract. PG test uses a verified complete tenant-30 fixture and confirms tenant 40 unaffected. A production complete-snapshot replacement also needs concurrency protocol, deletes/version tombstones if downstream and audit. No automatic delete in staged incremental import.

## 5. JDBC batching, set-based SQL and engine-specific bulk loading

| Approach | Use when | Limits / cost |
| --- | --- | --- |
| JPA persist + flush/clear | entity callbacks, relations and lifecycle are important | managed memory, ID generator, batches; clearing detaches objects |
| StatelessSession / JDBC addBatch | simple homogeneous bound DML | fewer ORM guarantees; transaction and error handling explicit |
| INSERT SELECT / MERGE | source data already relational; set-based validation | large transactions, locks, redo/WAL, source cardinality |
| PG COPY FROM STDIN | file/stream ingestion to staging | PG-specific protocol; not upsert; failure/encoding/validation |
| Oracle standard PreparedStatement batch | homogeneous application writes | driver counts/errors and resource budget; no pgJDBC rewrite property |
| Oracle PL/SQL FORALL, BULK COLLECT LIMIT | DB-local procedural array DML | PL/SQL memory and explicit error/retry semantics; prefer plain set-based SQL when possible |
| Oracle SQL*Loader / external tables | DBA-approved large file load | file/directory permissions, loader-specific commit and rejection rules, direct-path restrictions |

Driver flags differ: pgJDBC reWriteBatchedInserts, MySQL Connector/J rewriteBatchedStatements, SQL Server useBulkCopyForBatchInsert apply only to the compatible drivers/SQL. Oracle proprietary update batching was deprecated and is no-op with 12.2+ Oracle driver; use standard JDBC addBatch/executeBatch for PreparedStatement. Oracle INSERT ALL is a distinct SQL operation, not a driver flag. Older articles' measured timings are historical; compare actual same-workload server execution counts, JDBC calls, rows, memory, WAL/redo, and latency separately. See [VM-14 rewrite](VM-14-JDBC-BATCH-REWRITE.md). No MySQL/SQL Server runtime or new driver added.

On error, BatchUpdateException.getUpdateCounts can describe completed/failed entries or SUCCESS_NO_INFO (-2) / EXECUTE_FAILED (-3) according to driver; counts are not committed rows. In an atomic chunk rollback entire unit, not just failed entry. Partial success requires intentionally defined quarantine, receipt, retry and reconciliation. Oracle FORALL SAVE EXCEPTIONS continues other iterations and raises ORA-24381 after collecting errors (SQL%BULK_EXCEPTIONS ERROR_INDEX/ERROR_CODE). The Oracle manual fixture catches it, asserts two successful inserts still pending, rolls back and verifies zero persisted. FORALL is not a JDBC round-trip promise. Use bounded BULK COLLECT with cursor:

~~~sql
-- PL/SQL outline; table and cursor types defined by the particular job.
-- OPEN source_cursor;
-- LOOP
--   FETCH source_cursor BULK COLLECT INTO rows LIMIT 1000;
--   EXIT WHEN rows.COUNT=0;
--   FORALL i IN 1..rows.COUNT
--     INSERT INTO staging(id,amount) VALUES(rows(i).id,rows(i).amount);
-- END LOOP;
-- CLOSE source_cursor;
-- Caller owns commit/rollback. Handle errors and cursor cleanup explicitly.
~~~

Process the final partial batch before terminating (COUNT=0); no unbounded bulk collection for millions of rows. Dense indexes shown; sparse collections require INDICES OF/VALUES OF and correct error mapping. Oracle DML error logging (LOG ERRORS / DBMS_ERRLOG) is another explicit partial-policy feature with operation/type/constraint restrictions; do not claim it catches every error, especially unique errors in MERGE/UPDATE or direct path. SQL*Loader conventional/direct modes can save/commit loads in their own units; external tables read server-side files with directory permissions. Do not assume one application rollback reverses a completed loader job or DDL. Direct path, APPEND and NOLOGGING require DBA/recovery/standby/audit review; not enabled here.

## 6. PostgreSQL COPY import/export — actual CSV contract

Use client-side pgJDBC CopyManager with a fixed SQL shape and an owned connection:

~~~java
var copy = connection.unwrap(org.postgresql.PGConnection.class).getCopyAPI();
long accepted = copy.copyIn(
    "COPY vm116_stage FROM STDIN WITH (FORMAT csv)",
    inputReader);
long exported = copy.copyOut(
    "COPY (SELECT id,label FROM vm116_bulk_csv ORDER BY id) TO STDOUT WITH (FORMAT csv,HEADER)",
    outputWriter);
~~~

Close owned input/output, bound chunks and leases; do not share connection while COPY protocol is active. COPY SQL here is fixed trusted text; table names, query fragments and file paths are not JDBC bind positions. Use fixed allowlisted queries and parameterized staging work; never accept arbitrary SQL/path from API. COPY TO/FROM file is **server-side** filesystem, requires special privileges; psql backslash-copy and STDIN/STDOUT use client streams. Prefer the latter to granting server file access to app. For large production files use streaming Reader/Writer or byte streams with explicit encoding; the test uses small in-memory strings, not a memory benchmark. A CSV record can contain a newline, comma or escaped quote; never use split(",") or count physical lines as record count. PG CSV default distinguishes unquoted empty field (NULL) and quoted empty field (empty string); Oracle VARCHAR2 cannot preserve that distinction without additional flag/encoding. Define HEADER MATCH, explicit column order, delimiter/quoting, encoding, null marker, decimal/timezone conventions and reject policy. Use a standard parser/DB facility rather than concatenating comma-separated values. For exports that users may open in spreadsheets, apply appropriate formula-injection and access/redaction policies without corrupting raw interchange; not a generic CSV escaping solution.

PG17 COPY FROM with ON_ERROR ignore can discard input **conversion** failures in supported text/CSV mode. It is not generic row-validation or constraint-error logging. Default stop; reject/reconcile intentionally. Tests demonstrate two accepted rows out of three with invalid integer, then CHECK violation 23514 even with ignore, explicit transaction 25P02, rollback preserving prior committed data. For audited imports prefer raw staging + classified quarantine or all-or-nothing chunk and exact error accounting rather than silently ignoring rows. Inspect server notices, expected accepted/rejected counts, do not claim file fully loaded from accepted count alone.

For Oracle choose client JDBC PreparedStatement batch or SQL*Loader/external table with approved environment and explicit CSV/null/character encoding policy; no native PG COPY equivalent. Oracle external table access driver and file permissions are deployment-specific. SQLcl CSV export or a proper application streaming writer is another alternative; verify version/options. File/object storage writes are not part of local DB transaction: write to temporary target, close/validate checksum/count, atomically publish/rename where supported, clean up incomplete output, and tie export to a defined consistent snapshot. COPY query can return consistent statement result; long-running exports consume DB resources. [VM-18 streaming](../../transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md) and [VM-13 pagination](VM-13-ADVANCED-PAGINATION.md) cover alternatives.

## 7. Restartable import: what the tests really establish

The [eight PG tests](../src/test/java/bg/hristomanov/education/sql/PostgresBulkImportIT.java) are small real DB correctness fixtures:
- Conditional revision guard and empty RETURNING for ignored conflict.
- Duplicate source cardinality failures (21000) in PG UPSERT and MERGE.
- PG17 MERGE action output plus scoped complete-snapshot deletion.
- Observed lock wait and different concurrent absent-key outcomes.
- CSV import/export/reimport preserving NULL/empty, embedded comma/quote/newline and Unicode.
- PG17 COPY ON_ERROR conversion vs CHECK, failed transaction rollback.
- Bounded stage, deterministic dedupe, revision guard, receipt replay and changed-input conflict.
- Input/target revision conflicts and injected failure before commit roll back receipt and target; retry succeeds.

One owned connection per chunk, owner lock, receipt with SHA-256 of exact input bytes scoped by (tenant,job_id), temporary PG stage ON COMMIT DROP, validate all, one versioned UPSERT, commit. Replay same job/fingerprint has no effect; different job with older/equal matching data changes zero rows. The example uses exact UTF-8 bytes from a String and returns changed row count, not a stored response contract. In production record transform/schema version, job manifest/chunk number, durable result/rejection summary, retry policy and input limits; validate unknown/ambiguous commit by re-reading receipt in a fresh connection. Do not set autocommit true after failed rollback. For multi-chunk jobs, commit each **intentional** independently recoverable chunk with its receipt; whole-job atomicity is not promised. Stage lifecycle: Oracle 19c global temporary table definitions are permanent schema objects, data session/transaction-scoped per ON COMMIT; create via migrations, not implicit-commit DDL within business chunk. Ordinary staging table needs tenant/job isolation and cleanup. The manual script uses one isolated fixed chunk, not a full Oracle receipt implementation.

## 8. Decision contract and checklist

| Technique | Problem / use | When not / trade-off / alternative | Evidence |
| --- | --- | --- | --- |
| ON CONFLICT DO NOTHING / guarded UPDATE | unique-key create/latest state | not arbitrary exactly-once effect; classify conflicting payload; locks and constraint required | PG actual result and race |
| MERGE | set-based sync with validated unique source | absent-key race, accidental deletion, dialect restrictions; explicit insert/update alternative | PG17 action/cardinality/race, Oracle manual |
| Staged import | deterministic validation and bulk application | extra space/write cost/ownership; small jobs simple JDBC batch | actual PG COPY/receipt/version tests |
| COPY | high-volume client stream | no per-row domain callbacks, conversion/error and CSV policy; normal JDBC for small writes | PG round-trip and failure |
| Oracle FORALL | DB-local array DML | set-based SQL simpler if possible; PGA/error handling | Oracle manual SAVE EXCEPTIONS |
| Independent chunk commits | bounded recovery and transaction cost | whole-file all-or-nothing requirement; transaction or staged publish | one atomic chunk replay/rollback test, multi-chunk design only |

Run: mvn -pl database/sql-labs -Ppostgres-integration verify (Docker). [Exercises](../EXERCISES-BULK-IMPORT.md) · [NotebookLM](../NOTEBOOKLM-BULK-IMPORT.md). Oracle examples manual-only, HQL and Oracle loader configuration conceptual, no new dependencies or performance claims.

## Sources and version boundaries

Vlad original public sources (selected sections reviewed 2026-11-30): [UPSERT/MERGE, 2017-11-06](https://vladmihalcea.com/how-do-upsert-and-merge-work-in-oracle-sql-server-postgresql-and-mysql/), [MySQL batch rewrite, 2022-08-09](https://vladmihalcea.com/mysql-rewritebatchedstatements/), [SQL Server bulk copy batch, 2023-08-07](https://vladmihalcea.com/sql-server-usebulkcopyforbatchinsert/), [CSV import, 2014-05-08](https://vladmihalcea.com/how-to-import-csv-data-into-postgresql/), [COPY result export, 2024-05-22](https://vladmihalcea.com/postgresql-copy-result-set-file/). Historical driver benchmarks and server-file/shell examples not copied; our tests use isolated client streams and typed staging. Official [PG17 INSERT](https://www.postgresql.org/docs/17/sql-insert.html), [MERGE](https://www.postgresql.org/docs/17/sql-merge.html), [COPY](https://www.postgresql.org/docs/17/sql-copy.html), [pgJDBC Copy API](https://jdbc.postgresql.org/documentation/publicapi/org/postgresql/copy/CopyManager.html), [Oracle19c MERGE](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/MERGE.html), [JDBC batching](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/performance-extensions.html), [PL/SQL bulk SQL](https://docs.oracle.com/en/database/oracle/oracle-database/19/lnpls/bulk-sql-and-bulk-binding.html), [SQL*Loader conventional/direct](https://docs.oracle.com/en/database/oracle/oracle-database/19/sutil/oracle-sql-loader-conventional-and-direct-loads.html), [Hibernate 7.4 HQL](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/).

## AI1c — ORM upsert: explicit identity, conflict target and rollback

[StatelessSession upsert (2023)](https://vladmihalcea.com/hibernate-statelesssession-upsert/) and [HQL ON CONFLICT (2024)](https://vladmihalcea.com/hibernate-on-conflict-do-clause/) describe provider extensions. Do not equate these with JPA EntityManager.merge, which copies entity state into a managed instance and is not an atomic native upsert.

| API | Version / contract | Boundary |
| --- | --- | --- |
| StatelessSession.upsert | Hibernate 6.3+; assigned non-null ID, no ID generation | Explicit complete entity state, no persistence context, no cascades or automatic dirty checking |
| StatelessSession.upsertMultiple | Hibernate 7.0+ | Explicit multiple operations; not tested here |
| HQL insert ... on conflict | Hibernate 6.5+ | Entity attributes, conflict target, DO UPDATE or DO NOTHING; dialect translation |
| Native PG INSERT ON CONFLICT | PostgreSQL 9.5+ | Database-specific conflict arbiter and concurrency guarantee for supported DO UPDATE |
| Oracle19c MERGE | SQL DML with matched/not matched source/target clauses | Source uniqueness and absent-key concurrency must be handled explicitly |

The two new PG17-only tests use existing unversioned Hit with assigned primary key. Stateless upsert inserts and updates the same ID, commits, then rolls back a replacement and a second inserted ID; fresh reads verify the committed value and missing rolled-back insert. No claims about versioned upsert, batch count, L2, generated ID, associations or concurrent conflicts. Hibernate 7.0 changed stateless L2 and batching behavior; do not infer old 6.x cache semantics from absence of a persistence context.

```hql
insert into QueryAuditHit (id, slug) values (:id, :slug)
on conflict (id) do update set slug = excluded.slug
```

The other test verifies insert count 1, update count 1 and DO NOTHING count 0 with unchanged committed value. The simple single-table fixture makes counts interpretable; general polymorphic bulk counts can differ from physical rows. The dialect may render native ON CONFLICT or MERGE; do not claim identical generated SQL/concurrency across engines. A stateless upsert is not a partial-patch API; decide which attributes and version/revision policy are owned by the import, validate uniqueness and scope, and do not infer exactly-once side effects. Existing native PG race, source dedup and receipt contracts earlier in this chapter remain the evidence for restartability/concurrent semantics.

Oracle19c has MERGE but not PostgreSQL ON CONFLICT. Oracle MERGE cannot update a column referenced in the ON condition; source duplicates and concurrent missing-key races have separate failure contracts. Run equivalent assigned-ID insert/update/skip and rollback in an authorized disposable owner, observe JDBC count and actual SQL on that dialect. Do not claim that HQL conflict syntax or count in PG proves Oracle behavior. [Oracle19c MERGE](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/MERGE.html) · [PG17 INSERT](https://www.postgresql.org/docs/17/sql-insert.html) · [PG17 MERGE](https://www.postgresql.org/docs/17/sql-merge.html) · [StatelessSession 7.4](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/StatelessSession.html) · [HQL 7.4](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/) · [PG ORM tests](../../../persistence/hibernate-performance/src/test/java/bg/hristomanov/education/hperf/PostgresAdvancedQueryIT.java). New ORM tests await CI; Oracle manual-only.
