# NotebookLM — production agents active recall

Read 12 chapters, specification, source map and tests. Explain in Bulgarian with Java/Kubernetes examples; identify which evidence is real and which is manual or synthetic.

1. Draw control plane, data plane, runtime and trust boundaries. Why does prompt policy not enforce access?
2. Compare LLM, MCP, A2A and inference gateways. What does GPU/KV-cache routing add?
3. Explain 25 vs 2 calls on 24 PRs; why aren't bytes equal to tokens? What must a benchmark control?
4. Why authorize each item in a batch and every tool call, not just tool listing?
5. Route confidential data: trusted classification, allowed region, unknown and fallback.
6. How do distributed budgets differ from one synchronized Java object?
7. Contrast kagent 0.x and v1alpha3 Agent/Template/Harness; what is pinned per session?
8. Registry: digest, signature, approved revision, revocation and protected GitOps.
9. SPIFFE ID, SVID, SPIRE attestation, workload vs user identity; URI SAN check.
10. Explain RFC 8693 subject/actor, act/may_act, scopes, audience and expiry; nested actor history.
11. Run L4 positive/negative control and L7 HTTP/MCP check. Why need Calico? What is port-forward not proving?
12. Draw lease/suspend/restore/fence. Why is timeout not proof of cleanup?
13. What can be in a snapshot? How do you protect credentials and external effects?
14. Which attributes belong in traces vs protected audit? How do we avoid secret leakage?
15. Contrast PostgreSQL and Oracle when storing budgets/leases/outbox; what has actually been tested?
16. Design release checklist including owner, revocation, rollback and opt-in version-specific integrations.
