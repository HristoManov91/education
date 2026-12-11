# AA-21 — Active recall

1. Why did the Java-version demo fail despite a correct endpoint call?
2. What is the semantic gap?
3. Explain dependencies, reversibility, blast radius, completion.
4. Why classify per capability, not whole API?
5. When would Wrap be sufficient?
6. When does Reshape beat many atomic tools?
7. When is Redesign needed? When exclude completely?
8. Distinguish dynamic discovery, typed read plan and Code Mode.
9. Why is lower schema token overhead not total cost reduction?
10. Why is visibility not authorization?
11. Which observations must precede diagnostic fan-out?
12. What is the difference between partial, inconsistent and unhealthy?
13. Why can a revision match not prove a distributed atomic snapshot?
14. What happens when root, leaf, malformed body or timeout fails?
15. Why is unlink not destroy?
16. Which exact fields bind a destructive plan?
17. Why require an independent reviewer, not model consent?
18. Why is SHA-256 not a signature or backup proof?
19. How does parent-row lock protect against participating child writers?
20. Why does locking existing child rows not prevent future insertions?
21. What happens if attach wins before execute? Reverse?
22. Why does remove/re-add same dependency still invalidate a plan?
23. What does the unique receipt prove, and what does it not prove externally?
24. Why is a local DB transaction unable to undo a remote destructive call?
25. What does HTTP 202 mean?
26. Why does worker-reported done become VERIFYING rather than SUCCEEDED?
27. How do exact idempotency replay and unknown hold differ?
28. What changes if actual runtime or desired revision drift?
29. What is independent behavioral evaluation vs scripted trajectory?
30. Why are MCP annotations not a security control?
31. How would a PostgreSQL parent-lock/receipt test be ported to Oracle?
32. What exactly is automated in the reShapr example, and what remains manual?

Practice: select a real backend capability (no production data), fill the semantic contract, decide wrap/reshape/redesign/exclude, draw actual dependency and completion lifecycle; specify positive, negative, concurrent and stale evidence before implementation.
