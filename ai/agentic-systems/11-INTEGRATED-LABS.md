# AA-11 · Integrated labs: LangChain4j / Spring AI / Quarkus

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 37:30–51:35. Same architecture independent of framework; Quarkus provides extension integration and dev tooling, Spring Boot remains primary repo baseline. Do not migrate all Spring AI or assume equivalent built-in patterns. Separate framework adapters and core domain.

| Component | Pinned version | Actual proof |
| --- | --- | --- |
| LangChain4j core | 1.22.0 | real AI service proxy, scripted ChatModel |
| langchain4j-agentic / patterns | 1.22.0-beta32 (experimental) | sequence, custom Planner, DecisionRouterPlanner multi-intent & empty result |
| Spring AI | 2.0.3 | real ChatClient with scripted ChatModel |
| Spring Boot | 4.1.1 | JDBC/TransactionTemplate, PG17 restart/race/rollback |
| Quarkus | 3.40.1.2 LTS | isolated CDI injection and actual LangChain4j sequence, unknown product rejection |

See [main POM](lab/pom.xml), [framework tests](lab/src/test/java/bg/hristomanov/education/agentic/FrameworkAdaptersTest.java), [PG tests](lab/src/test/java/bg/hristomanov/education/agentic/PostgresApprovalWorkflowIT.java), [Quarkus POM](quarkus-lab/pom.xml) and [CDI tests](quarkus-lab/src/test/java/bg/hristomanov/education/quarkusagentic/QuoteServiceTest.java). Quarkus uses ordinary Java API (not Quarkiverse LangChain4j/Flow extensions, no provider starter) to prove CDI integration. Core fixture code is separate from framework demonstrations. No paid inference or keys. [Run commands](README.md), [Quarkus internals](../../spring/framework-internals/quarkus-build-time/README.md).

Original [workshop](https://quarkus.io/quarkus-workshop-langchain4j/) has AI Apps, Agentic Workflows, Enterprise Patterns. Read steps 2.2, 2.7, 3.3, 3.4, 3.5, 3.6 and 3.7 to compare real architecture. Its requirements mention external API key; **do not run live workshop as default**. Our scripted fixtures test framework wiring not model quality. Quarkus Flow persistence, Kafka, MCP/A2A client/servers, native runtime and actual provider telemetry remain manual/architecture. Exact release tags, docs and artifacts in [source map](SOURCES-AND-EVIDENCE.md).

Decision: use LangChain4j for supported agent patterns after verifying experimental API, Spring AI for Spring-centric inference plus application orchestration, Quarkus when deployment ecosystem warrants. Avoid vendor migrations for toy benchmarks. Gain reuse; cost multiple dependency ecosystems and version drift. Alternative one framework plus typed deterministic core. Proof actual isolated adapters, no production parity claim.

Security patch and separate Spring AI 2.1 integration: [SA-HARNESS-00](spring-harness/00-DEPENDENCY-SECURITY.md).
