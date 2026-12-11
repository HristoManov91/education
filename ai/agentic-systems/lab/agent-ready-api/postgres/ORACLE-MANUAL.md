# Oracle 19c manual port and verification — NOT executed

Do not run against production. Disposable Oracle 19c schema and two independent authorized JDBC/SQL sessions only. [AA-21](../../../21-AGENT-READY-API.md) owns the protocol; [PostgreSQL source](ImpactStore.java) is not portable SQL.

## Schema mapping and lock protocol

Map UUID consistently (RAW(16) or CHAR(36), including JDBC binding), PostgreSQL BOOLEAN to NUMBER(1) CHECK in 19c, bigint to NUMBER(19,0) with Java-long range, bounded text to VARCHAR2 with explicit CHAR/BYTE contract. Preserve tenant composite PK/FK, plan identity, exact roster/backup/version/expiry/digest, one receipt per plan/resource. Oracle empty string is NULL; use explicit nonempty marker for empty roster. Store approved immutable plan with distinct reviewer; protected table privileges. Do setup DDL separately because it implicitly commits. Never hold transaction during human wait or remote API call.

Every parent/dependency writer first locks the SAME parent row, e.g. `SELECT version, destroyed FROM resources WHERE tenant = :tenant AND id = :id FOR UPDATE WAIT 8` (adapt boolean mapping). Check live flag; read exact roster in a separate statement after lock; mutate dependency and parent version in one transaction. Prepare, approve and execute use consistent parent-then-plan lock order. Revalidate exact digest, expiry, version, dependencies, backup and approval on execute; write synthetic data change, receipt and final plan state atomically. Use unique constraints and guarded updates; do not treat Oracle MERGE as a universal concurrent upsert or SKIP LOCKED as safe for missing impact rows.

## Two-session acceptance steps

1. Create synthetic resource with dependencies 101/102. Prepare/approve exact version in committed transactions; no open human wait.
2. Session A locks parent, inserts 103 and increments version; do not commit yet. Session B tries execute and should block (or timeout under configured WAIT). Observe actual blocking via authorized lock/session views. Commit A; B must re-read current revision/roster and deny stale before any local effect. If B timed out, retry only the same exact approved plan with revalidation, never skip lock.
3. Reset synthetic fixture. Session A executes approved plan but leaves local transaction open. Session B tries attach; after A commits, B observes destroyed and refuses. Verify one receipt, no dependencies, tombstone/payload absent.
4. Reset. Two sessions execute exact same approved plan. Second waits, then returns same recorded receipt without duplicate effect. Compare receipt/state directly.
5. Inject a receipt constraint failure in setup (before business tx). Attempt execute; rollback, verify resource and all dependency data remain and plan APPROVED; no receipt. Observe actual Oracle error/transaction behavior (e.g. ORA-02290), not PostgreSQL SQLSTATE. Remove constraint outside business transaction; execute again with valid current plan.
6. Re-test tenant/owner/reviewer separation, wrong digest, version drift (detach and reattach), expiry, backup evidence change. A trusted synthetic backup marker does not establish restore success.

Record Oracle patch, driver, SQL, isolation, session IDs, actual waits and outcomes. Compare to [PostgreSQL 17 tests](PostgresContracts.java). The Oracle checklist has not been executed; no production safety, performance or external deletion claim.
