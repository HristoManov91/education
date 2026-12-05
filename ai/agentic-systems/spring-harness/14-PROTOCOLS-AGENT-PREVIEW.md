# SA-HARNESS-14 · MCP, A2A, ACP и Spring AI Agent preview

**Лекция 02:34–02:41:59; GA/announcement follow-up.** Три различни integration boundaries:

| Protocol | Responsibility |
| --- | --- |
| MCP (Model Context Protocol) | Tool/resource/prompt interoperability; sampling като отделна capability |
| A2A (Agent2Agent) | Remote agent task lifecycle, messages, artifacts |
| ACP (Agent Client Protocol) | IDE/client ↔ coding/interactive agent interface |

Не са взаимозаменяеми и не дават автоматично authentication, authorization, tenant scope или budget. Spring AI 2.1 поддържа и legacy, и modern MCP (2026-07-28; stateless protocol core, application state остава необходим). Прегледай protocol negotiation/capability exposure за конкретната version и transport; не пренасяй стари session assumptions. Виж [AA-10](../10-MCP-A2A.md) и [MCP security](../../security/09-MCP-SECURITY.md).

На 03.12.2026 е обявен Spring AI Agent като отделен experimental project; pinned artifact 0.8.0. [Preview tests](preview-lab/src/test/java/bg/hristomanov/education/harness/preview/AgentPreviewTest.java) изпълняват реален ChatClientAgent със scripted ChatModel и типизиран GraphAgent: parse cents → two-item total; не стартираме provider или remote endpoint. Graph/checkpoints, durability, A2A interoperability са capabilities на проекта, но тук не доказваме checkpoint persistence, streaming или actual A2A/MCP/ACP transport. API може да се промени; не upgrade-ваме автоматично root reactor. Използвай stable production contracts от core и AA-08 независимо от preview.

[Spring AI Agent announcement](https://spring.io/blog/2026/12/03/spring-ai-agent-announcement/), [v0.8.0 source](https://github.com/spring-projects-experimental/spring-ai-agent/tree/v0.8.0), [MCP revision](https://modelcontextprotocol.io/specification/2026-07-28), [A2A 1.0](https://a2a-protocol.org/v1.0.0/specification/), [ACP](https://agentclientprotocol.com/).

[BBA-01–12 ACP extension](../../agentic-development/build-the-builder/README.md): actual ACP v1 STDIO Java SDK, separate raw-wire tests, Koog and source-guided Kotlin SDK/TCK. ACP v2 not implemented.
