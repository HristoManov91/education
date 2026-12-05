# ACA-01–08 · Clean Architecture in the AI Era

P1 · Java backend / architecture. По [Maarten Vandeperre & Lutske van der Meer — AI without spaghetti: Clean architecture in the age of AI](https://www.youtube.com/watch?v=E--oDq3X74E), предоставен English auto-generated SRT, 00:00:04–45:54, 1079 segments, reviewed 2026-12-04. Original demo branches inspected separately. This is an extension of [canonical Hexagonal Architecture](../../../spring/architecture/hexagonal-architecture/README.md), not a duplicate general architecture course.

## Учебен ред

| ID | Глава | Доказателство |
| --- | --- | --- |
| [ACA-01](01-ARCHITECTURE-EROSION.md) | AI spaghetti / architecture erosion | Original before/after source and module review |
| [ACA-02](02-USE-CASES.md) | Use cases / accidental duplication | Independent preview and publication, framework-free core |
| [ACA-03](03-MODULE-BOUNDARIES.md) | Real module boundaries | Maven reactor, actual ArchUnit, compiler and negative controls |
| [ACA-04](04-AI-PORTS-ADAPTERS.md) | AI ports / provider independence | Actual Spring AI and LangChain4j multimodal APIs |
| [ACA-05](05-BEHAVIORAL-COMPATIBILITY.md) | Behavior / model migration | Independent golden domain results and semantic drift negative |
| [ACA-06](06-GUARDRAILS-TRANSACTIONS.md) | Layered guardrails / transactions | Bounded PNG/JSON, domain rules, actual PostgreSQL rollback |
| [ACA-07](07-PROTECTED-TESTS-MIGRATIONS.md) | Protect checks and migrations | Real Git base object comparisons and named evidence |
| [ACA-08](08-ARCHITECTURE-AWARE-AGENTS.md) | Scoped agents / digital sovereignty | Task-package and rollout worksheet; existing governance labs |

[Canonical contracts](SPECIFICATION.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [NotebookLM study guide](NOTEBOOKLM.md).

## Lab

Four distinct Maven artifacts, with dependencies inward. The verification module includes a thin composition root and independent tests.

| Suite | Count | Evidence |
| --- | ---: | --- |
| [RecipeCoreTest](lab/core/src/test/java/bg/hristomanov/education/cleanai/coretest/RecipeCoreTest.java) | 6 | Pure Java ports, separate commands, domain rules |
| [AdapterBehaviorTest](lab/verification/src/test/java/bg/hristomanov/education/cleanai/verification/AdapterBehaviorTest.java) | 7 | Actual APIs, media bytes, independent golden fixtures, invalid output/refusal |
| [ArchitectureBoundaryTest](lab/verification/src/test/java/bg/hristomanov/education/cleanai/verification/ArchitectureBoundaryTest.java) | 5 | Bytecode rules on production, three negative fixtures and real JDK compiler |
| [PostgresRecipePublicationIT](lab/verification/src/test/java/bg/hristomanov/education/cleanai/verification/PostgresRecipePublicationIT.java) | 5 | Actual PostgreSQL 17, Flyway, Spring transaction manager, commit/rollback |
| [ProtectedGitObjectsTest](gates/test_verify_protected.py) | 7 | Disposable real Git repositories, protected changes rejected |
| **Total** | **30** | **23 Java + 7 Python/Git**; successful execution only from CI |

Java 25, isolated Spring Boot 4.2.0 dependency management, Spring AI 2.1.0, LangChain4j core 1.22.0, ArchUnit 1.5.1. No provider starter, secrets, Codex or inference network calls. Actual PostgreSQL 17 via Testcontainers when profile enabled. The core has no production Maven dependencies. [CI](../../../.github/workflows/clean-ai-architecture.yml), [unit inventory](lab/inventory-unit.json), [PG inventory](lab/inventory-postgres.json).

```bash
mvn -B --no-transfer-progress -f ai/agentic-systems/clean-architecture/lab/pom.xml clean test
mvn -B --no-transfer-progress -f ai/agentic-systems/clean-architecture/lab/pom.xml -Ppostgres-integration clean verify
python3 -m unittest discover -s ai/agentic-systems/clean-architecture/gates -p 'test_*.py'
```

Actual image API and JSON parsing with scripted models; no OCR accuracy, provider comparison, real approval UI, production API, actual model latency/cost, or Oracle runtime proof. Existing [VM-25 checksum negative controls](../../../database/sql-labs/docs/VM-25-FLYWAY-MIGRATIONS.md) stay canonical. The new Git policy is scoped and bootstrapped; external protected required checks/owner governance are separate configuration, not claimed enforced by a PR-controlled workflow. No external submodule created.
