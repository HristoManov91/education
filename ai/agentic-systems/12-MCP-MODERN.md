# AA-12 · Modern MCP wire, stateless replicas and capability discovery

P1 · **EXTEND TOOLS-PROTOCOLS**, not another MCP overview. Start at [AA-10](10-MCP-A2A.md). [James Ward — MCP 2.0](https://www.youtube.com/watch?v=fShgG3jtkXQ), AI-S34, ~03:30–10:00 and 14:25–20:30. Lecture uses "2.0" informally; normative revision is **2026-07-28**. [Source/evidence](lab/modern-mcp/SOURCES-AND-EVIDENCE.md).

## Version boundary

| Concern | Legacy 2025-11-25 | Modern 2026-07-28 |
| --- | --- | --- |
| Connection setup | initialize/initialized lifecycle; HTTP session optional | no initialize; optional client server/discover |
| Negotiation | initialized protocol version | per-request _meta protocolVersion, clientInfo, clientCapabilities with io.modelcontextprotocol/ prefix |
| Server-initiated input | request over available back-channel | explicit input_required round trip, [AA-13](13-MCP-MRTR.md) |
| HTTP | Streamable HTTP, optional GET stream | POST; no dedicated GET back-channel; response may stream SSE |
| Discovery/catalog | list methods | server/discover; list responses carry ttlMs/cacheScope |
| Change notification | connection-oriented | separate subscriptions/listen POST stream where supported |

Roots, sampling and logging are deprecated in the 2026 revision; do not treat all deprecated features as removed from every older implementation. Server/discover tells a client which versions and capabilities are available. An application may explicitly choose legacy vs modern clients; the Java 2.2.0 modern client does not automatically implement every legacy path. Use [official versioned specification](https://modelcontextprotocol.io/specification/2026-07-28), [Java SDK 2.2.0](https://github.com/modelcontextprotocol/java-sdk/tree/v2.2.0). Spring AI 2.1.0 uses STATELESS for legacy stateless transport and MODERN for the new protocol. A missing session header by itself does not prove modern compatibility.

## Gateway and cache

Mcp-Method mirrors the JSON-RPC method; for tools/call, Mcp-Name mirrors tool name. MCP-Protocol-Version must agree with request metadata. Validate before invoking business handlers. Header routing alone cannot authenticate a caller. Rediscover before using changed capabilities; a long TTL is not permission. Private listings must stay scoped to the authenticated identity. Java clients cache discovery/catalog per client: sharing a transport does not authorize sharing a client/cache across tenants. Treat invalidations as freshness hints; validate each call against current authorization.

Stateless transport is not stateless business logic. A server may return an explicit handle; a different server instance can resolve it only if shared state exists and tenant ownership is rechecked. Never trust a handle as identity. Real side effects require the durable rules in [AA-08](08-DURABLE-WORKFLOWS.md).

## Evidence and exercise

[ModernMcpTest](lab/modern-mcp/src/test/java/edu/mcp/ModernMcpTest.java) launches real SDK HTTP endpoints and client, verifies private cache isolation, wrong headers/version, missing auth, and A→B explicit handles with a shared in-memory store. [SpringMigrationTest](lab/modern-mcp/src/test/java/edu/mcp/SpringMigrationTest.java) runs separate Spring Boot contexts with the same annotated tool. The fixture is not a load-balancer, distributed cache, subscription bus or production conformance suite. Compare actual envelopes, then try changing the request's declared version without changing the route. CI is the authority for test status.

## AI-S37 — legacy API wrapping extension

[AA-18](18-CURATED-GRAPHQL-MCP.md) uses released GATool 0.1.0 and legacy stateless MCP, not the modern July wire. Keep version pins separate.

## AI-S52 — практически server adapter

[Dan Vega: защитен MCP server](lab/modern-mcp/SECURE-SERVER.md) свързва version-specific transport, tools/resources/prompts, аннотации, bounded results и Spring Security с контролирани бизнес операции. Оригиналният March 2026 demo не е modern July wire; използваме съществуващите 2.1.0/2.2.0 pins.
