# NotebookLM — VM-23 stored routines

Use [chapter](docs/VM-23-STORED-ROUTINES-JDBC.md), [native SQL](docs/VM-23-NATIVE-SQL-PROCEDURES.md), [exercises](EXERCISES-STORED-ROUTINES.md), [transaction comparison](../transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md) and linked primary docs.

Prompt (Bulgarian audio lesson): Start with Spring calling legacy Oracle report package and mutating invoice. Explain SQL function vs CALL, IN/OUT/INOUT, PG escapeSyntaxCallMode, table return vs refcursor, Oracle SYS_REFCURSOR and package state, resource ownership and ORA-01000. Compare procedure COMMIT semantics PG17 vs Oracle19c; show flush/refresh and caller rollback. Explain timestamp checkpoint late commit and cache failure; distinguish outbox/CDC. For each mechanism give problem, when/when not, benefit, cost, alternative, real PG test and Oracle manual boundary. Quiz on exact outputs and rollback; don't claim Oracle runtime or benchmark.
