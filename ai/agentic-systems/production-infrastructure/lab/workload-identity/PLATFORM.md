# Platform runbook — local evidence and manual integrations

## CI probes

The dedicated workflow uses a fresh named kind cluster (not the existing CNI test cluster) and a projected service account token with audience `llm-federation.example.test`. No default API token mount. TokenReview is issued by the disposable cluster admin harness, not by the workload; the harness verifies authenticated subject and audience, and denies a mismatched audience. This demonstrates actual Kubernetes issuance/binding, not provider JWT verification or actual rotation timing.

SPIRE separate Linux probe uses released v1.16.0 binary, verified archive SHA-256, local server/agent with temporary data and Unix sockets, one-time join token and trusted bootstrap bundle. Unix UID registration is only a disposable-runner example, not secure workload isolation for multiple applications running under that UID. JWT-SVID fetch/validate uses actual Workload API. No real cloud, OIDC discovery provider, or Kubernetes attestation. Do not run these probes on a production host/cluster. Temporary processes and resources are removed, no raw JWT/join token in CI artifacts.

## Manual follow-up: Kubernetes SPIRE and Quarkus

Use [SPIRE installation docs](https://spiffe.io/docs/latest/deploying/installing/), configure production node attestation (e.g. Kubernetes PSAT), exact workload registration selectors, CSI/Workload API socket permissions and [OIDC discovery provider](https://github.com/spiffe/spire/tree/v1.16.0/support/oidc-discovery-provider). Verify trust bundle and external discovery path without exposing admin socket; design sidecar writes with atomic replacement, restrictive permissions and refresh on expiry. Test independently that another workload cannot fetch the same SVID. The speaker used OpenShift Zero Trust Workload Identity Manager; the standalone probe is a different deployment.

The [Quarkiverse workload-model-auth-provider docs](https://docs.quarkiverse.io/quarkus-langchain4j/dev/security.html) give dependency io.quarkiverse.langchain4j:quarkus-langchain4j-workload-model-auth-provider (example 1.15.0) and these configuration keys:

```properties
quarkus.langchain4j.workload-model-auth-provider.token-path=/var/run/secrets/tokens/spiffe-jwt-svid
quarkus.oidc-client.client-id=none
quarkus.oidc-client.token-path=https://api.anthropic.com/v1/oauth/token
quarkus.oidc-client.grant.type=jwt
quarkus.oidc-client.grant-options.jwt.federation_rule_id=${ANTHROPIC_FEDERATION_RULE_ID}
quarkus.oidc-client.grant-options.jwt.organization_id=${ANTHROPIC_ORGANIZATION_ID}
quarkus.oidc-client.grant-options.jwt.service_account_id=${ANTHROPIC_SERVICE_ACCOUNT_ID}
```

This is the documented Anthropic configuration, not an executed application. For an isolated follow-up substitute a local endpoint and actual test identity, verify the runtime's grant encoding, capture only redacted metadata, rotate the file, check renewal and denial. Do not assume form encoding and JSON interchangeable. For OpenAI use exchange grant and provider-specific parameters/endpoint; confirm the runtime actually sends supported JSON. Provider console setup and actual model calls are not part of CI. Never use real credentials in examples.
