# AA-17 · Legacy API facade and GraphQL demand control

P1 · **NEW LEGACY-API-FACADE**; see [AI-DE-08](../decision-engineering/08-AI-MIGRATION-ENGINEERING.md) for when the implementation itself must migrate. AI-S37 ~03:36–10:04, 25:06–28:52. [Source and evidence](lab/legacy-mcp/SOURCES-AND-EVIDENCE.md) · [Lab](lab/legacy-mcp/README.md).

## Problem and decision

A stable Java service owns business rules and records. An AI client needs a few composable capabilities, not the whole internal API. The speaker starts with BFFs for browsers/mobile and proposes a GraphQL boundary between MCP and REST/SOAP. This is a design option, not an instruction to replace all BFFs or rewrite stable services. An anti-corruption adapter maps legacy identifiers, vocabulary, nulls and errors into a contract designed for the caller. A small typed REST or Java tool adapter is often cheaper than maintaining GraphQL for two operations.

| Choice | Use when | Trade-off |
| --- | --- | --- |
| Direct typed Java tool | Same process, few stable capabilities | Smallest boundary; deploy/release coupling |
| REST adapter / dedicated BFF | Few stable remote use cases | Explicit request/response; client-specific composition |
| GraphQL facade | Multiple systems and genuinely variable projections | Schema ownership, resolver fan-out, authorization and demand control |
| Rewrite/migrate | Existing runtime or domain contract cannot be sustained | Migration parity, dependency graph, rollback; see AI-DE-08 |

A GraphQL SDL specifies types and operation signatures. Separate Query and Mutation roots distinguish read intent and side effects; they do **not** establish CQRS, separate persistence, event sourcing or automatically safe reads.

```graphql
type Query { owners: [Owner!]! }
type Owner { id: ID!, name: String!, zone: String }
```

A query selecting only id/name should not invoke an expensive zone resolver. `@QueryMapping` binds root reads, `@MutationMapping` binds a write root, `@SchemaMapping` resolves a field with its parent and `@BatchMapping` batches parents for a field. In the actual lab the REST fixture returns owners, a local XML/SOAP endpoint returns dog-zone data; Spring GraphQL executes the schema. The batch adapter coalesces two parents into one SOAP request (a deliberately batched synthetic legacy endpoint). If an actual SOAP operation accepts one ID only, DataLoader may deduplicate repeated keys but cannot magically make one backend call; add a bulk operation/cache or bound parallelism and measure calls. DataLoader must be request scoped and identity-aware.

## Demand, errors and compatibility

Variables supply typed values rather than concatenating documents. Non-null does not mean valid telephone, real birth date or authorized ID. A non-null field failure can propagate null to its nullable ancestor; partial data plus errors is not full success. A REST/SOAP adapter should distinguish not found, timeout, malformed response, SOAP Fault and denied access; never return invented values. Use deadline, bounded concurrency, XML parser with DTD/external entity loading disabled, allowlisted configured endpoint, output redaction and bounded response. The lab tests one deliberately limited XML fixture, not full WSDL/WS-Security interoperability.

A query's field count/depth is only a structural limit. List arguments, aliases, fragments, repeated fields and resolver costs multiply actual demand; cap pagination, request/response size, batch fan-out and execution budget server side. Never route arbitrary URLs supplied by a model. New optional field generally does not affect a selection that omits it, but auth and nullability changes can break consumers. Review/deprecate and test observed downstream calls, not just HTTP status.

## Persistence boundary

A facade does not replace transaction semantics. A GraphQL mutation spanning REST and SOAP is not one ACID transaction. Use durable request identity and ownership, outbox/reconciliation when appropriate, and the canonical [AA-08](08-DURABLE-WORKFLOWS.md). PG fixture uses unique key + ON CONFLICT DO NOTHING, then checks the exact original payload in a transaction. Oracle 19c has no PostgreSQL ON CONFLICT; unique constraint and INSERT with ORA-00001 handling and a subsequent exact comparison (or carefully tested MERGE with concurrent duplicate handling). Oracle empty string is NULL, unlike PostgreSQL; validate blanks before SQL. Oracle 23ai+ SQL BOOLEAN differs from 19c; use portable CHAR/NUMBER for shared legacy DDL or version-specific mapping. Transaction isolation, concurrent conflicts, timeout and rollback must be re-tested on real Oracle; manual only here.

## Exercises

1. Query owners without zone; verify zero SOAP calls. Select zone for two owners; count calls and exact values.
2. Add an expensive field without selecting it. Then add selection; explain null/error behavior.
3. Draw direct adapter vs facade for a Java 8 SOAP and a modern REST service. Keep the legacy service's behavior and release lifecycle unchanged.
4. Explain why an authenticated query may still be unauthorized for a particular object.

Read [Spring annotated controllers](https://docs.spring.io/spring-graphql/reference/controllers.html), [GraphQL specification](https://spec.graphql.org/September2025/), [OWASP GraphQL](https://cheatsheetseries.owasp.org/cheatsheets/GraphQL_Cheat_Sheet.html).

## AI-S51 — Agent-ready API contracts

[AA-21](21-AGENT-READY-API.md) — Classify each capability by semantic gap: wrap explicit bounded operation, reshape scattered workflow knowledge, redesign unsafe contract or exclude. Transport/facade choice is independent of semantic safety.
