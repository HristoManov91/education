# SA-HARNESS · NotebookLM study guide

Import [README](README.md), [canonical contracts](SPECIFICATION.md), all linked 00–14 chapters, [source map](SOURCES-AND-EVIDENCE.md), and referenced test files. Use the original video/transcript separately when available. Create Bulgarian audio study guide for senior Java/Spring backend developer; keep API identifiers and versions exact. Separate lecture facts, December 2026 updates, executed evidence and manual topics. No external API key needed for our labs.

## 30 self-check questions

1. Какво е agent harness, различно от самия ChatModel?
2. Какво управлява ChatClient?
3. Какво доказва JSON schema и какво не доказва?
4. Защо marked refusal не е retryable parse error?
5. Какво означава advisor order и обратен response ред?
6. Какво копира chain.copy(this)?
7. Колко model calls да очакваме при вложени loops 2×3?
8. Защо max per loop не е глобален cost limit?
9. Каква е разликата между Session event log и active view?
10. Защо compaction не трябва да разделя tool call/result?
11. Какво доказват stale append и exact replay tests?
12. Какво е необходимо за реален Oracle JDBC session dialect?
13. Каква е разликата между query rewrite, retrieval, filter и rerank?
14. Защо similarity не е answer evidence?
15. Как се различават refusal, unknown, score 0?
16. Какво точно прави failClosed при unavailable injection screen?
17. Кой изпълнява tool и кой само предлага call?
18. Защо call ID трябва да се запази?
19. Как работи progressive tool disclosure?
20. Кога DecisionToolIndex трябва да abstain-не?
21. Защо evaluator acceptance не е independent business oracle?
22. Каква диагностична информация добавя augmented callback?
23. Защо note не доказва действителен reasoning?
24. Как Skill се различава от MCP tool?
25. Защо TodoWrite.completed не доказва изпълнение?
26. Как да защитим AskUserQuestion от forged answer?
27. Как parent делегира minimal context на child?
28. Как long-term memory се различава от compaction и cache?
29. Как framework confirmation + durable inbox/outbox предотвратяват двойния ефект?
30. Как MCP, A2A, ACP и preview typed graphs се различават?

Exercise: run fixtures, deliberately introduce a bounded-contract violation and observe failure, restore correct code. Summarize one real CI trace. Explain why manual topics must not be reported as passed tests.
