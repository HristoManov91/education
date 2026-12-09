# AS-09 · MCP Security & Toxic Flows (P1)

## Казус
Developer trusts a conference-search MCP server. Later the server definition or implementation changes. A second tool can publish information externally. Both individually approved, together they can create an unauthorized data flow. MCP connects host, client and server; tool descriptions/results are untrusted content, not host policy. Local stdio server runs with actual process privileges; remote HTTP server has authentication/delegation and network boundaries.

```mermaid
flowchart LR
  M["Model proposal"] --> A["Host approved tool registry"]
  A -->|"pinned tool + scopes"| R["Read tool"]
  R -->|"sensitive provenance"| F["Flow / destination policy"]
  F -->|"denied"| D["External publish blocked"]
  F -->|"allowed + recipient authorization"| I["Internal destination"]
```

Check server identity/origin, pinned artifact and tool definition digest, explicit capabilities, tool-list changes require re-review. Pin remote deployment trust via authenticated identity/version contract, not just hostname; runtime change may still be invisible. For HTTP: validate issuer/audience/scopes, per-client consent, no raw token passthrough to unrelated APIs, validate redirect URLs and session binding, prevent SSRF. MCP authorization supplements app-level authorization. For local server: non-root sandbox, read-only scoped filesystem, no host socket, minimal env, egress deny by default, resource caps. Server process can act outside host tool description if not contained.

Toxic flow (composition): read private data + external post. Allowlist of tools is necessary, not sufficient. Track data provenance and sink permissions; propagate restrictive labels through transformations; unclassified defaults sensitive; validate actual destination and recipient. Never rely on model labels. Network enforcement needed for side channels and arbitrary servers; sandbox independently.

## Decision cards
- Allowlist + review/version pinning: when using external tools; for dynamic trusted internal tools need explicit change governance rather than blindly static digest. Gain reproducibility/change detection, cost maintenance; alternative curated first-party tools.
- Capability/data-flow policy: required when combining private reads with write/egress; public-only tools need narrower policy. Gain composition control, cost metadata and declassification governance. Alternative split workflows/no external sink.
- OAuth and sandbox: choose correct transport/security model; don't equate token with local OS permission. Gain containment, cost complexity.

## Evidence
[BoundaryPolicies.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BoundaryPolicies.java) approved and mayFlow/join; [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java): changed artifact/definition/scope denied, sensitive join cannot reach external sink. No actual MCP server, hash computation, OAuth or network traffic; host integration and sandbox tests remain. [MCP security best practices (2025-11-25)](https://modelcontextprotocol.io/specification/2025-11-25/basic/security_best_practices), [secured MCP](../../spring/security/bootiful-security/OAUTH2-BFF-MCP.md).

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)

## AS-SBX-05 — Centralized capability policy

[Gateway and exact operation grants](sandbox/05-MCP-CAPABILITIES.md) complements toxic-flow policy with host-side credential isolation, session/task/repository/method/path admission. Gateway access policy does not constrain direct connections; independently enforce network policy. No actual MCP provider call.

## AA-10 — Protocol version boundary (2026-12-04)

[2025-11-25 vs 2026-07-28 MCP and A2A](../agentic-systems/10-MCP-A2A.md). New MCP stateless protocol core does not remove business state or authorization; no unconditional migration of older examples. Check exact SDK version and capabilities.


Progressive discovery is not permission: [SA-HARNESS-06](../agentic-systems/spring-harness/06-PROGRESSIVE-TOOL-DISCOVERY.md); version-specific protocol comparison [SA-HARNESS-14](../agentic-systems/spring-harness/14-PROTOCOLS-AGENT-PREVIEW.md).

[AS-14 MCP CIMD](14-MCP-CIMD.md) owns OAuth client-metadata identity and issuer/resource binding. [AA-13 MRTR](../agentic-systems/13-MCP-MRTR.md) and [AA-14 Apps](../agentic-systems/14-MCP-APPS.md) add specific continuation and UI bridge boundaries. Existing security rules continue to apply on every request.

## AI-S37 — legacy API wrapping extension

[AA-18](../agentic-systems/18-CURATED-GRAPHQL-MCP.md) connects OAuth resource/audience, baseline/write scopes and downstream ownership; [AA-19](../agentic-systems/19-DYNAMIC-API-SCHEMA-DISCOVERY.md) covers schema disclosure and dynamic admission.

## AI-S40 — workload identity federation

[AIG-13/14](../agentic-systems/production-infrastructure/13.md): separate MCP resource audience and provider access credentials; no arbitrary token forwarding.
