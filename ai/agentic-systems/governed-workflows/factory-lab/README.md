# AI-S48 — Governed software factory lab

[AGW-10](../10-SOFTWARE-FACTORY.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [PostgreSQL/Oracle](DATABASES.md) · [Recall](NOTEBOOKLM.md).

Standalone Java 25 / Maven, PostgreSQL 17 (actual JDBC against a disposable database), OPA 1.22.4 (actual Rego and HTTP Data API), Jackson 2.22.1 BOM, Spring Boot 4.2.0 dependency management only (not a Spring runtime). No global dependency upgrade or deployment of OpenJCockpit. Fixed synthetic identities and project facts, no external model or provider keys. OPA image version tag is pinned, PostgreSQL major tag is explicit; this is not a full supply-chain attestation.

## Run locally (explicit opt-in, disposable services only)

Linux/macOS with Docker and Java25/Maven. Do not point the lab at an existing business database. Use the same dedicated containers as CI, loopback only. The test database name/user/password below are disposable fixture values. Cleanup only the two owned fixture containers. An existing container/port collision is an error, not authorization to stop someone else's service.

```bash
cd ai/agentic-systems/governed-workflows/factory-lab
docker run --rm -d --name education-sf-pg -p 127.0.0.1:15432:5432 \
  -e POSTGRES_DB=factory -e POSTGRES_USER=factory -e POSTGRES_PASSWORD=factory-test-only postgres:17
docker run --rm -d --name education-sf-opa -p 127.0.0.1:18181:8181 \
  -v "$PWD/opa:/policy:ro" openpolicyagent/opa:1.22.4 run --server --addr=0.0.0.0:8181 /policy/factory.rego
# Check service readiness before running tests:
docker exec education-sf-pg pg_isready -U factory -d factory
curl --fail http://127.0.0.1:18181/health
docker run --rm -v "$PWD/opa:/policy:ro" openpolicyagent/opa:1.22.4 test /policy --format=json > opa-results.json
FACTORY_LAB_ENABLED=true mvn -B -ntp clean test
python3 verify_inventory.py
# Stop only if these are the two fixture containers you started.
docker rm -f education-sf-pg education-sf-opa
```

All DB tests create and drop a fresh unique schema. The JDBC URL is fixed to a disposable loopback database, optional FACTORY_PG_PORT / FACTORY_OPA_PORT only. Actual PG major is asserted. Tests refuse to run DB/OPA integration without explicit FACTORY_LAB_ENABLED=true; missing dependencies are failures, not skips.

| Evidence | Count |
| --- | ---: |
| [Readiness and versioned team/spec identity](src/test/java/edu/factory/ReadinessTest.java) | 8 |
| [Actual OPA and Java failure cases](src/test/java/edu/factory/PolicyClientTest.java) | 6 |
| [PostgreSQL concurrency, recovery, journal and dependencies](src/test/java/edu/factory/PostgresQueueTest.java) | 11 |
| [Integrated factory and exact-head eligibility](src/test/java/edu/factory/FactoryIntegrationTest.java) | 5 |
| [Actual Rego policy tests](opa/factory_test.rego) | 9 |
| Total | 39 |

[Readiness](src/main/java/edu/factory/Readiness.java) checks independently defined question/service/acceptance obligations, exact current review and config fingerprints; it is not semantic requirements evaluation or a generic spec parser. [SpecQueue](src/main/java/edu/factory/SpecQueue.java) and [schema](src/main/resources/schema.sql) use short project-row transactions with durable attempt epochs, bounded claims, partial unique index, transactionally recorded transitions and explicit reconciliation. No network effect inside a queue transaction. Only one finite reviewed plan per fixture project; changed config blocks subsequent dispatch, and a third no-effect attempt remains held for a human. No automatic replan, queue deletion, arbitrary skip, process restart, real runtime sender, real remote idempotency or cancellation. The tests reopen connections/state, not full process failure across providers. The trusted actor/receipt model is not authentication. OPA checks known actions; the gateway remains the enforcement point.

[PolicyClient](src/main/java/edu/factory/PolicyClient.java) uses a fixed local endpoint, bounded request time, no redirects and strict result parsing. A production client also needs authenticated service identity, protected policy revision, streaming body/time bounds and current resource/tenant authorization. [FactoryController](src/main/java/edu/factory/FactoryController.java) evaluates OPA outside DB locks, rechecks claim identity inside the transaction, binds ephemeral runtime grants and verifies current exact candidate. [Integration](src/main/java/edu/factory/Integration.java) returns ELIGIBLE only for reviewed low risk and both flags; a separate observed integration receipt is required to release the queue. CI evidence in this fixture is independently constructed synthetic named receipts, not live GitHub CI data. No auto-merge call exists. The test oracle measures actual local DB state and OPA results, not provider execution or production release.

CI is authoritative for runtime evidence. Local environment has JDK21, no Maven/Docker/OPA/PG; no local runtime pass claimed. Actual Oracle testing remains manual. Embabel/LiteLLM/ControlTower are source-study; contextual bandits mentioned in the talk are not implemented.
