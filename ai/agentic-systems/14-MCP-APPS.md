# AA-14 · MCP Apps — UI resources and host boundary

P2 · **NEW TOOLS-MCP-APPS**. AI-S34 ~31:45–37:00. [MCP Apps extension](https://apps.extensions.modelcontextprotocol.io/api/documents/overview.html). The talk shows an interactive EC2-oriented example; no real cloud action is needed to study it.

A server can associate a tool with an interactive resource using tool metadata `_meta.ui.resourceUri`, normally a ui:// URI. The client must support the UI extension and safely retrieve the resource via resources/read. HTML with MIME type text/html;profile=mcp-app is not an instruction to render trusted first-party content. Return a meaningful ordinary tool result for hosts without Apps support. A model-visible result and host-rendered interface are separate surfaces.

```mermaid
flowchart LR
    S[Tool / UI resource] --> H[Host policy]
    H --> I[Sandboxed iframe]
    I --> B[Validated bridge]
    B --> H
    H --> A[Authorized tool call]
    S --> T[Text fallback]
```

The host controls sandbox privileges, CSP, UI initialization/bridge and capability grants; untrusted HTML must not gain same-origin access, ambient secrets or arbitrary network. Validate messages against their expected source, bridge contract and correlation ID. Treat payloads as untrusted even after checking frame identity. An origin of null from a sandboxed frame is not an identity by itself. A tool call from UI must still pass the ordinary authenticated actor, resource scope and approval checks. No application-level side effect solely because a button exists.

**Evidence:** the real Java SDK serves a synthetic report resource and matching tool metadata/text result. [report.html](lab/modern-mcp/src/test/resources/report.html) and [browser_check.py](lab/modern-mcp/browser_check.py) form a limited local bridge with actual Chromium: sort rows, allow a report request, deny a non-granted tool, reject a parent-window spoof, prevent parent DOM access and external connect. This is not a complete MCP Apps initialization protocol, official host SDK, browser escape audit or ChatGPT/Claude compatibility test. Extension lifecycle details remain source study. See [AS-06](../security/06-STRUCTURED-OUTPUT.md) and [AS-09](../security/09-MCP-SECURITY.md) for independent host/tool security.

## AI-S43 — extension lifecycle

[BBA-16](../agentic-development/build-the-builder/16.md) adds a separate long-lived local sidecar and session-bound panel. It is not MCP Apps extension conformance or ACP, and no UI message is an authority grant.
