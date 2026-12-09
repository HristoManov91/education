# Active recall

1. Why are long-lived shared keys difficult to govern?
2. Which risks remain with individually scoped API keys?
3. Distinguish workload identity, user authority and service-account permissions.
4. Why exchange an upstream identity token for a provider token?
5. Explain issuer, subject and audience.
6. Contrast signed JWT and proof of possession.
7. What is SPIFFE vs SPIRE?
8. Explain node and workload attestation.
9. Contrast JWT-SVID, X.509-SVID and optional WIT-SVID.
10. Why is a workload socket a sensitive boundary?
11. Compare Kubernetes projected token and SPIRE.
12. Why does a projected token file need rereading?
13. Contrast RFC 7523 grant, client authentication assertion, RFC 8693 and client_credentials.
14. Which JSON fields differ between Anthropic and OpenAI?
15. How does a provider mapping constrain access?
16. Why can a valid identity token be rejected by a model API?
17. Why use expiry safety margin and request-start lifetime?
18. How does single-flight prevent 100 refresh calls?
19. Which fields define a cache boundary?
20. What happens when JWKS rotates, then an old key disappears?
21. Why not refresh keys on every arbitrary kid?
22. What does mapping revocation mean for issued bearer tokens?
23. How do you handle provider timeout without stale credentials?
24. Which audit fields are safe, and what must never be logged?
25. What does each local lab prove, and what remains manual?

Manual exercise: draw a real migration for a Spring reporting workload in two environments. Write exact trust rules, test failure and rollback, demonstrate that no static key remains in runtime config or model context.
