# AI-S13 · Sources and evidence

[Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8): supplied English auto-generated SRT 00:00:01–51:35, reviewed 2026-12-04. Timestamps approximate. We preserve source claims as talk observations, not independently replicated experiments.

| Range | Lecture material / our extension |
| --- | --- |
| 00:50–07:00 | AI service, workflows, supervisor, context skills → AA-01/02/03 |
| 07:00–14:50 | pluggable planner, supplier, goal graph, composition → AA-03/04 |
| 15:00–20:35 | additional patterns, blackboard case → AA-04/05 |
| 20:35–31:55 | voting, review loop, topology/trace, adaptive supplier 7.8/8.5 → AA-05/06/09 |
| 31:55–37:35 | Decision Models and multi-intent routing → AA-07 |
| 37:35–43:58 | Quarkus enterprise fault tolerance, observability, guardrails, Flow persistence → AA-08/09 |
| 43:58–51:35 | MCP July revision, A2A tenant, non-AI agents, workshop → AA-10/11 |

Official checked sources:
- [LangChain4j agentic tutorial](https://docs.langchain4j.dev/tutorials/agents/), [Decision Models](https://docs.langchain4j.dev/tutorials/decision-models/): experimental; docs may describe later capabilities. [Tag 1.22.0](https://github.com/langchain4j/langchain4j/tree/1.22.0), [agentic POM](https://github.com/langchain4j/langchain4j/blob/1.22.0/langchain4j-agentic/pom.xml), [Planner](https://github.com/langchain4j/langchain4j/blob/1.22.0/langchain4j-agentic/src/main/java/dev/langchain4j/agentic/planner/Planner.java), [DecisionRouterPlanner](https://github.com/langchain4j/langchain4j/blob/1.22.0/langchain4j-agentic-patterns/src/main/java/dev/langchain4j/agentic/patterns/decisionrouter/DecisionRouterPlanner.java), [Maven Central agentic-patterns 1.22.0-beta32](https://central.sonatype.com/artifact/dev.langchain4j/langchain4j-agentic-patterns/1.22.0-beta32).
- [Original workshop](https://quarkus.io/quarkus-workshop-langchain4j/), [source](https://github.com/quarkusio/quarkus-workshop-langchain4j), [requirements](https://quarkus.io/quarkus-workshop-langchain4j/requirements/), [Flow event-driven](https://quarkus.io/quarkus-workshop-langchain4j/section-3/step-04/), [Flow persistence](https://quarkus.io/quarkus-workshop-langchain4j/section-3/step-05/).
- [Kevin Dubois Decision Router](https://www.kevindubois.com/2026/10/07/routing-with-decision-models-part-3-replacing-my-custom-planner-with-langchain4js-decision-router/).
- [Spring AI 2.0.1 tag](https://github.com/spring-projects/spring-ai/tree/v2.0.1), [ChatClient docs](https://docs.spring.io/spring-ai/reference/api/chatclient.html).
- [MCP 2026-07-28 final specification release](https://blog.modelcontextprotocol.io/posts/2026-07-28/), [Java SDK](https://java.sdk.modelcontextprotocol.io/latest/client-modern/), [A2A 1.0 spec](https://a2a-protocol.org/v1.0.0/specification/).

Our costs, score fixtures, quote, error injection, BDI/debate and access policies are teaching adaptations. Not a ranking of decision models, performance comparison, actual Quarkus Flow/Kafka or original workshop run. Source versions pinned, prices not current claims. CI is the evidence for actual Java/PG/Quarkus execution, not assumed from source. No transcript reproduction or paid inference.
