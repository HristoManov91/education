# AGW-01–10 · Governed workflows: от agent exploration към проверен Java код

P1 · Java backend / platform engineering. [Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), предоставен English auto-generated SRT, 00:00:03–40:24; прегледан 2026-12-04. Продължение на [AA-01–11](../README.md) и [Spring AI Harness](../spring-harness/README.md). Не отричаме dynamic planning; когато path е познат, доказан и governance е ясен, преминаваме към deterministic execution.

## Учебен ред

| ID | Глава | Доказателство |
| --- | --- | --- |
| [AGW-01](01-CONTEXT-GRAPHS.md) | Context graphs / enterprise knowledge | Real Neo4j typed nodes/edges and provenance |
| [AGW-02](02-NEGATIVE-TRANSFER.md) | Negative transfer | Version/scope/freshness before similarity |
| [AGW-03](03-TRAJECTORY-MINING.md) | Trace mining / promotion | Discovery and disjoint validation, real graph reads |
| [AGW-04](04-DETERMINISTIC-RETRIEVAL.md) | Fixed retrieval / decision models | Actual Spring AI DecisionModel |
| [AGW-05](05-NEO4J-CYPHER.md) | Graph DB, Cypher, Java Driver | Real Bolt/constraints/transactions, PG/Oracle comparison |
| [AGW-06](06-WORKFLOW-COMPILER.md) | Graph-to-Java compiler | Actual JDK compilation, golden source |
| [AGW-07](07-DRIFT-GOVERNANCE.md) | Drift and capability governance | Denial before reads and runtime revoke |
| [AGW-08](08-VERSIONED-SKILLS.md) | Versioned skills and release | Trusted fixture manifest, exact hashes |
| [AGW-09](09-INTEGRATED-LAB.md) | Integrated exercise | Four→five-source scenario, named CI |
| [AGW-10](10-SOFTWARE-FACTORY.md) | Governed software factory | Actual OPA/Rego and PostgreSQL queue, independent readiness and integration eligibility |

[Canonical contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md).

## Executable evidence

| Suite | Count | Evidence |
| --- | ---: | --- |
| [WorkflowCompilerTest](lab/src/test/java/bg/hristomanov/education/governed/WorkflowCompilerTest.java) | 6 | canonical graph/code, actual javac, drift, invalid metadata |
| [GovernedRuntimeTest](lab/src/test/java/bg/hristomanov/education/governed/GovernedRuntimeTest.java) | 10 | source/model boundaries, permissions, typed outcomes |
| [TrajectoryKnowledgeTest](lab/src/test/java/bg/hristomanov/education/governed/TrajectoryKnowledgeTest.java) | 5 | scoped recall, labeled sequences, independent validation |
| [Neo4jGovernedWorkflowIT](lab/src/test/java/bg/hristomanov/education/governed/Neo4jGovernedWorkflowIT.java) | 8 | actual Neo4j graph, Cypher/Bolt, compiler, constraints, rollback, trace provenance |
| **Total** | **29** | named inventories; execution status only from CI |

Core files: [WorkflowSpec](lab/src/main/java/bg/hristomanov/education/governed/WorkflowSpec.java), [WorkflowCompiler](lab/src/main/java/bg/hristomanov/education/governed/WorkflowCompiler.java), [GovernedRuntime](lab/src/main/java/bg/hristomanov/education/governed/GovernedRuntime.java), [TrajectoryKnowledge](lab/src/main/java/bg/hristomanov/education/governed/TrajectoryKnowledge.java), [Neo4jExposureStore](lab/src/main/java/bg/hristomanov/education/governed/Neo4jExposureStore.java), [DecisionAssessment](lab/src/main/java/bg/hristomanov/education/governed/DecisionAssessment.java). [Review fixture manifest](lab/src/test/resources/reviewed-release-v1.properties) · [Golden source](lab/src/test/resources/reviewed-exposure-v1.java.txt).

```bash
mvn -B --no-transfer-progress -f ai/agentic-systems/governed-workflows/lab/pom.xml clean test
mvn -B --no-transfer-progress -f ai/agentic-systems/governed-workflows/lab/pom.xml -Pneo4j-integration clean verify
```

Java 25, isolated Boot 4.2.0 dependency management, Spring AI 2.1.0, Neo4j Community 5.26.34 LTS, Java Driver 5.28.15. Docker for the integration profile. [Dedicated CI](../../../.github/workflows/governed-workflows.yml). No Codex, paid calls, credentials, actual CRM/ERP/MCP, or Aura. Original demo repo unconfirmed; synthetic graph and independently authored tests, not a reconstruction of actual customer data. No production speedup or financial decision claim. PostgreSQL/Oracle comparison is conceptual. See [scope](09-INTEGRATED-LAB.md).

## AI-S48 — governed software factory

[AGW-10](10-SOFTWARE-FACTORY.md) connects existing SDD, fleet, policy and durable workflow contracts in the [standalone factory lab](factory-lab/README.md). Actual OPA 1.22.4/Rego, Java HTTP client and PostgreSQL17 transaction/locking/journal tests; 30 Java + 9 Rego named cases (CI authoritative). Oracle19c manual SQL and lock verification only. No live agent, remote runtime sender, real Git merge or OpenJCockpit deployment. Existing Neo4j/compiler lab remains canonical for AGW-01–09.
