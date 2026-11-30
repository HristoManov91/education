# VM-14/23/24/25 — UPSERT, MERGE & bulk import exercises

Read [chapter](docs/VM-24-ADVANCED-UPSERT-BULK-IMPORT.md) and [PG tests](src/test/java/bg/hristomanov/education/sql/PostgresBulkImportIT.java). Oracle19c manual-only: run [SQL setup/assertions](sql/oracle/vm116-upsert-bulk-import.sql) once in fresh disposable schema. SQL*Plus/SQLcl autocommit OFF. These are expected Oracle outcomes, not observed runtime results.

| Exercise | Exit criterion |
| --- | --- |
| Get/create vs latest state | Explain empty RETURNING, follow-up read/fingerprint and why dummy UPDATE may emit CDC. |
| Duplicate sources | Predict 21000 for repeated target updates in PG; reject different amount at same revision before MERGE on either engine. |
| Complete snapshot | PG17 MERGE RETURNING reports insert/update/delete; verify tenant scope. Explain Oracle 19c matched DELETE WHERE vs separate scoped anti-join delete. |
| CSV | Round-trip comma/quote/newline/Unicode/NULL/empty; distinguish client streams vs server files and Oracle empty string semantics. |
| COPY error policy | Compare conversion failure ignored with CHECK failure that aborts explicit transaction; account for all rows, never interpret ignored rows as successful. |
| Restart | Simulate failure after target DML but before commit; explain receipt/fingerprint and replay, owner lock and same revision conflict. |
| PL/SQL batch | FORALL SAVE EXCEPTIONS: error index 2/code 1, two pending inserts; rollback all. Explain what intentional partial commit would require. |

## Oracle concurrent MERGE exercise

Use two separate authorized physical sessions A/B, same disposable schema, no open transaction. A executes INSERT INTO vm116_bulk_race VALUES(1,10) without commit. B runs:
~~~sql
MERGE INTO vm116_bulk_race t
USING (SELECT 1 id,20 value FROM dual) s ON (t.id=s.id)
WHEN MATCHED THEN UPDATE SET t.value=s.value
WHEN NOT MATCHED THEN INSERT(id,value) VALUES(s.id,s.value);
~~~
B can wait on A's uncommitted unique key. Confirm the lock dependency via approved diagnostics before A commits; bound test waits and use a separate administrative observer only if authorized. Then A COMMITs. Expected concurrent absent-key MERGE may return ORA-00001; record actual version/RU, outcome and final row, rollback B. Compare the PG17 test where MERGE returns 23505 and ON CONFLICT DO UPDATE succeeds. Do not assume every Oracle plan/schedule must reproduce the exact error; test actual driver/DB. For get-or-create, re-read/verify identity in fresh transaction after classifying the conflict. Do not catch a generic error and commit earlier work.

## Run evidence

PG: mvn -pl database/sql-labs -Ppostgres-integration verify (Docker). No Oracle runtime here; record actual Oracle version, privileges, outcomes and errors separately. Use approved sample files and bounded import; no direct path, NOLOGGING, arbitrary filesystem grants or production settings. Plan a real large import experiment separately if performance is the question.
