# AI-S15 · Sources and evidence

[Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), [Devoxx session](https://m.devoxx.com/events/dvbe26/talks/44601/agents-shouldnt-control-control-flow). Provided auto-generated English SRT 982 segments, 00:00:03–40:24, read 2026-12-04. The author's ad hoc demo/compiler repository was not confirmed. Distinguish lecture observations from our adaptation.

| Approx. time | Material |
| --- | --- |
| 02–08:50 | Agents learn only if observations are captured; negative transfer API v1/v2; storage alternatives |
| 09:20–14:35 | Context graph, tool trajectories, learn successful paths and distill skills |
| 14:32–23:50 | Credit-increase demo; ten predetermined Cypher lookups, arithmetic, typed Jev choice, code as reusable artifact |
| 24–30:10 | Customer exposure: four dimensions, source of record, owner team, generated Java and final summary |
| 30:10–36:10 | Fifth security dimension, graph/workflow drift, missing security:read, review/grant |
| 36–40:24 | Owning-team versioned skills, knowledge layer and repeatable artifacts |

Official references checked:
- [Neo4j release notes](https://neo4j.com/release-notes/) — 5.26.34 published 24.11.2026; [versioning and LTS](https://neo4j.com/docs/upgrade-migration-guide/current/).
- [Neo4j Java Driver releases](https://github.com/neo4j/neo4j-java-driver/releases) — 5.28.15 LTS; [transaction manual](https://neo4j.com/docs/java-manual/current/transactions/), [Cypher 5](https://neo4j.com/docs/cypher-manual/5/), [variable-length paths](https://neo4j.com/docs/cypher-manual/current/patterns/variable-length-paths/).
- [Spring AI v2.1.0 DecisionModel API](https://github.com/spring-projects/spring-ai/tree/v2.1.0/spring-ai-model/src/main/java/org/springframework/ai/decision), specifically ChoiceQuestion, ChoiceAnswer, RefusalAnswer. Reuse 2.1.0 baseline from [SA-HARNESS](../spring-harness/README.md).
- [PostgreSQL recursive queries](https://www.postgresql.org/docs/current/queries-with.html), [Oracle 19c hierarchical queries](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Hierarchical-Queries.html).

Our exact sequence mining objective, minimum two discovery/validation cases, synthetic values, immutable fixture manifest, compiler validation, preflight plus revocation checks, and read-only review recommendation are adaptations/extensions. No replicated original timing/token/accuracy results, Graph Data Science algorithms, true MCP endpoints, external model training or real customer decisions. [Evidence index](README.md).
