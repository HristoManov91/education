# AS-SBX-02 · Host credential broker & secret isolation

P1 · [Jean-Laurent de Morlhon — A Fleet of AI Agents, Each in Its Own Sandbox](https://www.youtube.com/watch?v=mnoUXIT4nMY), 05:45–07:10. Author describes placeholder API key in guest, actual credential stored on host, host-side network proxy injects real value on approved outbound request. This is different from Docker build secrets, environment variables, or mounting SSH credentials into workspace.

```mermaid
flowchart LR
  A[Untrusted sandbox proposal] --> B[Trusted session and exact route policy]
  B --> C[Atomic call reservation]
  C --> D[Host secret lookup]
  D --> E[Trusted transport with injected header]
  E --> F[Sanitized bounded result]
  B --> G[Deny without lookup]
```

Bad: agent gets broad PAT in env; network allowlist alone does not remove delete permission. Good: host binds task/session to least-privilege credential and approved repo/tool/method/path, short expiration, budget and revocation. No caller-chosen secret/header, no redirection with injected token. Validate request body, recipient/data flow, DNS and resolved IP, TLS certificate/SNI and egress; normalize and enforce final destination, disable redirect forwarding or reauthorize each hop. Credentials must not enter exceptions, telemetry, cached context, artifacts or response echo. Hidden value does not prevent misuse of granted operation; authorization at actual service is still required.

[CredentialBroker](../lab/src/main/java/bg/hristomanov/education/aisecurity/sandbox/CredentialBroker.java) uses actual JDK HttpRequest with fake transport and fake secret, .invalid destinations, no sockets. Host reserves before lookup; outcome only status. No refund on unknown result, no secret-bearing cause returned. Revocation prevents new admission; already-reserved work requires explicit cancellation/reconciliation. Call count differs from monetary budget; [AE-SCALE budget](../../decision-engineering/scale/05-BUDGET-ENFORCEMENT.md) remains canonical for spend.

### Проверима операция преди dispatch

Проверката и декрементът са под един monitor. Извикването на trusted transport е след admission; този код не отменя вече резервирана заявка.

<!-- education-snippet: ../lab/src/main/java/bg/hristomanov/education/aisecurity/sandbox/CredentialBroker.java#broker-admission -->
```java
private synchronized Grant reserve(Session session, Route route) {
    Grant grant = grants.get(session.id());
    if (grant == null || revoked.contains(session.id()) || !grant.task().equals(session.task())
            || !clock.instant().isBefore(grant.expiresAt()) || !grant.routes().contains(route)
            || remaining.get(session.id()) == 0) {
        throw new SecurityException("Capability denied");
    }
    remaining.compute(session.id(), (id, count) -> count - 1);
    return grant;
}
```

[11 tests](../lab/src/test/java/bg/hristomanov/education/aisecurity/sandbox/CredentialBrokerTest.java) check positive injection inside trusted transport, route/role/task denial, canonical URI, expiry, revocation, budget, concurrency and sanitized failure. Untrusted body bounded but no service schema/field authorization, TLS proxy or cryptographic session auth. Production must implement trusted bindings and external runtime enforcement. [Contract SBX-01–05](SPECIFICATION.md).

Decision: useful when autonomous calls need credential, not for tasks that can use public read-only data. Gain secret exposure reduction; cost proxy trust/latency/rotation/audit; simpler dedicated short-lived scoped token for trusted runner when appropriate. [Docker credential bindings](https://docs.docker.com/ai/sandboxes/configuration/credentials/), [MCP security](../09-MCP-SECURITY.md).

## AI-S40 — workload identity federation

[AIG-14](../../agentic-systems/production-infrastructure/14.md) adds dynamically exchanged workload access credentials and cache binding. Hidden tokens are not tool authorization.

## AI-S41 — residual boundary controls

[AIG-13/14](../../agentic-systems/production-infrastructure/13.md) provides actual local federation and temporary credential lifecycle. [AS-SBX-09](09-RESIDUAL-ATTACK-PATHS.md) adds exact route and redirect evidence; secrets outside worker do not authorize all operations.
