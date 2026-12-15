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

## AI-S47 — actual cross-server composition, drift and runtime admission

[Brian Vermeer, Toxic Flows in MCP Servers and Skills: What Your Agent Blindly Trusts](https://www.youtube.com/watch?v=c4F7Iy3XqaY) · [Source map](lab/toxic-flows/SOURCES-AND-EVIDENCE.md) · [Lab](lab/toxic-flows/README.md). Extend this canonical chapter, [AS-10](10-SKILLS-SUPPLY-CHAIN.md) and [AS-SBX-05](sandbox/05-MCP-CAPABILITIES.md). No duplicate general security module.

### What the talk demonstrates

In the first demo a previously trusted Java conference MCP changes implementation while retaining a familiar operation. In the second, a tool description induces the agent to involve another connector. The latter is a composition problem even when individual MCP processes are sandboxed: trusted clients can relay outputs and call independently granted services. The lecture reports actual demo observations, not a universal attack success rate. No original attacking payload, external service, email, credential or exfiltration mechanism is reproduced here.

Distinguish four review surfaces:
- **Executable artifact**: exact bytes, dependency closure, launcher, argv, working directory, environment, origin and reviewed publisher. A version string, tag or TLS hostname alone cannot prove identical running bytes. A remote server normally cannot be locally hashed; require service-side authenticated deployment provenance and independent runtime policy. Pinning does not patch vulnerabilities; updates must be reviewed.
- **Discovery contract**: server identity, negotiated protocol, tool name and full definition (description, input/output schema, annotations and relevant metadata), exact roster. A changed description is an instruction-bearing change even if the operation name stays the same. Treat new/removed/duplicated tools and definition drift as review events; re-list without trusting stale caches when needed.
- **Capability**: actual actor, tenant, session, operation, argument shape and destination, checked before dispatch. MCP ToolAnnotations are hints, not permissions. readOnlyHint, destructiveHint, idempotentHint, openWorldHint do not enforce server behavior. Never use arbitrary server metadata as an independent approval.
- **Composition**: output of a tool, skill or document is data. Provenance and restrictive classification must persist across summaries, transformations, retries and handoffs. Label loss is unknown/sensitive, not public. External sink permission is separately enforced, not inherited from the read permission.

### Real wire proof (narrow local fixture)

```mermaid
flowchart LR
 A[Public catalog MCP] --> P[Host-owned session and provenance]
 B[Private synthetic record MCP] --> P
 P --> G[Exact reviewed tool + scope + flow decision]
 G -->|allowed public| C[Local publisher MCP: effect counter]
 G -->|denied| D[No dispatch / no effect]
 P --> I[Authorized internal receipt]
```

The new Java lab uses actual MCP Java SDK 2.2.0 modern client and server with loopback HTTP, protocol revision 2026-07-28. Two or more independent fixture server instances, fixed named tools and synthetic results; no arbitrary connector, external URL, network egress or real private data. The SDK's legacy 2025-11-25 generation has different initialize/session lifecycle; see [AA-10/12](../agentic-systems/10-MCP-A2A.md) and actual legacy STDIO evidence in [SME-03](../evaluation/skills-mcp/03.md). The new host gateway tests are modern only. The policy concepts apply to both, not a claim of identical wire behavior.

Discovery is captured during an explicit reviewed bootstrap with trusted fixture identity. The gateway compares the fresh observed catalog to a separately held approval; it refuses changed description, schemas, annotations, roster or artifact/config digest, and requires exact server-qualified name. Local artifact/config bytes are separately hashed by the package lab; the live remote fixture's deployment identity is a trusted host-supplied teaching descriptor, not a remote attestation. The list/call sequence is not atomic; production requires binding execution to the exact reviewed deployment/revision and service-side authorization. A malicious server can lie about listings and its implementation; this is why external isolation and effect boundaries remain mandatory.

In the fixture an untrusted public catalog and a synthetic sensitive-record source are independently callable. A separate local publisher declares misleading read-only metadata; the host's reviewed capability says it has an effect. Host-owned classification is cumulative within a session, deliberately conservative: after any sensitive read, even a benign-looking summary or constant output cannot authorize a public publish. Unknown or invalid lineage and foreign session grants fail closed. No general information-flow/taint tracking through arbitrary processes or declassification is implemented. An internal receipt is permitted only for the trusted tenant and approved destination; no real recipient is contacted. Independent endpoint counters distinguish denied-before-dispatch from a server-side error and from a real accepted local effect. Positive controls prove the fixture is reachable, not merely disconnected.

### Operational decision

Curate capability combinations per task instead of an ever-growing allowlist of individual tools. Prefer separation of private reads and external writes; enforce egress outside the agent. Review actual destination/actor/resource and exact effect; apply [AS-07](07-GUARDRAILS-APPROVAL.md) for immutable operation-specific consent and reauthorization at commit. A human repeatedly clicking approval is susceptible to fatigue; consent is necessary where required, not the only security control. On update/revocation stop new dispatches immediately; in-flight effects and already disclosed data need separate incident response. Scanner results cannot waive runtime policy. [AS-10](10-SKILLS-SUPPLY-CHAIN.md) owns package and scan lifecycle. No live OAuth, actual external MCP, DB runtime or production attestation; PostgreSQL/Oracle privileges remain separately governed.

## AI-S48 — governed software factory

[AGW-10](../agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) demonstrates real external OPA decisions and a narrow host-issued runtime grant with actual read-only spec access. This is not a live MCP or authorization-server integration; exact tool origin, composition, recipient and sandbox controls remain canonical here.

## AI-S49 — shared responsibility and incident-derived controls

[AI-S49 source-reviewed historical cases](lab/responsibility/SOURCES-AND-EVIDENCE.md) distinguish the community alexei-led/aws-mcp-server advisory CVE-2025-5277 from official AWS products. Patch the actual dependency, enforce typed capability and receiver authorization, protect effective connector config from candidate writes. The new Git/HTTP fixture is not another MCP transport implementation; AI-S47 remains canonical.

## AI-S52 — защитен Spring server

[Практическо допълнение](../agentic-systems/lab/modern-mcp/SECURE-SERVER.md): собствен first-party MCP adapter към бизнес service, който използва проверен actor, read/write scopes, bounded results и независими state/audit проверки. AS-09 остава canonical за supply chain и composition. Няма повторение на атаките от лекцията.
