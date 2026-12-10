# AS-SBX-05 · MCP gateway & fine-grained capability enforcement

P1 · [Jean-Laurent de Morlhon — A Fleet of AI Agents, Each in Its Own Sandbox](https://www.youtube.com/watch?v=mnoUXIT4nMY), 12:40–13:40. Lекторът описва gateway, който управлява не само MCP servers, а конкретни read/write services. Our fixture maps role/session to exact route with trusted repository identity.

| Capability (fictional education repo) | Planner | Implementer | Reviewer |
| --- | --- | --- | --- |
| Read issues | allow | allow | allow |
| Create issue | allow | deny | deny |
| Create PR | deny | allow | deny |
| Merge/delete repository | deny | deny | deny |

Production also needs read-only CI route, object scope, owner approval, payload schema, data-flow checks, provider identity and service-side least privilege. [CredentialBrokerTest](../lab/src/test/java/bg/hristomanov/education/aisecurity/sandbox/CredentialBrokerTest.java) proves this narrow role fixture, no real MCP server/remote GitHub mutation. Existing [AS-09](../09-MCP-SECURITY.md) covers toxic flows and OAuth.

Docker docs 2026-12-04: gateway on host, local stdio server may run on host (or host Docker), not inside guest; approve host commands independently. Static mode can expose fixed servers or none; dynamic mode has discovery/add/config tools. Govern meta-tools as well as application tools. Organization MCP policies apply to gateway path, not direct connections made by sandbox clients; pair with egress control to prevent bypass. Admin/plan-dependent capabilities, not assumed free entitlement. Grant only exact tool plus actual arguments/recipient/service scopes; stale catalog or altered definition requires re-review. No external credential injection to arbitrary domains.

Decision: centralized gateway when many agents use common approved services; don't build mesh for simple read-only tool. Gain policy/audit and credential separation; cost critical trusted component, availability and granular governance. Alternative direct approved narrow service in independent runner. [MCP gateway](https://docs.docker.com/ai/sandboxes/mcp-gateway/), [organization MCP policy](https://docs.docker.com/ai/governance/organization/policies/mcp/).

## AI-S47 — toxic-flow and curated skill admission

[AS-09](../09-MCP-SECURITY.md) now adds actual modern MCP SDK loopback dispatch and server-side counters for exact origin/tool identity, reviewed definition drift, cumulative provenance and refused cross-server effects. No direct endpoint available to an untrusted agent in this fixture; external egress remains mandatory.
