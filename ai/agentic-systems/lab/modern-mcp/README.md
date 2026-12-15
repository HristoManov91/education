# Modern MCP labs — AI-S34 (extensions to AA and AS)

Study [AA-12](../../12-MCP-MODERN.md), [AA-13](../../13-MCP-MRTR.md), [AA-14](../../14-MCP-APPS.md), [AA-15](../../15-MCP-TASKS.md), [AA-16](../../16-MCP-SKILLS.md), [AS-14](../../../security/14-MCP-CIMD.md). [Source map](SOURCES-AND-EVIDENCE.md) · [contracts](SPECIFICATION.md) · [NotebookLM](NOTEBOOKLM.md).

JDK25, Spring Boot 4.2.0, Spring AI 2.1.0, MCP Java SDK 2.2.0, SkillsJars plugin 0.0.7, Python 3.12, PostgreSQL 17, Playwright 1.55.0. No new root reactor dependency. Java test fixture starts loopback HTTP servers with synthetic local identities. JWT test creates local keys; no production credentials.

Run from this directory:

```bash
mvn -B --no-transfer-progress clean test
python -m pip install -r requirements.txt
python -m unittest -v test_cimd_policy
mvn -B --no-transfer-progress -f skills-provider/pom.xml clean install
mvn -B --no-transfer-progress -f skills-consumer/pom.xml com.skillsjars:maven-plugin:0.0.7:extract -Ddir="$PWD/target/extracted"
# Set PG_DSN to an isolated disposable PG17 database; do not point at business data.
export SKILL_JAR="$PWD/skills-provider/target/education-report-skills-1.0.0.jar"
export EXTRACTED="$PWD/target/extracted"
python -m unittest -v test_extensions
python -m playwright install chromium
python browser_check.py
```

The DB fixture creates education_mcp_task; use a fresh database and discard it after the lab. Read/approval/cancel use a synthetic actor, not live OAuth. The tasks/skills server is a deliberately bounded wire model; no complete extension SDK claim. Browser check exercises local HTML and limited host policy only. [CI](../../../../.github/workflows/modern-mcp.yml) establishes actual execution, versions and reports. The source branch contains evidence definitions; do not infer passing status before the run.

## AI-S52 — разработване и защитаване на MCP server

[Практическо разширение на Dan Vega](SECURE-SERVER.md): избор на primitives, типизирани и ограничени документи, actor от проверен Spring Security контекст, per-tool read/write policy и локален audit. [DocumentService](src/main/java/edu/mcp/DocumentService.java) · [Domain tests](src/test/java/edu/mcp/DocumentServiceTest.java) · [Spring HTTP proof](src/test/java/edu/mcp/SpringMigrationTest.java). Без нови зависимости/модул; изпълнение се потвърждава отделно от CI.
