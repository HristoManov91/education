# VM-01/03 — Exercises: report grain and correlated queries

[Chapter](docs/VM-01-03-RELATIONAL-CARDINALITY.md) · [PG17 tests](src/test/java/bg/hristomanov/education/sql/PostgresRelationalCardinalityIT.java) · [Oracle19c manual SQL](sql/oracle/vm116-relational-cardinality.sql).

| Task | Exit criterion |
| --- | --- |
| Report grid | 3 parents x 2 days = 6 groups; explain zero counts and complete tenant key. |
| Join identity | Compare ON, USING and NATURAL with same-named status; explain Oracle USING qualifier rule. |
| Reconciliation | Classify keys 1..5 using presence marker and null-safe values, no magic sentinel. |
| Independent collections | Predict six child combinations, incorrect SUM=60 and SUM DISTINCT=10, correct total=20. |
| Correlated blocks | Show scalar zero/one/many rows and aggregate without GROUP BY vs grouped empty result. Compare chained LATERAL and APPLY. |
| Alias scope | Reproduce inner unqualified id resolving outer p.id; qualify columns; explain NOT IN NULL and NOT EXISTS. |
| Derived rate | Explain first sample, duplicate time, reset and valid rate; filter after window; integer division. |
| Sampling | Compare exact top-N and probabilistic sample, seed/physical layout, filtering and fairness. |

Run from repo root: mvn -pl database/sql-labs -Ppostgres-integration verify (Docker). Oracle19c: run once in fresh disposable schema with approved permissions, SQL*Plus/SQLcl autocommit OFF. Expected assertions not yet observed on Oracle; record actual version, results, errors. For plan exercise compare separate aggregate and correlated queries with representative data, use EXPLAIN ANALYZE / DBMS_XPLAN (approved diagnostics); don't infer IO/time from result count. No HQL or jOOQ runtime added here.
