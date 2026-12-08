# AI-S36 — source and evidence map

Reviewed 2026-12-08. [Modernizing legacy code with AI: hands on examples & lessons learned](https://www.youtube.com/watch?v=FvVe9J0Abjg), Koen Vanderkimpen and Wim Lambrecht (Smals), Devoxx, 8 October 2026. Reopened exact user-supplied English auto-generated SRT: 81,672 characters, 1,156 cues, 00:00:03.274–00:50:36.015. Read [84-page original slide deck](https://www.smalsresearch.be/wp-content/uploads/2026/10/devoxx2026-legacy-and-AI-slides.pdf), including case slides 20–23 and Jakarta/sidetrack slides 37–56. Normalize clear caption errors with slides; no transcript copied.

| Approximate interval / slide pages | Source contribution | Destination |
| --- | --- | --- |
| 00:03–11:55 / 7–17 | Context/harness, legacy spectrum, indirect tooling, human control | AI-DE-03/04 and AI-DE-08 |
| 12:00–24:00 / 19–32 | Seven author-reported cases, dependency tools, expert RAG, SAS false green, VBA pipeline | AI-DE-08, bounded legacy and parser labs |
| 24:00–39:30 / 34–56 | Jakarta Odysseus, team preparation, plan/progress/audit, sidetrack | AI-DE-08, portfolio fixture |
| 39:30–47:28 / 57–72 | Dependency family migration, prompting vs role agents vs specs vs skills, deterministic gates | AI-DE-08, migration skill, SDD |
| 47:28–50:36 / 73–83 | Cost/skills/domain ownership, indirect-first and shared good practices | AI-DE-08, existing team/FinOps |

Case counts (789 COBOL programs / 216 JCL / 22 analyzer tools; 250+ programs in expert-capture case; 1,400 SAS jobs / 51 TB; 200+ Word templates) are author reports. Not independent measurements. Original Odysseus, SAS, VBA and BS2000 code unavailable. The lecture's COBOL-to-Java case was planning/ongoing; no claim of completed equivalence. Economic predictions are not verified forecasts.

## Independently inspected version boundaries

- [Boot v2.7.18 dependencies](https://github.com/spring-projects/spring-boot/blob/v2.7.18/spring-boot-project/spring-boot-dependencies/build.gradle), [Boot v3.5.16 dependencies](https://github.com/spring-projects/spring-boot/blob/v3.5.16/spring-boot-project/spring-boot-dependencies/build.gradle): checked Hibernate 5.6.15.Final → 6.6.53.Final, JPA 2.2.3 → 3.1.0, pgJDBC 42.3.8 → 42.7.11. Actual resolved tree checked separately by CI.
- [Spring Boot 3 migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide), [Hibernate 6.0 migration guide](https://docs.hibernate.org/orm/6.0/migration-guide/migration-guide.html), [Jakarta EE 9](https://jakarta.ee/specifications/platform/9/), [JPA 3.1](https://jakarta.ee/specifications/persistence/3.1/). Our isolated Boot migration is not EAP.
- [OpenRewrite ChangePackage](https://docs.openrewrite.org/recipes/java/changepackage), [Jakarta recipe](https://docs.openrewrite.org/recipes/java/migrate/jakarta/javaxmigrationtojakarta), [RHE-05](../agentic-development/regulated-harness/05.md): real core ChangePackage via Maven plugin 6.46.0, narrow JPA namespace; full recipe suite not applied. No commercial licensing conclusion.
- [Maven dependency tree](https://maven.apache.org/plugins/maven-dependency-plugin/tree-mojo.html), [GnuCOBOL](https://gnucobol.sourceforge.io/), [PostgreSQL 17](https://www.postgresql.org/docs/17/), [Oracle JDBC 19c](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/). Actual GnuCOBOL/PG versions recorded by runtime.

Portfolio, claims behavior, COBOL, CSV and evidence artifacts are authored synthetic fixtures. Actual tests target real Java/Maven/OpenRewrite/Boot/Hibernate/PG/GnuCOBOL, but proof is limited to declared contracts and CI outputs. No model calls, production data, real human approval, original EAP/SAS/VBA/COBOL estate, Oracle runtime, full parser, live RAG, production migration or security benchmark. Do not infer success from code presence.
