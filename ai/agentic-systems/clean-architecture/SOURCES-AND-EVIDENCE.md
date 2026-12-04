# AI-S16 · Source map and evidence

[Maarten Vandeperre & Lutske van der Meer — AI without spaghetti: Clean architecture in the age of AI](https://www.youtube.com/watch?v=E--oDq3X74E) · [Devoxx session](https://m.devoxx.com/events/dvbe26/talks/5503/ai-without-spaghetti-clean-architecture-in-the-age-of-ai) · [Lutske's article](https://javapro.io/2026/03/17/ai-without-spaghetti-clean-architecture-in-the-age-of-ai/). Provided English auto-generated SRT: 1079 segments, 00:00:04–45:54.680; reviewed 2026-12-04. Correct library/model names checked independently; automatic captions may be inaccurate.

| Time (approx.) | Lecture subject | Our study |
| --- | --- | --- |
| 06:00–07:55 | Tool/model choices, subscription limitations, copied Kotlin skills | 01, 08 |
| 10:00–13:40 | ORM/database leakage, adding OCR | 01, 04 |
| 15:30–20:05 | OCR vs AI demo, AI changes Flyway scripts | 04, 07 |
| 21:08–23:02 | Clean architecture, user intents, accidental duplication | 02 |
| 23:02–25:40 | JDK filesystem dependency, ports, behavioral change, composition | 03, 04, 05 |
| 25:20–33:00 | Sovereignty, model refactors, Gradle module boundaries, OpenCode multi-agent roles | 03, 08 |
| 34:25–35:10 | Provider/model/version/inference engine behavior | 05 |
| 36:00–38:55 | Technical vs functional guardrails | 06 |
| 39:00–42:45 | ArchUnit, tests modified by AI, separate repository/submodule suggestion, negative control | 07 |
| 43:05–45:20 | Human review, CI, narrower context and cost | 08 |

Original [demo repository](https://github.com/luma-repositories/leo-by-lutske-and-maarten) has staged branches. Inspected selected README, REST resource, extraction port, import resource and Gradle configuration on 03, 05, 07 OpenAI, 07 Anthropic, 07 Multiagent (20261007), 09. [Detailed case links](01-ARCHITECTURE-EROSION.md). The @Transactional inference call is a finding from branch 05 source, not a claim that the authors tested transaction duration. Did not run original app or reproduce original refactoring experiments. No universal model cost/quality ranking.

Official references for our adaptation:
- [Spring AI v2.1.0 source](https://github.com/spring-projects/spring-ai/tree/v2.1.0), [ChatClient reference](https://docs.spring.io/spring-ai/reference/api/chatclient.html), [multimodality](https://docs.spring.io/spring-ai/reference/api/multimodality.html).
- [LangChain4j 1.22.0 source](https://github.com/langchain4j/langchain4j/tree/1.22.0), especially core ChatModel, UserMessage and ImageContent.
- [ArchUnit user guide](https://www.archunit.org/userguide/html/000_Index.html), [Maven reactor guide](https://maven.apache.org/guides/mini/guide-multiple-modules.html).
- [Spring programmatic transactions](https://docs.spring.io/spring-framework/reference/data-access/transaction/programmatic.html), [Flyway documentation](https://documentation.red-gate.com/flyway), [Oracle 19c COMMIT semantics](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/COMMIT.html).
- [Git ls-tree](https://git-scm.com/docs/git-ls-tree), [Git submodules](https://git-scm.com/book/en/v2/Git-Tools-Submodules), [GitHub protected branches](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches).

Own extensions: recipe fixture data, narrow pizza policy, exact output contract, transaction-free composition boundary, actual JDBC publication, verified compile classpath, protected Git objects and named test inventories. These are not copied original demo source. Actual pass status only from exact PR CI; original provider/OCR, live sovereignty and cost experiments remain unexecuted. 
