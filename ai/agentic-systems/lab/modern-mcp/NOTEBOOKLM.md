# NotebookLM — modern MCP recall

Use the six linked AA/AS chapters, source map and specification; avoid uploading implementation twice.

1. Why is "MCP 2.0" not a normative version string?
2. Contrast legacy STATELESS and MODERN on the wire.
3. Which metadata/header mismatches must fail before tool execution?
4. What do discover capabilities prove, and what do they not authorize?
5. Why does sharing transport not imply sharing private catalog cache?
6. Draw a two-instance explicit-handle flow and owner check.
7. Draw MRTR with keyed input and state, including decline.
8. What does HMAC prove? What needs separate binding/idempotency?
9. Compare MRTR continuation, Tasks and durable domain workflow.
10. Why is completed with isError different from failed?
11. Does a cancellation ack guarantee work stopped?
12. How are UI resources tied to tools? Why text fallback?
13. Describe sandbox source checks, CSP, bridge authorization and negative tests.
14. Compare pre-registration, CIMD and DCR.
15. Where are PRM, AS issuer, PKCE and resource verified?
16. Why is CIMD metadata fetching an SSRF boundary?
17. Why does exact issuer comparison matter even on error?
18. Explain full SKILL.md URI identity, manifest and frontmatter verification.
19. Distinguish SkillsJars artifact packaging from Skills wire transport.
20. Which tests are actual Java SDK/Spring/PG/Chromium, which are limited policy fixtures?
21. What changes would be required for Oracle, real AS and production scheduler?

## AI-S52 — активен преговор

22. Кога typed Java tool е по-прост от MCP server?
23. Каква е разликата между tool, resource и prompt и защо resource не е задължително статичен?
24. Какво доказва успешно извикване през Inspector и какво не доказва?
25. Защо description, schema, JWT и scope не отменят object-level authorization?
26. Как определяме actor без да приемаме identity от model arguments?
27. Какво доказват независимите преди/след проверки на document и audit?
28. Защо modern transport не осигурява durable business state, transaction или approval?
