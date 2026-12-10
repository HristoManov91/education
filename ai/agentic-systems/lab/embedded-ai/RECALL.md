# Active recall — AA-20

Answer before reading the lesson; run the corresponding contracts afterward.

1. Who owns an enterprise workflow and why?
2. Which parts should remain deterministic?
3. Explain proposal vs verified fact vs published effect.
4. Why is schema-valid JSON insufficient?
5. Why can RBAC allow an item that execution scope forbids?
6. Who issues a scope? Can the model choose actor or tenant?
7. Does revocation undo prior reads or cascade to independent grants?
8. How does artifact reference handoff avoid the telephone game?
9. What does digest verify, and what does it not verify?
10. What makes a verified result stale?
11. Distinguish RPM, TPM, concurrency, queue and money budget.
12. Why reserve the first three atomically?
13. Why not hold a lock while awaiting a remote response?
14. What happens when queue capacity is exhausted?
15. What is head-of-line blocking and why FIFO is not tenant fairness?
16. What changes when a request is cancelled before dispatch?
17. Why does caller timeout not prove remote cancellation?
18. When can an unknown hold be settled?
19. How does actual usage greater than estimate affect admission?
20. Why is the lab's 60s window not a provider rate limiter?
21. What error permits a bounded retry and why does retry need admission?
22. Why must known-invalid input never go to fallback?
23. Why check task-specific quality before price?
24. When is novel input sent for human review?
25. Why is ScopedValue not authorization? What is its Java version?
26. Why avoid a DB transaction across inference?
27. How would a PostgreSQL/Oracle implementation differ?
28. What do the Nucleo smoke tests actually prove, and what do they not?
