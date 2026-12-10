# AI-S46 — active recall

1. Why start with a reproducible symptom and hypothesis?
2. What is runtime evidence, and what can source inspection not prove?
3. Explain JPDA, JVM TI, JDWP and JDI.
4. Distinguish JDI from DAP, MCP and ACP.
5. Why does a debugger change timing?
6. How do BigDecimal equals, hashCode and compareTo differ?
7. Why is normalization policy domain-specific?
8. Which local metadata is required for our line breakpoint?
9. Why is the observed scale field version-specific?
10. Why is a StackFrame only valid while suspended?
11. Compare SUSPEND_NONE, SUSPEND_EVENT_THREAD and SUSPEND_ALL.
12. Why can't our non-suspending events inspect arbitrary locals?
13. What makes expression evaluation potentially side-effecting?
14. How can reflection and dynamic proxies hide invocation from source search?
15. How does the actual separate JAR negative control strengthen evidence?
16. Why does our dependent breakpoint use a thread filter and one-shot count?
17. Why is thread identity insufficient for general async request correlation?
18. Why is synchronizedList.contains followed by add not atomic?
19. How does the barrier remove dependence on scheduling luck?
20. Why might an atomic set not preserve a broader business invariant?
21. What do separate no-debug regressions prove?
22. Why must a missing debug symbol be treated as unknown?
23. What does bounded event/timeout cleanup protect?
24. Why is the debugger's skill/router not an authorization boundary?
25. What remains manual and what would be required to investigate a real service safely?

Predict the actual outputs, run the lab, inspect the named receipts and explain the allowed evidence versus unproven hypotheses. Use the existing JFR, tracing and transactional test materials for production problems.
