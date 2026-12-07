# AS-14 · MCP OAuth client identity — CIMD and resource binding

P1 · **NEW SEC-CIMD**. AI-S34 ~20:30–31:45. Start with [AS-09](09-MCP-SECURITY.md) and [OAuth2/BFF/MCP](../../spring/security/bootiful-security/OAUTH2-BFF-MCP.md). The talk's CIMD experiment did not complete as a successful live CIMD flow; DCR was used for part of the demo. This lesson separates normative behavior from the demo. [Evidence map](../agentic-systems/lab/modern-mcp/SOURCES-AND-EVIDENCE.md).

```mermaid
sequenceDiagram
    participant C as OAuth client
    participant R as MCP resource server
    participant A as Authorization server
    participant M as Client metadata HTTPS URL
    C->>R: MCP without access token
    R-->>C: 401 + protected resource metadata
    C->>A: Discover trusted AS metadata
    C->>A: Authorization request + client_id URL + PKCE + resource
    A->>M: Validate/fetch client metadata safely
    A-->>C: Code + state + issuer
    C->>A: Code + verifier + resource
    A-->>C: Audience-bound token
    C->>R: Bearer token
    R->>R: Verify signature, issuer, expiry, audience, scope and domain grant
```

## Distinguish registration from authorization

Pre-registration remains supported. Modern MCP recommends CIMD, a client_id HTTPS URL serving client metadata; DCR is deprecated but still permitted where supported. Follow AS advertised capability and pre-registration configuration rather than probing arbitrary origins. CIMD identifies client metadata, not the authenticated user and not a grant. The MCP revision references a draft; [IETF draft -03](https://datatracker.ietf.org/doc/html/draft-ietf-oauth-client-id-metadata-document-03) is a later draft checked 2026-12-07, not a finalized RFC. Compare the normative version before adopting a later change.

| Layer | Validation |
| --- | --- |
| Resource discovery | [RFC 9728](https://www.rfc-editor.org/rfc/rfc9728); resource identity, supported AS, trusted endpoint |
| AS metadata | [RFC 8414](https://www.rfc-editor.org/rfc/rfc8414) or OIDC discovery; exact issuer binding |
| Client metadata | exact client_id document URL; approved HTTPS fetch; no redirect confusion; exact redirect_uri registration |
| Authorization response | [RFC 9207](https://www.rfc-editor.org/rfc/rfc9207); compare issuer exactly when provided; require when AS advertises support; state |
| Code exchange | PKCE S256, one-use code and [RFC 8707](https://www.rfc-editor.org/rfc/rfc8707) resource binding |
| Resource server | validated access token issuer/signature/expiry/audience/scope plus application authorization |

Fetching client-supplied URLs creates SSRF risk. Prevent private/link-local/loopback targets, redirects to untrusted origins, DNS rebinding and oversized metadata; pin resolution through the actual connection and enforce egress policy. Never confuse allowed loopback redirect_uri for a native client with permission to fetch metadata from loopback. Keep tokens out of logs/model context. Validate error response issuer before trusting it. A correct token does not authorize every tenant object.

**Evidence:** [SpringMigrationTest](../agentic-systems/lab/modern-mcp/src/test/java/edu/mcp/SpringMigrationTest.java) runs real Spring Security JWT decoder and actual HTTP resource-server checks using locally generated signed tokens; PRM and challenge are fixture endpoints. [CIMD policy tests](../agentic-systems/lab/modern-mcp/test_cimd_policy.py) exercise registration choice, metadata identity/redirect/IP checks, issuer/state/PKCE/resource and replay. No full AS, live DNS/TLS/SSRF fetch, real CIMD client registration or third-party login is executed. See [dated authorization spec](https://modelcontextprotocol.io/specification/2026-07-28/basic/authorization). Real AS and fetcher integration remain manual follow-up with approved isolated infrastructure.
