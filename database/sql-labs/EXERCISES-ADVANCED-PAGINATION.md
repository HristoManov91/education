# VM-03/04/13/17 — Advanced pagination exercises

Read [chapter](docs/VM-13-ADVANCED-PAGINATION.md) and [PG tests](src/test/java/bg/hristomanov/education/sql/PostgresPaginationIT.java). Oracle 19c manual-only: run [SQL setup and assertions](sql/oracle/vm116-advanced-pagination.sql) once in a fresh disposable schema. SQL*Plus/SQLcl autocommit OFF. Two physical sessions A and B in same schema, no open transaction at start. The results below are expected, not observed Oracle evidence.

## 1. Stable sort and Top-N

Explain why WITH TIES returns 3 for scores [90,80,80,60] with limit 2, but ordering by unique ID too removes ties. Compare ordered inline ROWNUM and FETCH FIRST; demonstrate ROWNUM>1 negative control. Explain why WITH TIES cannot enforce a strict maximum. For nulls and mixed direction, calculate the next cursor after (80,2), then after (60,4) and (NULL,5). Reverse order and null placement for previous-page queries.

## 2. Compare deep OFFSET vs seek

Run PG integration suite: mvn -pl database/sql-labs -Ppostgres-integration verify (Docker). Observe actual JSON plans and immediate rows supplied to Limit (9010 vs 10); inspect lower operators and buffers separately. Oracle: run optional diagnostic SQL with proper privileges and row-source statistics; if needed use exact SQL_ID/child. Compare actual plans, do not claim identical operators, physical reads or performance. Estimate index maintenance and why seek does not support a cheap arbitrary page jump.

## 3. Two-session drift

For each scenario below, A initially runs:
~~~sql
SELECT id,score FROM vm116_page_live WHERE scenario='insert'
ORDER BY score DESC,id ASC FETCH FIRST 2 ROWS ONLY;
~~~
Expected [1,2], cursor (40,2). B inserts (scenario='insert',id=6,score=60) and COMMITs. A queries OFFSET 2 ROWS FETCH NEXT 2 ROWS ONLY with same order: [2,3]. A instead uses AND (score<40 OR (score=40 AND id>2)) FETCH FIRST 2 ROWS ONLY: [3,4]. ROLLBACK A.

Repeat using scenario='delete', B deletes id=1, commits. Offset [4,5], seek [3,4].
Repeat using scenario='move', B updates id=1 score=25 and id=3 score=45, commits. Seek after (40,2), size 10: [1,4,5]. Explain missing row 3 and repeated row 1. These are separate pre-seeded cases; do not reuse modified rows without reset.

## 4. Count contract and snapshot

JOIN count 4 vs distinct parent count 2; qualifying group count 1. Extend with a LEFT JOIN predicate in ON vs WHERE. Explain why COUNT(*) OVER() returns no count when the page itself is empty.

Scenario='rc': A (default READ COMMITTED) reads ordered first 10 rows (5 results). B inserts id=6 score=60 into same scenario and commits. A now counts six. ROLLBACK A. Scenario='rr': A starts with SET TRANSACTION READ ONLY as first statement; reads five; B inserts sixth and commits; A counts five, ROLLBACK; new transaction sees six. PG equivalent RR test uses actual JDBC. Do not keep such snapshot open across HTTP requests; evaluate undo/vacuum and export strategy.

## 5. Application integration

Use [QueryDSL seek example](../../persistence/specification-querydsl/VM-17-PAGE-SLICE-COUNT.md): page size 2, tied timestamps, filter retained, last **returned** key not lookahead, no COUNT. Run mvn -pl persistence/specification-querydsl test. Compare existing WindowIterator non-null sort requirement. Design versioned external cursor carrying filter/order identity and validation without treating token as authority. Evidence must record engine/version, result rows, actual plans where measured, and manual-only status for Oracle. No benchmark or personal learning claim.
