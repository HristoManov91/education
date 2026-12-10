# AA-21 — Agent-ready API labs

[Lesson](../../21-AGENT-READY-API.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [Specification](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md).

Independent synthetic examples, Java 21+ APIs compiled on Temurin 25 in CI; Python 3.12 local fixture. No paid model calls, Codex, actual Clever Cloud/Cloudflare/Postmark API, deployment or customer data. No global dependency changes.

## 1. Actual HTTP and semantic contracts

```bash
cd ai/agentic-systems/lab/agent-ready-api
classes="$(mktemp -d)"
trap 'rm -rf "$classes"' EXIT
javac --release 25 --add-modules jdk.httpserver -d "$classes" SemanticContracts.java RestartOperations.java AgentReadyHttp.java HttpContracts.java
java --add-modules jdk.httpserver -cp "$classes" edu.agentready.HttpContracts
```

Expected final marker: AI_S51_HTTP_PASS 26. [Named runner](HttpContracts.java) checks exact inventory and each observed outcome; no disabled tests. Two actual owned loopback servers use fixed synthetic principal tokens; not production IAM. Fixed seven-endpoint fan-out, negative cases for unavailable/malformed/oversize/stale/conflicting observations and actual local timeout, strict scope. [SemanticContracts](SemanticContracts.java) is trusted curated classification and bounded typed read-plan admission, not Code Mode execution. [RestartOperations](RestartOperations.java) is in-memory operation/receipt policy, with explicit trusted worker and independent state observation; no actual deployment or durable restart worker. Golden prompt fixtures are hand-authored trajectories, not live model eval.

## 2. Actual PostgreSQL 17 JDBC

Requires a **disposable local database aa51**, PostgreSQL 17, JDK25, Maven. The runner refuses non-loopback URLs or other DB names; creates/drops only a fresh generated schema. Do not point at any real database. CI provides its own PostgreSQL container with synthetic credentials. For local run, start an owned PG17 container bound to loopback, choose a free port, create the disposable DB and user, export the following values for that disposable instance only:

```bash
cd ai/agentic-systems/lab/agent-ready-api/postgres
# Example CI-equivalent values; use only for your local disposable instance.
export AA51_PG_URL=jdbc:postgresql://127.0.0.1:5432/aa51
export AA51_PG_USER=aa51
export AA51_PG_PASSWORD=aa51-fixture-only
mvn -B --no-transfer-progress org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies
classes="$(mktemp -d)"
trap 'rm -rf "$classes"' EXIT
javac --release 25 -d "$classes" ImpactStore.java PostgresContracts.java
java -cp "$classes:target/dependency/*" edu.agentready.pg.PostgresContracts
```

Expected marker AI_S51_POSTGRES_PASS 13. [pgJDBC 42.7.15](https://central.sonatype.com/artifact/org.postgresql/postgresql/42.7.15) in isolated POM, not a root version change. [Schema](postgres/schema.sql), [application policy](postgres/ImpactStore.java) and [named tests](postgres/PostgresContracts.java): durable plan/receipt across fresh connections/store instance, separate reviewer, exact dependency roster, actual row locks and observed blockers, rollback injection at receipt constraint, exact replay. Only synthetic payload and relationships are affected. Shared parent locking is a **cooperative writer protocol**, not proof of protection against direct privileged SQL. Trusted reviewer/backup metadata/clock, no real backup restore, IAM, HTTP-to-JDBC integration or external deletion. [Oracle manual verification](postgres/ORACLE-MANUAL.md), no Oracle runtime.

## 3. reShapr 1.1.0 opt-in

[Manual exercise](reshapr-manual/README.md) with isolated OpenAPI fixture and no write behavior. Four Python automated local fixture cases; actual reShapr runtime is not executed in CI. Use explicit manual version and acceptance steps. Never substitute static checks for a successful gateway run.

| Evidence group | Expected cases |
| --- | ---: |
| Java semantic and HTTP/lifecycle | 26 |
| PostgreSQL JDBC | 13 |
| Local OpenAPI/HTTP fixture | 4 |
| Total automated | 43 |
| Real reShapr runtime | manual-only |

[Dedicated CI](../../../../.github/workflows/ai-agent-ready-api.yml) runs independent jobs and checks exact pass markers. Expected count is not actual evidence until CI completes. Runtime limits: no live model, no untrusted script, no production auth, no distributed snapshot, no persistent async REST restart, no external exactly-once, no real reShapr proof or Oracle execution.
