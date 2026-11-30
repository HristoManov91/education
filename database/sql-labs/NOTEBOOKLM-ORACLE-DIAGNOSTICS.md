# NotebookLM — Oracle execution diagnostics

Use [runbook](docs/VM-21-ORACLE-EXECUTION-DIAGNOSTICS.md), [VM-04](docs/VM-04-INDEXES-AND-PLANS.md), [VM-18](docs/VM-18-POSTGRESQL-PLAN-CACHE.md), [exercises](EXERCISES-ORACLE-DIAGNOSTICS.md) and their linked primary documentation.

Prompt (Bulgarian audio lesson): Explain slow Spring Boot reporting query from actual Oracle cursor, not estimated plan. Walk through SQL_ID and child, E-Rows/A-Rows/Starts, predicate access/filter, buffers, waits, bind peeking/ACS, histogram and half-open date range. Contrast PG Actual Rows/Loops, generic/custom, ANALYZE and EXPLAIN ANALYZE. For each mechanism give problem, when/when not, benefit, cost, simpler alternative. Discuss privileges, packs, pool reset and privacy. Quiz with invented cardinality arithmetic, no fake runtime benchmark. Clearly label Oracle scripts manual-only and PG tests separate.
