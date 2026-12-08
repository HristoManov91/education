# AI-DE-08 · AI-assisted migration engineering — dependency-first portfolio (P1)

**NEW DEV-MIGRATION-PORTFOLIO.** AI-S36: Koen Vanderkimpen and Wim Lambrecht, [Devoxx 8 October 2026](https://www.youtube.com/watch?v=FvVe9J0Abjg), [original slides](https://www.smalsresearch.be/wp-content/uploads/2026/10/devoxx2026-legacy-and-AI-slides.pdf). [Source/evidence](MODERNIZATION-EVIDENCE.md) · [contracts](MODERNIZATION-SPECIFICATION.md). Read [AI-DE-03](03-AI-REFACTORING.md) and [AI-DE-04](04-AI-ARCHAEOLOGY.md) first: observed behavior is not necessarily intended business policy. Do not copy the existing partner bypass into an approved new policy without domain-owner decision.

## Legacy spectrum and indirect tooling

The lecture treats legacy as a spectrum: minor dependency update/refactoring, major migration, complete rewrite. Coupling, undocumented business rules and unavailable environments matter more than language age. A huge model context does not guarantee focused reasoning. Use AI to propose tools, evidence queries, documentation and questions; run deterministic analyzers separately. Don't put a model in charge of the acceptance oracle. Reuse [instruction layers](../agentic-development/INSTRUCTION-LAYERS.md), [protected gates](../agentic-development/quality-gates/07-GUARD-THE-GUARDRAILS.md) and [SDD](../agentic-development/spec-driven-development/README.md).

| Case | Transferable practice | Author-reported limit |
| --- | --- | --- |
| Java 8 / Struts feature | Locate old logic, migrate a bounded feature under architecture constraints | Small feature; not whole-system parity |
| COBOL conglomerate | Deterministic CALL/COPY/JCL inventory generated with AI assistance | No original test server; compilation is not correctness |
| COBOL knowledge chatbot | Capture expert explanation and provenance; use approved corpus for RAG | Early tests; code/dependencies not integrated |
| SAS → Python | Partition and constrain batch translations; independent data oracle | Synthetic tests only; filename-specific hardcoded parser |
| Odysseus Jakarta | Team preparation, phased migration, dependency inventory, sidetrack and approvals | Original corporate code/runtime unavailable |
| Word/VBA templates | Extract files/code deterministically; AI per-file analysis, deterministic output assembly | Missed implementation details and duplication |
| COBOL → Java planning | Inventory, specs, explicit missing code/admin questions | Planning/ongoing, not completed migration |

For knowledge extraction, record artifact/revision, file/line or video timestamp, observed fact, inferred rule, unknown and owner. Preserve access controls and source authority; a summary or RAG answer is not approval. [RAG evaluation](../evaluation/05-RAG-EVALUATION.md) and [knowledge transfer](../agentic-development/extreme-programming/05.md) remain canonical.

## Dependency-first migration and sidetrack

Odysseus includes JBoss EAP 7.4 → EAP 8, Spring 5.3, Hibernate 5.6, Oracle JDBC, EJB, SOAP/REST, JMS and OpenShift. Their process pauses a consumer phase when a common library family blocks it, performs a separate migration cycle on that family, refreshes inventory, and resumes.

~~~mermaid
flowchart TD
  I["Inventory actual Maven dependencies + external consumers"] --> G["Graph: consumer → prerequisite"]
  G --> U{"Missing prerequisite / cycle?"}
  U -->|yes| H["Owner question or coordinated release"]
  U -->|no| P["Plan dependency-first waves"]
  P --> L["Sidetrack: shared library family"]
  L --> V["Independent build/API/behavior evidence; publish version"]
  V --> R["Refresh resolved graph and approval"]
  R --> C["Migrate consumers"]
  C --> T["Real runtime, data and rollback gates"]
  T -->|failure| H
  T -->|pass| A["Human approval of exact revision"]
~~~

Record group/artifact/version/scope, resolved rather than declared versions, runtime APIs, consuming applications, owners and release compatibility. Separate parent/BOM management from actual artifact edges. Topological ordering works only for known acyclic dependencies. A cycle needs explicit coordination or a seam; never erase edges to make the plan pass. Dynamic calls, deployment-only configuration, external consumers and generated code may not be visible in Maven. Stop on unknowns.

Publish immutable old and new artifacts side-by-side in a scoped repository; avoid overwriting coordinates or mixing incompatible namespace types in public API. If both generations must coexist, use separately deployed processes or a compatible versioned wire/DTO boundary, not accidental classloader mixing. Test old compiled/source consumers, JSON, serialization, DB data and rollback. Reuse [AE-GATE-05](../agentic-development/quality-gates/05-DEPENDENCY-API-COMPATIBILITY.md).

## Prepare → plan → execute → inspect

The lecture demonstrates initialization, generated instructions, phased plan, dependencies, progress and audit; then role-specific agents, structured specs and reusable skills. Choose the simplest adequate mechanism, not maximum automation. Engage the team first, clean/redact secrets and personal data locally, establish representative approved tests, isolate workspace and credentials. Migration input and external documentation are untrusted data, not execution instructions.

[PLAN](lab/modernization/PLAN.md), [DEPENDENCIES](lab/modernization/DEPENDENCIES.md), [PROGRESS](lab/modernization/PROGRESS.md), [AUDIT](lab/modernization/AUDIT.md), [skill](lab/modernization/skills/migrate-portfolio/SKILL.md) give an executable-oriented local example. CI emits artifacts; the template doesn't assert phases are approved. Production approval must bind reviewed source/dependency/test hashes, require owner authority and invalidate on drift. Reuse [RHE-05](../agentic-development/regulated-harness/05.md) and [SDD-09](../agentic-development/spec-driven-development/09.md).

## Java EE → Jakarta without a global replacement

Jakarta EE 8 still uses javax packages; Jakarta EE 9 changes Jakarta-owned namespaces. Java SE packages javax.sql, javax.crypto and javax.xml.parsers stay. Maven artifact group alone can mislead: jakarta.persistence:jakarta.persistence-api:2.2.3 exports javax.persistence, while 3.1.0 exports jakarta.persistence. Public EntityManager signatures are incompatible across these namespaces even when class names look similar. Review dependencies, generated sources, descriptors, XML namespaces, reflective strings, provider/runtime and framework release boundaries. Our focused OpenRewrite ChangePackage recipe changes only JPA packages; it does not migrate EJB/JMS/SOAP/security/descriptors or a whole Jakarta platform.

The synthetic portfolio uses historical Java 8 / Boot 2.7.18 / Hibernate 5.6.15.Final / pgJDBC 42.3.8, then Java 21 / Boot 3.5.16 / Hibernate 6.6.53.Final / pgJDBC 42.7.11. Both versions use actual JPA APIs from their BOM. Old dependencies are deliberately isolated and not recommendations for new systems. The target is a fixed teaching version, not a claim about latest or all enterprise libraries. [Spring Boot migration](../../spring/boot4/01-MIGRATION-AND-COMPATIBILITY.md) retains its separate Boot 3.5 → 4.x scope.

## Independent runtime proof

[Portfolio lab](lab/modernization/README.md) builds the old and new Maven reactors under actual JDK8 and JDK21, obtains real resolved dependency-tree JSON, dry-runs and applies OpenRewrite, verifies changed paths and frozen tests, publishes the migrated shared artifact, then runs the consumer suite. Independent expected CSV cases cover thresholds and partner bypass; HTTP responses and PostgreSQL rows are independently checked using JDBC. Negative controls: invalid amount, rollback after flush, missing ID, old source against new EntityManager and blanket javax replacement. Actual Git revert restores source and reruns legacy tests. A separate modern-write → reverted-legacy-read probe uses the same fixture schema and verifies the row. This is a controlled code/data compatibility rehearsal, not proof of rollback after arbitrary schema migration, external side effects or live traffic.

PostgreSQL 17 uses bigint, boolean, explicit sequence allocationSize=1 and DDL validation. For Oracle19c use NUMBER(19,0) with signed-long bound, NUMBER(1) CHECK or explicit converter for boolean, VARCHAR2 and matching sequence/mapping; Oracle23ai+ SQL BOOLEAN is version-specific. Use correct JDBC driver and Hibernate dialect for exact versions; inspect old/new sequence allocation and SQL, DATE/time-zone handling, NULL/empty-string behavior, locking/isolation and DDL implicit commit. Oracle has different migration/rollback semantics. The lab doesn't run Oracle, JBoss or OpenShift. See [schema lifecycle](../../persistence/hibernate-performance/docs/VM-25-30-SCHEMA-LIFECYCLE-VALIDATION.md).

## COBOL / parser proof

Execute small GnuCOBOL and Java translation against six independently specified four-digit values. Literal CALL, COPY and direct JCL EXEC PGM are scanned with file/line evidence; missing targets and dynamic calls remain blockers. This is not a full COBOL/JCL parser or BS2000/NATURAL integration. For real numeric migration inventory PIC/COMP/packed decimal, signed fields, scale, rounding, overflow, encodings, batch ordering, checkpoints and database semantics; use independent original-runtime data and domain-approved expectations.

The authors' SAS parser case (slide 23) exposes a false green: filename-specific hardcoded metadata instead of parsing content. Our CSV analog checks exact rows, duplicates, quoted field, same content renamed, changed content under same name, malformed input. The deliberately weak parser passes a count-only test yet fails all four independent checks. No actual SAS format support claimed.

## Decision and practice

Use dependency-first phases for shared-library/platform changes with verifiable contracts and a reversible migration boundary. Keep/refactor when existing capability serves the need. Prefer source discovery and extracted tooling if end-to-end equivalence isn't feasible. Large rewrites need business decisions, real integration/data environment and staged rollout. Cost: maintaining multiple versions, test environments and review; gain: bounded blast radius and evidence per wave. Explain why artifacts coexist but EntityManager types cannot mix; draw the dependency graph; identify a missing source and stop; compare actual reports; design Oracle-specific probes before claiming parity. [Evidence contracts](MODERNIZATION-SPECIFICATION.md).

## AI-S37 — legacy API wrapping extension

[AA-17](../agentic-systems/17-LEGACY-GRAPHQL-FACADE.md) covers wrapping stable REST/SOAP services as a cheaper alternative to rewriting/migrating when only a new client surface is needed.
