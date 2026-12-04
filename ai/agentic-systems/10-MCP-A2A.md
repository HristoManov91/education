# AA-10 · MCP, A2A and distributed agents

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 43:55–47:00. MCP exposes tools/data to clients; A2A coordinates remote agents with Agent Card, messages/tasks/artifacts/status. Non-AI agents can wrap deterministic functions/REST/MCP tools. A protocol is interoperability, not authorization, persistence or model correctness.

| MCP protocol revision | Lifecycle |
| --- | --- |
| 2025-11-25 and earlier initialize era | initialize + negotiated capabilities; optional HTTP session in supported transport |
| 2026-07-28 | stateless protocol core; server/discover, per-request _meta, version/method routing, no protocol-level session ID |

Official [2026-07-28 release](https://blog.modelcontextprotocol.io/posts/2026-07-28/) is breaking revision; application may keep explicit business handles and durable tasks independently. Authorization on every call, correct version negotiation/migration, no blindly replacing old code. [Java SDK modern client](https://java.sdk.modelcontextprotocol.io/latest/client-modern/) from 2.2.0, API/version compatibility and features need recheck. Existing [OAuth2/MCP](../../spring/security/bootiful-security/OAUTH2-BFF-MCP.md) older example remains scoped to its dependency/protocol; [AS-09](../security/09-MCP-SECURITY.md) for toxic flows.

A2A [v1.0 specification](https://a2a-protocol.org/v1.0.0/specification/): card advertises supported interfaces, protocol versions and capabilities; tenant routing identifier is included when declared. Tasks may have submitted/working/input-required/terminal states; get/subscribe/cancel capability/version dependent. Routing tenant != authenticated tenant. Pin approved endpoint/card identity, check authenticated subject, scopes, task ownership, destination and returned artifacts, no arbitrary discovered URL/redirect, validate signature/trust if applicable. Cancellation request not promise no effects. [RemoteBoundary](lab/src/main/java/bg/hristomanov/education/agentic/RemoteBoundary.java) models exact approved interface, owner/tenant and scope; synthetic tests reject cross-tenant/owner, changed version or endpoint. No actual A2A transport/SDK or OAuth validation. Workshop [remote agents](https://quarkus.io/quarkus-workshop-langchain4j/section-2/step-08/) and [MCP non-AI agents](https://quarkus.io/quarkus-workshop-langchain4j/section-3/step-06/) manual reading; original requires key, do not execute automatically.

Decision: MCP for approved capabilities, A2A when independent remote agents need lifecycle coordination. Not for every local function or monolith call. Gain interoperability, cost network/auth/version/durable state. Simpler typed local port or REST. Proof local policy, not wire compliance.
