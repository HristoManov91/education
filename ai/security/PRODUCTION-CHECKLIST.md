# Production release checklist — AI Security

This is a review worksheet, not an attestation; record owner, date, evidence link and residual risk for each applicable check. Mark N/A with rationale, never by assuming the model is safe.

- [ ] Threat model assets, boundaries, identity, goals, data classification and plausible failure modes.
- [ ] Credentials/PII minimized and excluded from prompt, logs/traces; retention/deletion and provider data handling verified.
- [ ] No model-supplied principal/tenant/scope; downstream identity validated; object authorization and business constraints tested.
- [ ] Tool catalog allowlisted by task, version/definition changes reviewed, least privilege and no broad shell/SQL/HTTP tool.
- [ ] Sensitive effects require explicit action-specific authenticated consent, expiry, replay protection, current-state and permissions recheck; transaction/idempotency tested.
- [ ] Memory access controls, integrity and freshness, key management, incident/quarantine policy; signed content still untrusted.
- [ ] Ingestion validates source/version/path/type/size/ACL, quarantine and timeout; scoped retrieval, revocation and cache isolation verified.
- [ ] Output strict schema/domain checks where relevant, renderer/egress/SSRF tests, destination authorization and data-flow composition.
- [ ] Guardrails calibrated per supported language and risk; false negatives, false positives and outages documented.
- [ ] Remote MCP issuer/audience/scopes/consent/session controls; no token passthrough; local server constrained.
- [ ] Skills/agent code provenance, pin/review, sandbox filesystem/network/identity, independent CI/SAST/SCA/secret scanning.
- [ ] Agent loops bounded by calls/time/tokens/cost, cancellation/stop and failure isolation; audit metadata and incident response tested.
- [ ] Negative and positive deterministic tests; owned sandbox live eval where applicable; hard gate on unauthorized effects.
- [ ] Re-review model, prompt, tool, policy, dependency and corpus changes; document accepted residual risk and accountable reviewer.

See [AS-13](13-OWASP-PRODUCTION.md) for 2026 risk mapping. Offline booking lab covers selected policy invariants only. Required live/runtime/deployment evidence is explicitly separate.
