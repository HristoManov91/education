# Keyless migration worksheet (manual)

1. Inventory workloads, provider/project/workspace, key owners, permitted endpoints, consumers, rotation and exposure. Do not paste credentials into this worksheet.
2. Select platform issuer and exact subject/audience. Create least-privilege provider account and unique trust rule; independent owner approval.
3. Validate issuer discovery/JWKS reachability, key rotation overlap, TLS and egress. For private issuers use supported configured JWKS method, never open admin endpoints.
4. On disposable test account verify correct workload, wrong subject, wrong audience, expired/rotated token, revoked mapping and denied endpoint. No paid requests by default.
5. Introduce bound credential source and cache; run concurrent refresh, timeout, malformed response and log-redaction tests. Separate workload authority from user consent and business rights.
6. Canary and monitor sanitized exchange/401/403/429 counts, issuance latency, effect and cost. Decide fail-closed vs explicitly approved still-valid grace; no silent key fallback.
7. Revoke old keys after observed cutover, check secret scans and old deployments. Test rollback to an approved scoped credential only if explicitly authorized; no reintroducing forgotten keys.
8. Record exact deployment/config revision, tested evidence, incident owner, issuer/rotation/revocation procedure and remaining provider limitations. Human approval required.
