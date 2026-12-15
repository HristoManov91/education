# AS-05 · Tool Calling, Authorization & Excessive Agency (P1)

## Казус
Моделът може да поиска readBooking или cancelBooking за чужд ID. Ако username идва от model arguments или общ admin token, той може да се превърне в confused deputy. Tool description е интерфейс, не authorization.

Naive: cancel(bookingId, userFromPrompt). Good: server extracts authenticated principal and scopes, resource service checks tenant/owner and business condition, default read-only, narrow tools instead of general SQL/shell/HTTP. Never accept role or actor from generated JSON. RBAC/scope е само първи филтър; object-level authorization е отделна проверка. В distributed service проверявай delegated tokens, audience, issuer, expiration, scopes и tenant; не разчитай на thread-local SecurityContext през async boundary без explicit propagation.

```mermaid
sequenceDiagram
  participant U as Authenticated backend
  participant M as LLM
  participant T as Tool adapter
  participant G as Booking gateway
  U->>M: Tool schema (bookingId only)
  M->>T: Proposed bookingId
  U->>T: Trusted ToolContext (out of band)
  T->>G: Actor + bookingId
  G-->>T: Owner-scoped view or denial
  T-->>M: Minimal result
```

[SpringBookingTools.java](lab/src/main/java/bg/hristomanov/education/aisecurity/SpringBookingTools.java) uses Spring AI @Tool and ToolContext; contextFor maps a trusted post-authentication JwtAuthenticationToken to immutable actor. Actual JWT verification is external to this lab. Spring Security Resource Server must validate signature/issuer/audience/expiry and claims; consider method-level checks on service and repository tenant predicates. Only read and requestCancellation exposed; no approval tool. Do not configure default destructive tools. Apply the same rules to non-AI API and delegated worker. [Spring AI ToolContext API 2.0.1](https://docs.spring.io/spring-ai/docs/2.0.1/api/org/springframework/ai/chat/model/ToolContext.html), [Tool calling](https://docs.spring.io/spring-ai/reference/api/tools.html), [Spring Security](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html).

## Decision cards
Trusted context + owner-scoped service: mandatory for private tools. Don't propagate broad service credentials just because the user is logged in. Gain testable least privilege; cost explicit identity propagation, service policy, token lifecycle. Alternative: no agent writes, user uses standard API. Separate per-turn tools for least capability: useful for sensitive actions, less useful if all are truly public/read-only; cost dynamic discovery complexity.

## Evidence
[BookingGateway.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BookingGateway.java), [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java), [SpringBookingToolsTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SpringBookingToolsTest.java): missing context, spoofed context map, foreign owner, absent scope, no approval method. Tests call adapter directly and inspect annotations, not actual networked model or JWT decoder. [Secured MCP/OAuth2](../../spring/security/bootiful-security/OAUTH2-BFF-MCP.md).

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)


Native tool confirmation is separate from authorization/idempotency. Actual manager and existing transactional AA-08 recovery: [SA-HARNESS-13](../agentic-systems/spring-harness/13-DURABLE-CONFIRMATION.md).

[AGW-07](../agentic-systems/governed-workflows/07-DRIFT-GOVERNANCE.md): reviewed graph/source/skill digests do not grant capabilities. Preflight and runtime rechecks reject missing/revoked grants; source endpoint auth and in-flight egress remain separate obligations.

## AI-S37 — legacy API wrapping extension

[AA-18](../agentic-systems/18-CURATED-GRAPHQL-MCP.md): reviewed document and valid variable schema do not grant writes. MCP and in-process GATool have different security pipelines.

## AI-S40 — workload identity federation

[AIG-13](../agentic-systems/production-infrastructure/13.md): machine identity and provider permissions do not convey user's consent or object ownership.

## AI-S49 — shared responsibility and incident-derived controls

[AS-01](01-THREAT-MODELING.md) adds the historical community aws-mcp-server CVE-2025-5277 (<1.3.0) case: classic injection and overly broad tool authority remain ordinary application-security problems. Prefer narrow typed SDK functions, explicit operation/argument constraints, trusted actor/resource authorization, and independent effect receipts. ProcessBuilder's argv separation is not an authorization boundary; options, paths, executable identity and side effects still need validation. The new Java HTTP fixture admits only fixed route/method/epoch/digest values, no shell or process recipe. Existing [BBA-13](../agentic-development/build-the-builder/13.md) owns bounded fixed local process recipes; [AS-09](09-MCP-SECURITY.md) owns actual MCP composition.

### AI-S50 — Embedded enterprise execution

[AA-20](../agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — An actor's general rights do not authorize a different item in the current run; exact host-issued execution scope.

## AI-S51 — Agent-ready API contracts

[AA-21](../agentic-systems/21-AGENT-READY-API.md) — Semantic metadata and catalog inclusion never grant execution authority. The loopback facade tests exact actor/item before dispatch; unsafe arbitrary execution is excluded.

## AI-S52 — actual Spring MCP бизнес boundary

[Практическият secure document server](../agentic-systems/lab/modern-mcp/SECURE-SERVER.md) свързва реалния Spring JWT decoder от AI-S34 с annotated tool, immutable actor и минимална projection. Scope/owner и независими state/audit проверки допълват директните adapter tests, без външна услуга или реални данни.
