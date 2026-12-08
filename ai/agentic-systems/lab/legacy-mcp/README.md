# AI-S37 · Legacy API facade laboratory

[AA-17](../../17-LEGACY-GRAPHQL-FACADE.md) · [AA-18](../../18-CURATED-GRAPHQL-MCP.md) · [AA-19](../../19-DYNAMIC-API-SCHEMA-DISCOVERY.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md).

Isolated Java 21 / Boot 4.1.1 / Spring AI 2.0.3 / GATool 0.1.0. Tag baseline AI 2.0.1; patch compatibility is tested, not presumed. Local loopback-only Spring GraphQL and GATool legacy stateless MCP; local JDK HTTP REST and limited SOAP fixtures, no WSDL generation. Actual schema resolver batching with downstream counters. Only reviewed reads published; mutation policy/idempotency is a separate real PG17 transaction lab, not a fully authenticated MCP write endpoint. DynamicPolicy is a deliberately constrained independent AST policy and lexical fixture, not the GATool experimental Lucene/embedding runtime. A separate boot context enables actual GATool dynamic-three-step, checks all three tool names on the wire and zero dispatch. This proves tool registration, not dynamic retrieval/execution quality. [Optional exercise](PROMPTFOO.md) for Keycloak and Promptfoo; no browser OAuth, external API or inference. Oracle-specific manual SQL discussion in AA-17. No claim of original PetClinic or Antwerp reproduction.

```bash
mvn -f ai/agentic-systems/lab/legacy-mcp/pom.xml clean test
# PG test requires disposable PG17 on loopback; see workflow fixture env.
```

CI runs all named test methods including real PG; do not infer passing results from source. Do not expose this deliberately unauthenticated lab beyond loopback. No paid model, credentials, production data or Codex.
