# AA-18 · Curated GraphQL operations as MCP tools

P1 · **NEW GRAPHQL-CURATED-TOOLS**; AI-S37 ~10:04–25:06, 28:52–33:18. Protocol lifecycle stays in [AA-10](10-MCP-A2A.md) and [AA-12](12-MCP-MODERN.md); grants and consent in [AS-05](../security/05-TOOL-AUTHORIZATION.md), [AS-09](../security/09-MCP-SECURITY.md), [AS-14](../security/14-MCP-CIMD.md). [Runnable lab](lab/legacy-mcp/README.md).

## Reviewed operation contract

A named GraphQL document can be converted into a tool: operation name → tool name, description → selection guidance, variables → input JSON Schema, selection set → result projection, query/mutation → hints. GATool reads separate repository documents, validates against SDL at startup and sends the reviewed document with variable values. The released [GATool 0.1.0](https://github.com/api-agent-bridge/gatool/tree/v0.1.0) is distinct from conference branch and future snapshots. Tag uses Boot 4.1.1 and Spring AI 2.0.1; the isolated lab opts for patch 2.0.3 and Tomcat 11.0.27, requires CI compatibility proof and makes no production security certification. Default legacy stateless transport is **not** the July 2026 modern wire from AA-12. Do not copy config to a Java 8/Spring Boot 2 service.

```graphql
# Find the names of known owners; read only.
query ListOwners { owners { id name } }
```

One operation file per capability. Source control, review and tests own its lifecycle. Reject unknown schema fields, missing required variables and unexpected arguments; distinguish omission, null and defaults. GraphQL ID accepts strings and integers per coercion rules. JSON Schema defaults describe behavior; do not assume every client inserts them. Query hints are metadata, not permission enforcement. A query with a malicious resolver can still change state. Expose read-only tools in a separate catalog; restrict write credentials at downstream API as well.

## Compare surfaces

| Mode | Cost / safety |
| --- | --- |
| Handwritten typed tool | Fine-grained validation; duplicated glue if many contracts |
| GATool curated files | Exact reviewable projection; schema contract and drift checks |
| Generated all roots | Useful local inventory/prototype, accidental broad exposure |
| In-process callback | No MCP network hop; not the same security pipeline |

GATool v0.1.0 in-process callback does not automatically apply MCP scope checks, MCP argument validator or rate limiter. Enforce in the application and downstream resolver. Avoid forwarding a model-supplied actor. OAuth resource server validates signature, issuer, expiration and audience, baseline and per-tool scope; authorization server sign-in/step-up may fail. Scope is not row ownership. Token exchange uses correct downstream audience and least privilege; do not blindly forward an MCP access token to an unrelated service. Client credentials identify the service, not an end user. Elicitation or a natural language "yes" is not cryptographically bound business approval; bind approval to immutable intent, actor and operation and persist it (AA-08).

## Evaluation

The lecturer's read suite unexpectedly updated three pets and polluted later cases. Test exact tool name, exact arguments and independent observed state, then answer quality. Use fresh fixtures, writes disabled for reads, no-tool examples, missing date/phone that must prompt for input rather than invent data, cross-owner, wrong scope, malformed schema and repeated request controls. A correct tool F1 score cannot prove arguments or side effects. See canonical [AE-06](../evaluation/06-TOOL-TRAJECTORY.md), [AE-08](../evaluation/08-SECURITY-RED-TEAMING.md). The [Promptfoo worksheet](lab/legacy-mcp/PROMPTFOO.md) is optional; deterministic wire tests run without any model.

Read [GATool tag README](https://github.com/api-agent-bridge/gatool/blob/v0.1.0/README.md), [MCP 2025-11-25 authorization](https://modelcontextprotocol.io/specification/2025-11-25/basic/authorization), [RFC 8693](https://www.rfc-editor.org/rfc/rfc8693), [Keycloak docs](https://www.keycloak.org/documentation).

## AI-S51 — Agent-ready API contracts

[AA-21](21-AGENT-READY-API.md) — Curated tool descriptions should expose dependencies, reversibility, blast radius and independently observable completion. Intent composition stays in application code; annotations are not authorization.
