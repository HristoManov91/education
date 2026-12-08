# Dependency-first migration lab — AI-S36

Extension to [AI-DE-08](../../08-AI-MIGRATION-ENGINEERING.md), not a new module. [Source/evidence](../../MODERNIZATION-EVIDENCE.md) · [contracts](../../MODERNIZATION-SPECIFICATION.md).

## Real Java migration

The checked-in [portfolio](portfolio/pom.xml) is a deliberately historical Java8/Boot2.7.18 source project. Never deploy it or expose it beyond loopback. The runner copies to a temporary directory, uses a disposable local Maven repository, runs old build and actual PG17 HTTP/JPA tests, inventories real dependency trees, dry-runs and applies only reviewed OpenRewrite JPA namespace recipe, updates POMs explicitly to Java21/Boot3.5.16, publishes shared first, tests consumers, compares independent reports and checks old/new artifact boundary. Git revert restores source; new writer/old reader probe verifies compatible persisted row in separate schema. The old business rule remains deliberately unchanged, not approved for real claims.

Requirements: Maven 3.x capable of running on Java8, actual JDK8 and JDK21, Python 3.12, disposable PostgreSQL 17 on loopback. Create a fresh isolated database education with user education and fixture password using your own local environment; never set variables to real business infrastructure. The runner creates isolated uniquely named schemas; discard that disposable database after the lab. JDK8/JDK21 homes must be real. No external credentials or model calls.

~~~bash
export JDK8_HOME=/path/to/jdk8
export JDK21_HOME=/path/to/jdk21
export MIG_DB_DSN=postgresql://education:education_fixture@127.0.0.1:5432/education
python -m pip install -r requirements.txt
python run_portfolio.py --out target/portfolio-evidence --maven-repo /tmp/education-mig36-maven
~~~

Use a new output directory per run. CI uses actual PG17 service and two installed Temurin JDKs. See [workflow](../../../../.github/workflows/ai-legacy-modernization.yml). Maven downloads only; no provider. Read summary.json, audit.json, namespace.patch, migration-plan.json, inventories, normalized parity, explicit write/read logs, Surefire XML and Git bundle. Artifact publication is local, not real enterprise release. Code revert and old read over compatible schema do not prove rollback after destructive DDL.

## Real small COBOL / parser

With GnuCOBOL installed from your approved OS distribution and JDK21:

~~~bash
python -m unittest -v test_migration_graph test_legacy
python run_legacy.py --out target/legacy-evidence
~~~

See [bounded source](legacy/batch/main.cob), [rule](legacy/batch/rule.cob), [copybook](legacy/batch/limits.cpy), [independent expected rows](legacy/batch/expected.json), [scanner](legacy_inventory.py), [CSV negative control](parser_guard.py). GnuCOBOL executes literal call and copybook; JCL is scanned, not executed. Scanner limited to recognized free-format statements and explicit PGM, not a full parser. Java counterpart accepts exactly four ASCII digits. Results are not evidence of SAS/COBOL enterprise migration or Oracle parity.

## Operational practice

Read [PLAN](PLAN.md), [DEPENDENCIES](DEPENDENCIES.md), [PROGRESS](PROGRESS.md), [AUDIT](AUDIT.md) and [skill](skills/migrate-portfolio/SKILL.md). The templates are instructional. The fixture's real reports, not a generated Markdown assertion, prove executed checks. No auto-merge or production approval.
