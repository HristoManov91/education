# AA-13 · Multi Round-Trip Requests (MRTR)

P1 · **NEW TOOLS-MRTR**. AI-S34 ~10:00–14:25. Prerequisites: [AA-12](12-MCP-MODERN.md), [trusted approval](../security/07-GUARDRAILS-APPROVAL.md). See the [dated spec](https://modelcontextprotocol.io/specification/2026-07-28) and [SDK source](https://github.com/modelcontextprotocol/java-sdk/tree/v2.2.0). The speaker demonstrates a booking scenario; our fixture only produces a synthetic quote.

```mermaid
sequenceDiagram
    participant H as Host/client
    participant A as Server A
    participant U as User
    participant B as Server B
    H->>A: tools/call + capabilities + arguments
    A-->>H: input_required + inputRequests + requestState
    H->>U: Present exact requested input
    U-->>H: accept / decline / cancel
    H->>B: Same call arguments + state + keyed inputResponses
    B->>B: Verify integrity, expiry, actor, args, current grant
    B-->>H: complete or next input_required
```

MRTR is a protocol continuation, not a held HTTP request, DB transaction or business workflow. Input request keys correlate responses; only declare supported client capabilities. Input can be declined or cancelled. Bound the total rounds and wall-clock budget. Re-present actual requested form and validate typed response; never let a model fabricate consent.

## What a signed state proves

The Java SDK HmacRequestStateCodec can bind state to expiry, principal, method and primitive. Shared signing key permits cross-instance resume. It provides integrity, not encryption, and does not alone enforce exact application argument binding, one-use approval, tenant grants or idempotent effects. Keep signing keys outside code; rotate with bounded overlap. Bind normalized immutable proposal to state; verify full intent on retry. Do not put secrets in readable state. Recheck authorization and persist any business-effect receipt separately.

| Failure | Expected boundary |
| --- | --- |
| Forged or expired state | rejected |
| Alice state used by Bob | rejected |
| Changed destination/amount | rejected despite otherwise valid MAC |
| No form capability | no implicit fabricated answer |
| User declines | no effect |
| Same valid response retried | no duplicate effect |

[ModernFixture](lab/modern-mcp/src/test/java/edu/mcp/ModernFixture.java) uses two independently constructed SDK servers, shared fixture HMAC key and an injected clock. [ModernMcpTest](lab/modern-mcp/src/test/java/edu/mcp/ModernMcpTest.java) tests raw HTTP retry and SDK automatic elicitation. The shared in-memory receipt set is only a local proof, not crash-safe business state. For durable transactional approval reuse [AA-08](08-DURABLE-WORKFLOWS.md) and [SA-HARNESS-13](spring-harness/13-DURABLE-CONFIRMATION.md). MRTR itself does not need Tasks; see [AA-15](15-MCP-TASKS.md) for deferred processing.
