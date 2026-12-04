# SA-HARNESS · Source map and evidence

Дата на проверка: 2026-12-04. Основен материал: [Christian Tzolov, Agent Loops, Decoded](https://www.youtube.com/watch?v=Q91obeWeWNQ), предоставен English auto-generated SRT (00:00–02:41:59), [68 original slides](https://speakerdeck.com/tzolov/agentic-engineering-and-tooling-agentic-engineering-and-tooling-deep-dive-180min-216-agent-loops-decoded-fundamentals-to-agentic-patterns-in-spring-ai). Автоматичният transcript съдържа неточни имена; API spelling и version boundary сверени с upstream source/docs. [Original demo repo](https://github.com/tzolov/voxxeddays2026-demo) е посочено в слайдовете; direct fetch README/POM unsuccessful. Не сме изпълнявали оригиналния workshop. Новите fixtures са наши, не копие на demo.

| Time (approx.) | Lecture subject | Our study |
| --- | --- | --- |
| 00:00–16:12 | Four primitives, context, ChatClient, structured output | 01–02 |
| 00:17–25 | session history, active context, compaction | 03; 2.1 GA follow-up |
| 27:33–28:40 | recursive advisor chain | 02 |
| 28:50–58 | naive/modular RAG, filters, decision rerank | 04 |
| 01:02–01:18 | guardrails, schema, tool loops | 01, 05 |
| 01:18:44–01:28 | tool search/disclosure | 06 |
| 01:28–01:33 | composition, argument augmentation | 08 |
| 01:33:34–01:46:39 | evaluator optimizer, decision judge | 07 |
| 01:48–02:04 | skills, packaged skills | 09 |
| 02:05–02:14 | todo, ask user | 10 |
| 02:15:56–02:26 | subagents | 11 |
| 02:26–02:34 | memory and AutoDream | 12 |
| 02:34–02:41:59 | MCP, A2A, ACP, planned releases | 14 |

**Post-lecture additions, not October demo claims:** [Spring AI GA announcement (20.11.2026)](https://spring.io/blog/2026/11/20/spring-ai-2-1-0-GA-available-now/), [CVE-2026-59417](https://spring.io/security/cve-2026-59417/), [ChatMemory migration (30.11.2026)](https://spring.io/blog/2026/11/30/spring-ai-chat-memory-to-session-api/), [Agent announcement (03.12.2026)](https://spring.io/blog/2026/12/03/spring-ai-agent-announcement/).

Pinned API references: [Spring AI v2.1.0 source](https://github.com/spring-projects/spring-ai/tree/v2.1.0), [community v0.14.0](https://github.com/spring-ai-community/spring-ai-agent-utils/tree/v0.14.0), [experimental Agent v0.8.0](https://github.com/spring-projects-experimental/spring-ai-agent/tree/v0.8.0). Specific official references in each chapter. Community artifact resolution and preview reproducibility are CI obligations, not inferred from a tag alone.

Use [index](README.md) to trace test method → suite → named CI gate. Actual proof is successful GitHub Actions for the exact revision; tests were authored against tagged API, not run in the lecture. No unmeasured token savings, no production security certification.
