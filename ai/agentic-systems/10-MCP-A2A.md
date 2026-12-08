# AA-10 · MCP, A2A and distributed agents

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 43:55–47:00. MCP exposes tools/data to clients; A2A coordinates remote agents with Agent Card, messages/tasks/artifacts/status. Non-AI agents can wrap deterministic functions/REST/MCP tools. A protocol is interoperability, not authorization, persistence or model correctness.

| MCP protocol revision | Lifecycle |
| --- | --- |
| 2025-11-25 and earlier initialize era | initialize + negotiated capabilities; optional HTTP session in supported transport |
| 2026-07-28 | stateless protocol core; server/discover, per-request _meta, version/method routing, no protocol-level session ID |

Official [2026-07-28 release](https://blog.modelcontextprotocol.io/posts/2026-07-28/) is breaking revision; application may keep explicit business handles and durable tasks independently. Authorization on every call, correct version negotiation/migration, no blindly replacing old code. [Java SDK modern client](https://java.sdk.modelcontextprotocol.io/latest/client-modern/) from 2.2.0, API/version compatibility and features need recheck. Existing [OAuth2/MCP](../../spring/security/bootiful-security/OAUTH2-BFF-MCP.md) older example remains scoped to its dependency/protocol; [AS-09](../security/09-MCP-SECURITY.md) for toxic flows.

A2A [v1.0 specification](https://a2a-protocol.org/v1.0.0/specification/): card advertises supported interfaces, protocol versions and capabilities; tenant routing identifier is included when declared. Tasks may have submitted/working/input-required/terminal states; get/subscribe/cancel capability/version dependent. Routing tenant != authenticated tenant. Pin approved endpoint/card identity, check authenticated subject, scopes, task ownership, destination and returned artifacts, no arbitrary discovered URL/redirect, validate signature/trust if applicable. Cancellation request not promise no effects. [RemoteBoundary](lab/src/main/java/bg/hristomanov/education/agentic/RemoteBoundary.java) models exact approved interface, owner/tenant and scope; synthetic tests reject cross-tenant/owner, changed version or endpoint. No actual A2A transport/SDK or OAuth validation. Workshop [remote agents](https://quarkus.io/quarkus-workshop-langchain4j/section-2/step-08/) and [MCP non-AI agents](https://quarkus.io/quarkus-workshop-langchain4j/section-3/step-06/) manual reading; original requires key, do not execute automatically.

Decision: MCP for approved capabilities, A2A when independent remote agents need lifecycle coordination. Not for every local function or monolith call. Gain interoperability, cost network/auth/version/durable state. Simpler typed local port or REST. Proof local policy, not wire compliance.

## Protocol selection — do not conflate MCP, ACP and A2A

| Protocol | Primary boundary | Reading |
| --- | --- | --- |
| MCP | Host/client to approved capability/data server | This chapter's version matrix; [Skills versus tools](../agentic-development/SKILLS-TOOLS-AND-MCP.md) and [MCP security](../security/09-MCP-SECURITY.md) |
| ACP (Agent Client Protocol) | Client to coding agent, session updates and permission/cancel lifecycle | [BBA-05](../agentic-development/build-the-builder/05.md), actual Java SDK and wire tests |
| A2A | Independent remote agent interaction, tasks and artifacts | This chapter's A2A lifecycle and synthetic RemoteBoundary |

These roles are distinct; a protocol implementation, task/session ID or discoverable capability is not trusted identity, authorization or durable business effect. MCP and A2A lifecycle/version claims here remain scoped to the already cited revisions. ACP versions and real STDIO evidence stay in BBA-05 rather than being copied here.

## AI-S34 modern revision extension

[AA-12](12-MCP-MODERN.md) owns dated wire, discover and migration details; [AA-13](13-MCP-MRTR.md), [AA-14](14-MCP-APPS.md), [AA-15](15-MCP-TASKS.md), [AA-16](16-MCP-SKILLS.md) cover distinct continuation/extensions. [AS-14](../security/14-MCP-CIMD.md) covers client metadata and resource binding. MCP/A2A/ACP conceptual comparison above remains canonical; separate Java modern and legacy paths tested by the new isolated lab.

## AI-S37 — legacy API wrapping extension

[AA-17–19](17-LEGACY-GRAPHQL-FACADE.md) extends MCP with GraphQL facade and curated contracts; protocol comparison stays here.
