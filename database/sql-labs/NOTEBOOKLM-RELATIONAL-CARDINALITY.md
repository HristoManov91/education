# NotebookLM — relational cardinality

Use [chapter](docs/VM-01-03-RELATIONAL-CARDINALITY.md), [exercises](EXERCISES-RELATIONAL-CARDINALITY.md), [SQL semantics](docs/VM-01-SQL-SEMANTICS.md), [LATERAL and division](docs/VM-03-ADVANCED-RELATIONAL-QUERIES.md), [pagination](docs/VM-13-ADVANCED-PAGINATION.md) and linked sources.

Prompt (Bulgarian audio lesson): Start with an inspection report with incomplete tenant JOIN, missing days and inflated sum. Explain grain, CROSS/INNER/USING/NATURAL/FULL joins and presence markers, preaggregation, correlated scalar zero/one/many, chained LATERAL/APPLY, unqualified outer-reference bug, NOT IN/EXISTS/ANY/ALL and derived window rate, random Top-N vs sampling. Compare PG17/Oracle19c syntax, types/null semantics, errors and plan diagnostics. For each concept include problem, when/not, trade-offs, alternatives and quiz using exact fixture outputs. Distinguish eight real PG contracts from manual-only Oracle; no performance claim.
