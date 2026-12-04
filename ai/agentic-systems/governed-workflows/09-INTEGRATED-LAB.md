# AGW-09 · Enterprise integrated lab

P1 · [Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), 24:00–40:24. Учебната цел е да свържем context graph, deterministic control flow, provenance, Java compiler, current grants и actual DecisionModel API.

## Сценарий

1. Load trusted graph v1: contracts, invoices, incidents, services; explicit dependencies. Source team skills са pin-нати.
2. Read graph от локалния Neo4j, сравни с independently pinned release manifest и golden Java.
3. Compile via JavaCompiler; preflight + per-step grants; read four typed facts. Only after complete evidence call scripted Spring AI DecisionModel once.
4. Insert graph v2 with security dimension. Old artifact/release rejects drift. Fresh compiled revision still denied without security:read.
5. Supply explicitly approved synthetic v2 release and current grant; five sources are read.
6. Revoke a grant before a source, before model disclosure or before returning report. Failure is explicit; no fabricated result.
7. Record sample agent trajectories as nodes/ordered calls/evaluations; read labels including UNKNOWN; derive candidate and validate on disjoint cases.

[Compiler/runtime tests](lab/src/test/java/bg/hristomanov/education/governed/GovernedRuntimeTest.java) · [Real Neo4j tests](lab/src/test/java/bg/hristomanov/education/governed/Neo4jGovernedWorkflowIT.java) · [Trajectory tests](lab/src/test/java/bg/hristomanov/education/governed/TrajectoryKnowledgeTest.java).

## Run

```bash
mvn -B --no-transfer-progress -f ai/agentic-systems/governed-workflows/lab/pom.xml clean test
mvn -B --no-transfer-progress -f ai/agentic-systems/governed-workflows/lab/pom.xml -Pneo4j-integration clean verify
```

JDK 25; Spring Boot dependency baseline 4.2.0; Spring AI 2.1.0; Neo4j 5.26.34 community Docker image, driver 5.28.15. Docker only for integration profile. Dedicated [CI workflow](../../../.github/workflows/governed-workflows.yml), [unit inventory](lab/inventory-unit.json), [Neo4j inventory](lab/inventory-neo4j.json). No root Maven module change, no provider starter, secrets, paid model calls, Aura or external MCP. Data for CRM, ERP, incidents, service catalog and security is synthetic graph evidence, not actual enterprise systems. Testcontainers requires network to pull image/dependencies. Fixed image tag is not signed digest pinning.

No real distributed consistent snapshot, workflow mutation, production approval UI, MCP calls, Oracle runtime, statistical productivity benchmark or autonomous process-mining engine. We use actual graph storage/query/transactions, actual Java compilation and real DecisionModel API with scripted results. Evidence from CI distinguishes authored tests from executed proof.
