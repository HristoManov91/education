# AI source register

Дата на последна редакция: 2026-12-15. Регистърът е индекс на обработените знания, не копие на чуждо съдържание. [Source → track map](curriculum/MODULE-INVENTORY.md#source-to-track-navigation) свързва всички ID с тематичната програма; [Concept Index](curriculum/CONCEPT-INDEX.md) определя каноничния материал, независимо от поредността на лекциите.

| ID | Източник | Evidence и статус | Основно място |
| --- | --- | --- | --- |
| AI-S01 | [AI Made Building Cheap Now Decisions Are the Bottleneck — Dave Sammut, João Rosa](https://www.youtube.com/watch?v=2pSyF44THEc) | Прегледан предоставен английски auto-generated SRT (около 42 мин); timestamps приблизителни. Case studies са разказани от авторите, не независима репликация. | [Decision engineering](decision-engineering/README.md), [evidence map](decision-engineering/SOURCES-AND-EVIDENCE.md) |
| AI-S02 | [AI in the SDLC Transformation — Executive Brief](https://www.equalexperts.com/blog/ai/ai-in-the-sdlc/) | Оригинално публично резюме проверено 2026-11-25; [landing page на white paper](https://campaign.equalexperts.com/ai-in-the-sdlc-transformation) проверена; пълният paper не е прочетен. | [Decision engineering](decision-engineering/01-DECISION-HYPOTHESES.md) |
| AI-S03 | [Ask the Architects](https://www.youtube.com/watch?v=ewCPBgOrLAE) | Съществуващ урок, не е повторно анализиран в този PR. | [Modern Java review contract](agentic-development/MODERN-JAVA-REVIEW-CONTRACT.md) |
| AI-S04 | [Hardwood: Building a Parquet Parser From Scratch With a Little Help From AI](https://www.youtube.com/watch?v=6mzvcPr30kg) | Съществуващ казус и Java лаборатории. | [Case 005](../docs/case-studies/005-hardwood-ai-parquet-engineering.md) |
| AI-S05 | [Eval Driven Development — Urs Peter](https://www.youtube.com/watch?v=4qeUklTLyTs) | Прегледан предоставен auto-generated SRT (~40 min); author demo, не независима репликация. | [AI Evaluation](evaluation/README.md), [source map](evaluation/SOURCES-AND-EVIDENCE.md) |
| AI-S06 | [Dokimos](https://dokimos.dev/) · [Anthropic agent evals](https://www.anthropic.com/research/demystifying-evals-for-ai-agents) · [Spring AI evaluation](https://docs.spring.io/spring-ai/reference/api/testing.html) | Проверена документация 2026-11-25; допълнения и pin на версии; live run не е доказан. | [AI Evaluation evidence](evaluation/SOURCES-AND-EVIDENCE.md) |
| AI-S07 | [AI Security Deep Dive — Brian Vermeer](https://www.youtube.com/watch?v=5AaJ3H9fG6M) | Прегледан предоставен auto-generated SRT 2:30:12; сценичните демонстрации не са повторени. | [AI Security](security/README.md), [evidence map](security/SOURCES-AND-EVIDENCE.md) |
| AI-S08 | [OWASP LLM 2026](https://genai.owasp.org/top-10-for-llm-applications-2026/) · [OWASP Agentic 2026](https://genai.owasp.org/top-10-for-agentic-applications-2026/) · [MCP security](https://modelcontextprotocol.io/specification/2025-11-25/basic/security_best_practices) · Spring AI/Security, JDK Mac | Официални docs checked 2026-11-29; [source map](security/SOURCES-AND-EVIDENCE.md) distinguishes offline implementation from unverified live behavior. | [AS-13](security/13-OWASP-PRODUCTION.md) |
| AI-S09 | [0 to 350 Engineers on Claude Code: What Could Go Wrong? — Nicolas Martignole](https://www.youtube.com/watch?v=HzbNrEDZkYU) | Предоставен auto-generated SRT, 00:00–44:30, прегледан 2026-12-03. Back Market case, author-reported cost/usage, без independent replication; vendor-specific claims dated, не са policy. | [Enterprise adoption AE-SCALE-01–07](decision-engineering/scale/README.md), [canonical offline lab contract](decision-engineering/scale/SPECIFICATION.md) |
| AI-S10 | [10 boring reasons why Java is the best ecosystem for agentic development — Ed Burns](https://www.youtube.com/watch?v=Qg7Uu_XBvpI) · [slides](https://speakerdeck.com/edburns/10-boring-reasons-why-java-is-the-best-ecosystem-for-agentic-development) | Прегледан предоставен auto-generated SRT (~49:48), 2026-12-03. CargoTracker experiment: H1 supported, H2 partial, H3 insufficient evidence; original raw reports not independently replicated. | [Agent-safe Java AE-GATE-01–08](agentic-development/quality-gates/README.md), [canonical contracts](agentic-development/quality-gates/SPECIFICATION.md) |
| AI-S11 | [223 Pull Requests in 11 Days — Julien Dubois](https://www.youtube.com/watch?v=0A2jqCqSIjg) · [slides](https://www.julien-dubois.com/conferences/building-with-ai-agents/index-en.html) | Прегледан SRT (~50:25), 2026-12-04; original BootUI files reviewed, v1.0 author metrics vs later source snapshot, no replicated productivity experiment. | [AE-FLEET-01–09](agentic-development/fleet/README.md), [source map](agentic-development/fleet/SOURCES-AND-EVIDENCE.md) |
| AI-S12 | [A Fleet of AI Agents, Each in Its Own Sandbox — Jean-Laurent de Morlhon](https://www.youtube.com/watch?v=mnoUXIT4nMY) | Прегледан SRT 00:00:03–20:48, 2026-12-04; Docker architecture and internal factory, author report. Current official docs checked separately; no live microVM/cloud experiment. | [AS-SBX-01–07](security/sandbox/README.md), [evidence map](security/sandbox/SOURCES-AND-EVIDENCE.md) |
| AI-S13 | [A Year of Agentic AI Evolution — Mario Fusco & Kevin Dubois](https://www.youtube.com/watch?v=nEW0kosJjc8) · [Workshop](https://quarkus.io/quarkus-workshop-langchain4j/) | Прегледан SRT 00:00:01–51:35, 2026-12-04; tagged LangChain4j APIs, original workshop and MCP/A2A specs inspected. Own offline fixtures, no live original demo. | [AA-01–11](agentic-systems/README.md), [source map](agentic-systems/SOURCES-AND-EVIDENCE.md) |
| AI-S14 | [Agent Loops, Decoded — Christian Tzolov](https://www.youtube.com/watch?v=Q91obeWeWNQ) · [slides](https://speakerdeck.com/tzolov/agentic-engineering-and-tooling-agentic-engineering-and-tooling-deep-dive-180min-216-agent-loops-decoded-fundamentals-to-agentic-patterns-in-spring-ai) | Прегледан SRT 00:00–02:41:59 на 2026-12-04; original demo repo fetch unsuccessful; checked tagged APIs and December GA/experimental docs separately. Own deterministic fixtures, no provider calls. | [SA-HARNESS-00–14](agentic-systems/spring-harness/README.md), [source map](agentic-systems/spring-harness/SOURCES-AND-EVIDENCE.md) |
| AI-S15 | [Agents Shouldn't Control Control Flow — Jeremy Adams](https://www.youtube.com/watch?v=oey2TbFvfWE) | Прегледан SRT 00:00:03–40:24 на 2026-12-04; original demo repo unconfirmed; official Neo4j and Spring AI sources checked. Own fixtures, no provider calls. | [AGW-01–09](agentic-systems/governed-workflows/README.md), [source map](agentic-systems/governed-workflows/SOURCES-AND-EVIDENCE.md) |
| AI-S16 | [AI without spaghetti: Clean architecture in the age of AI — Maarten Vandeperre & Lutske van der Meer](https://www.youtube.com/watch?v=E--oDq3X74E) · [original staged repository](https://github.com/luma-repositories/leo-by-lutske-and-maarten) | Прегледан SRT 00:00:04–45:54 на 2026-12-04; selected original REST/AI/Gradle files checked; no original demo execution. Own offline fixtures. | [ACA-01–08](agentic-systems/clean-architecture/README.md), [source map](agentic-systems/clean-architecture/SOURCES-AND-EVIDENCE.md) |
| AI-S17 | [Architecture Observability and Guardrails — Victor Rentea](https://www.youtube.com/watch?v=BOcNjR2lBus) | Supplied SRT through 51:58 inspected 2026-12-05; original PetClinic README and official docs checked. Synthetic lab and actual SDK/PG checks; CI pending. | [AOG-01–12](agentic-development/architecture-observability/README.md), [source map](agentic-development/architecture-observability/SOURCES-AND-EVIDENCE.md) |

| AI-S18 | [Beyond assertEquals — Iryna Dohndorf](https://www.youtube.com/watch?v=MmSvjJhZl3A) | SRT 00:00:03–36:29 inspected 2026-12-05; Tiberius POM/fixture API and PUnit v0.12.1 source checked; synthetic experiments, no original demo or live inference. | [PST-01–12](evaluation/probabilistic-security/README.md), [source map](evaluation/probabilistic-security/SOURCES-AND-EVIDENCE.md) |

| AI-S19 | [Build the Builder — Vadim Briliantov](https://www.youtube.com/watch?v=y4F1XBtQeDw) | SRT 00:00:10.719–49:40.839 inspected 2026-12-05; tagged Java ACP and Koog 1.3.0 sources, Kotlin SDK/TCK README checked. Synthetic fixtures; no original demo execution. | [BBA-01–12](agentic-development/build-the-builder/README.md), [source map](agentic-development/build-the-builder/SOURCES-AND-EVIDENCE.md) |

| AI-S20 | [Building AI Agents from First Principles — Adib Saikali](https://www.youtube.com/watch?v=SC5nO6iadsU) | Actual supplied SRT 3317 blocks, targeted passages and original workshop POM/README modules inspected; independent synthetic lab and actual Spring AI APIs, no live demo execution. | [AFP-01–08](agentic-systems/first-principles/README.md), [source map](agentic-systems/first-principles/SOURCES-AND-EVIDENCE.md) |

| AI-S21 | [Building, Shipping and Governing AI Agents on Kubernetes — Tom O'Rourke, Ep Heijting](https://www.youtube.com/watch?v=OCCOIgkCnjE) | Actual supplied SRT 1369 blocks through 51:32 inspected 2026-12-05; agentgateway v1.7.0 examples, Calico, SPIFFE, RFC 8693, kagent and Substrate sources checked. Independent synthetic and real local runtime tests; no original demo execution. | [AIG-01–12](agentic-systems/production-infrastructure/README.md), [source map](agentic-systems/production-infrastructure/SOURCES-AND-EVIDENCE.md) |

| AI-S22 | [Choose your own adventure in agentic design patterns — Guillaume Laforge](https://www.youtube.com/watch?v=w2RTFWet_6c) | Supplied SRT 1138 blocks through 51:46.755 reopened 2026-12-05; tagged ADK 1.16.0 and LC4j 1.22.0 sources, original talk/Interactions docs; no original demo execution. | [ADP-01–06](agentic-systems/design-patterns-extension/README.md), [source map](agentic-systems/design-patterns-extension/SOURCES-AND-EVIDENCE.md) |

| AI-S23 | [Expanding Vector Search Beyond Similarity — Alina Yurenko](https://www.youtube.com/watch?v=EnHPYkSAaCo) | Exact supplied SRT 820 blocks 00:00:03.274–31:01.040 reopened 2026-12-06; original Swiss Travel Advisor README/POM/repositories/tools/observability/compose and official pgvector/Oracle/PostGIS/Hibernate/Phoenix sources checked. Independent synthetic and real local runtime experiments; no original demo execution. | [VS-01–10](retrieval/vector-search/README.md), [source map](retrieval/vector-search/SOURCES-AND-EVIDENCE.md) |

| AI-S24 | [Exquisite Evals for Skills & MCPs — Christian Tzolov, James Ward](https://www.youtube.com/watch?v=mebPFAKSpzw) | Actual SRT 876 blocks 00:00:03.274–32:13.960 reopened 2026-12-06; original Exquisite Evals README/tasks/arms/judges/runner/freshness/results, tagged Spring AI, MCP SDK and Decision Extensions checked. Independent synthetic and real local runtime experiments; no original paid execution. | [SME-01–07](evaluation/skills-mcp/README.md), [source map](evaluation/skills-mcp/SOURCES-AND-EVIDENCE.md) |

| AI-S25 | [From AI to Agent — Loïc Magnette](https://www.youtube.com/watch?v=IXcQYp51PLM) | Exact SRT 3255 cues 00:00:03.274–02:23:50.560 reopened 2026-12-07; earlier sample README/POM, tagged LC4j 1.22.0 tutorial/planner/scope/monitor APIs and tests inspected; no original demo execution. | [LAR-01–11](agentic-systems/langchain4j-runtime/README.md), [source map](agentic-systems/langchain4j-runtime/SOURCES-AND-EVIDENCE.md) |

| AI-S26 | [From Developer to Builder — Simon Martinelli](https://www.youtube.com/watch?v=z8lal-Yt_04) | Exact SRT 3394 cues 00:00:01.964–02:36:31.280 reopened 2026-12-07; HRS branches, current AIUP PetClinic POM/docs/hooks and marketplace workflow, official method references inspected. | [SDD-01–12](agentic-development/spec-driven-development/README.md), [source map](agentic-development/spec-driven-development/SOURCES-AND-EVIDENCE.md) |

| AI-S27 | [From User Prompt to JPA Query — Sebastian Kuehnau](https://www.youtube.com/watch?v=-2vEfnB2mRw) | Exact SRT 61539 chars, 859 cues 00:00:03.274–39:06.800 reopened 2026-12-07; original README/POM/query set/benchmark/ADR, tagged Spring AI2.1 source checked; historical vs current hybrid distinguished. | [NLQ-01–09](retrieval/natural-language-query/README.md), [source map](retrieval/natural-language-query/SOURCES-AND-EVIDENCE.md) |

| AI-S28 | [From vibe coding to harness engineering — Anyul Rivas](https://www.youtube.com/watch?v=zEUSFvDOiCo) | Exact SRT 60679 chars, 953 cues 00:00:03.274–40:36.682 reopened 2026-12-07; RTK OSS release, OpenRewrite pinned recipe sources, scorecard fork and Clean Code preprint abstract inspected. Bank case not replicated. | [RHE-01–09](agentic-development/regulated-harness/README.md), [source map](agentic-development/regulated-harness/SOURCES-AND-EVIDENCE.md) |

| AI-S29 | [Harness Engineering: Building the System Around Your AI Coding Agent — JI Darwish](https://www.youtube.com/watch?v=6N6qFqn1_Uo) | Exact SRT 77059 chars, 1060 cues 00:00:03.274–39:53.480 reopened 2026-12-07; Böckeler article, Building to the Test full HTML/Appendix H, Terminal-Bench and pinned JUnit/ArchUnit docs checked. Original workshop unavailable; independent Java JAR ablation lab. | [CAH-01–08](agentic-development/coding-harness/README.md), [source map](agentic-development/coding-harness/SOURCES-AND-EVIDENCE.md) |
| AI-S30 | [In the loop, not in the dark — Alex Gavrilescu](https://www.youtube.com/watch?v=jhvT8hVYSvQ) | Exact SRT 68332 chars, 966 cues 00:00:04.000–44:52.136 reopened 2026-12-07; tagged Groma v0.8.0 release/CLI/scanner/profile/findings/export, Java 0.2.3 and DB limits inspected; synthetic actual scanner/Git and PG HTTP lab, CI pending. | [DSF-01–08](agentic-development/living-architecture/README.md), [source map](agentic-development/living-architecture/SOURCES-AND-EVIDENCE.md) |
| AI-S31 | [Introducing Agent Control Theory — Mark Pollack](https://www.youtube.com/watch?v=KwQ76IvU59M) | Exact SRT 84614 chars, 1184 cues 00:00:03.274–51:33.000 reopened 2026-12-07; original ACT/Diary articles, PetClinic case README, released Judge 0.17, Workflow 0.14, Journal 1.9, Experiment 0.9 source APIs and BSL terms, Client/Bench references, EARS/RFC checked. Independent synthetic and actual SDK labs, CI pending. | [ACT-01–12](agentic-development/agent-control-theory/README.md), [source map](agentic-development/agent-control-theory/SOURCES-AND-EVIDENCE.md) |
| AI-S32 | [Is AI killing XP practices? Or are we letting it? — Nacho Cougil](https://www.youtube.com/watch?v=wrV4f83UMWI) | Exact SRT 99707 chars, 1441 cues 00:00:03.274–49:14.794 reopened 2026-12-07; seven practices and audit, original incident/report claims not independently reproduced. Actual synthetic Java/Git labs, CI pending. | [XP-01–08](agentic-development/extreme-programming/README.md), [source map](agentic-development/extreme-programming/SOURCES-AND-EVIDENCE.md) |
| AI-S33 | [Making Sense of Vector Databases — Balkrishna Rawool](https://www.youtube.com/watch?v=knE4uy7IYXY) | Exact SRT 87464 chars, 1218 cues 00:00:01.964–47:45.057 reopened 2026-12-07; versioned Elastic/Weaviate, Gensim, Torchvision, Oracle and HNSW/CLIP follow-up; independent Java/algorithm/model/DB labs, CI pending. Original repo unconfirmed. | [VDB-01–11](retrieval/vector-internals/README.md), [source map](retrieval/vector-internals/SOURCES-AND-EVIDENCE.md) |

| AI-S34 | [MCP 2.0 Stateless, New Auth CIMD, and Exciting Extensions — James Ward](https://www.youtube.com/watch?v=fShgG3jtkXQ) | Supplied SRT (1,150 cues), original mcp2 repo/slides, dated MCP and extension specs and Java SDK reviewed 2026-12-07. Actual SDK/Spring and limited Tasks/Skills/Apps fixtures; no live AS/cloud/Oracle. CI pending. | [AA-12–16](agentic-systems/12-MCP-MODERN.md), [AS-14](security/14-MCP-CIMD.md), [source map](agentic-systems/lab/modern-mcp/SOURCES-AND-EVIDENCE.md) |

| AI-S35 | [Measuring the Unmeasurable: Evaluating Generative AI in Practice — Erin Pacquetet](https://www.youtube.com/watch?v=Qdn-I3q50Ww) | Exact SRT 89470 chars, 1228 cues 00:00:01.964–40:32.753 reopened 2026-12-07; original metric references, pinned BERTScore implementation and DistilBERT artifact checked. Synthetic product rubric and actual local metrics; no live judge or insurer benchmark; CI pending. | [AE-11](evaluation/11-TEXT-SIMILARITY-METRICS.md), [AE-12](evaluation/12-PRODUCT-QUALITY-RUBRICS.md), [source map](evaluation/PRODUCT-EVAL-EVIDENCE.md) |

| AI-S36 | [Modernizing legacy code with AI — Koen Vanderkimpen and Wim Lambrecht](https://www.youtube.com/watch?v=FvVe9J0Abjg) | Exact SRT 81672 chars, 1156 cues 00:00:03.274–50:36.015 reopened 2026-12-08; original 84-page Smals slides and tagged Boot BOMs reviewed. Real isolated JDK8/21 portfolio migration, focused OpenRewrite, PG and COBOL/parser fixtures; original corporate code and Oracle runtime unavailable; CI pending. | [AI-DE-08](decision-engineering/08-AI-MIGRATION-ENGINEERING.md), [source map](decision-engineering/MODERNIZATION-EVIDENCE.md) |

| AI-S37 | [No Country For Old APIs — Wrapping legacy Java services as MCP tools without rewriting them](https://www.youtube.com/watch?v=a5cQAl0g2AM) | Exact SRT 54610 chars, 814 cues 00:00:03.274–44:31.560 reopened 2026-12-08; tagged GATool 0.1.0 README/POM and references inspected. Synthetic Spring GraphQL/REST/SOAP and curated MCP, bounded AST and PG effect lab; original API, Oracle, Keycloak and model/Promptfoo replay not claimed; CI pending. | [AA-17–19](agentic-systems/17-LEGACY-GRAPHQL-FACADE.md), [source map](agentic-systems/lab/legacy-mcp/SOURCES-AND-EVIDENCE.md) |

| AI-S38 | [One tool to rule them all: bash, a tiny LLM, and the birth of a coding agent — Philippe Charrière](https://www.youtube.com/watch?v=wWfj4AJahlQ) | Exact SRT 36805 chars, 539 cues 00:00:03.274–30:08.279 reopened 2026-12-08; official session, Mellum2 Instruct card, DMR API, gopls CLI and speaker follow-up reviewed; original Codeberg code inaccessible. Independent Java wire/process and guarded loop fixtures, CI pending; no live inference or SBX reproduction. | [BBA-13/14](agentic-development/build-the-builder/13.md), [source map](agentic-development/build-the-builder/lab/minimal-agent/SOURCES-AND-EVIDENCE.md) |

| AI-S39 | [Owning the Code You Didn't Type — Renato Guerra Cavalcanti](https://www.youtube.com/watch?v=SQUrHzMie3o) | Exact SRT 77708 chars, 1098 cues 00:00:03.274–50:22.914 reopened 2026-12-09; CompletionStage API and Bainbridge abstract verified; original Octo repository not confirmed. Independent Java 8/25, Git and manual ownership fixtures; CI pending. | [XP-09/10](agentic-development/extreme-programming/09.md), [source map](agentic-development/extreme-programming/lab/ownership/SOURCES-AND-EVIDENCE.md) |

| AI-S40 | [Say Goodbye to LLM API keys with Workload Identity Federation — Siarhei Biarozkin](https://www.youtube.com/watch?v=xEAYnXyt3L4) | Exact SRT 66058 chars, 943 cues 00:00:01.964–43:28.950 read 2026-12-09; provider exchange refs, Quarkiverse and SPIRE tag/CLI, Spring AI 2.1.0 source checked. Independent local HTTP/JWT/cache, projected-SA and SPIRE fixtures; original OpenShift, real providers and Quarkus runtime not reproduced. CI pending. | [AIG-13/14](agentic-systems/production-infrastructure/13.md), [source map](agentic-systems/production-infrastructure/lab/workload-identity/SOURCES-AND-EVIDENCE.md) |

| AI-S41 | [Secure Your Coding Agent Like It’s Malware — Richard Gross](https://www.youtube.com/watch?v=GLJGhkxMdgU) | Exact SRT 45464 chars, 663 cues 00:00:03.274–30:25.560 reopened 2026-12-09; Devoxx, supplementary taxonomy and official references. Independent local Git, browser and HTTP controls; stage demo skipped, no exploit or microVM reproduction. CI pending. | [AS-SBX-08/09](security/sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md), [source map](security/sandbox/residual-lab/SOURCES-AND-EVIDENCE.md) |

| AI-S42 | [Software engineering in the age of AI agents: who’s in control? — Bert Jan Schrijver](https://www.youtube.com/watch?v=Z64CjgCO5gk) | Exact SRT 80350 decoded chars, 1147 cues 00:00:03.274–48:21.738 reopened 2026-12-09; METR original/follow-up, Cursor study and Oxide RFD checked. Independent synthetic Python/Git risk/provenance and metrics; no actual organizational experiment or provider calls. CI pending. | [AE-SCALE-08](decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md), [source map](decision-engineering/scale/accountability-lab/SOURCES-AND-EVIDENCE.md) |

| AI-S43 | [State of Agentic Coding — Daniela Petruzalek](https://www.youtube.com/watch?v=nHRSwiFNQ9E) | Exact SRT 88276 chars/bytes, 1343 cues 00:00:03.274–48:01.433 reopened 2026-12-09; original demo companion, KungFu, Paint Studio, discovery draft and published Agent Plugins 1.0.0 specification/schema sources checked. Independent local HTTP/file/schema, plan, child process and Chromium fixtures; vendor runtime manual. CI pending. | [BBA-15/16](agentic-development/build-the-builder/15.md), [source map](agentic-development/build-the-builder/lab/extensions/SOURCES-AND-EVIDENCE.md) |

| AI-S44 | [Stopping AI Generated Architectural Drift: Deterministic Guardrails for Agentic Coding — Sasha Podlesniuk](https://www.youtube.com/watch?v=K3kD89Y1YCk) | Exact SRT 34167 chars/bytes, 493 cues 00:00:01.964–23:55.799 reopened 2026-12-09; ArchUnit 1.5.1 freeze API/source, Error Prone and Checkstyle documentation checked. Actual source/bytecode/compiler fixture and separate rule JAR consumer; independent adaptation, original demo source unavailable. CI pending. | [AOG-13/14](agentic-development/architecture-observability/13.md), [source map](agentic-development/architecture-observability/drift-lab/SOURCES-AND-EVIDENCE.md) |

| AI-S45 | [Taming the Chaos: Security and Predictability in LLM Powered Applications — Rustam Mehmandarov](https://www.youtube.com/watch?v=vNeyNkeU4ms) | Exact SRT 84639 chars/bytes, 1179 cues 00:00:03.274–48:35.319 reopened 2026-12-10; original GPLv3 companion code/POM inspected, tagged LangChain4j 1.22.0 APIs verified. Independent Java extraction, consensus and mirror lab; no copied demo, actual provider/Ollama or payment. CI pending. | [AS-15](security/15-SECURE-EXTRACTION.md), [AE-13](evaluation/13-CONSENSUS-STABILITY-MIRROR.md), [source map](security/extraction-lab/SOURCES-AND-EVIDENCE.md) |

| AI-S46 | [Teaching a New Dog Old Tricks: Give the Agent a Debugger — Anton Arhipov](https://www.youtube.com/watch?v=rk22mStXsGU) | Exact SRT 55372 chars/bytes, 889 cues 00:00:03.274–34:50.838 reopened 2026-12-10; JDK25 JDI API/OpenJDK source and IntelliJ 2026.3 help inspected. Independent actual local debugger and regressions, original demo source unavailable. 13/13 on local JDK21; JDK25 CI pending, no actual IDE/model. | [BBA-11](agentic-development/build-the-builder/11.md), [source map](agentic-development/build-the-builder/lab/debugger/SOURCES-AND-EVIDENCE.md) |

| AI-S47 | [Toxic Flows in MCP Servers and Skills: What Your Agent Blindly Trusts — Brian Vermeer](https://www.youtube.com/watch?v=c4F7Iy3XqaY) | Exact SRT 80499 chars/bytes, 1145 cues 00:00:03.274–49:37.064 reopened 2026-12-10; dated Snyk ToxicSkills research, official MCP tools/Skills and tagged Java SDK 2.2.0 source inspected. Independent defensive loopback/counter and inert file/scan gate lab; no original attack payloads, real scanner/model or external connector. CI pending. | [AS-09](security/09-MCP-SECURITY.md), [AS-10](security/10-SKILLS-SUPPLY-CHAIN.md), [source map](security/lab/toxic-flows/SOURCES-AND-EVIDENCE.md) |

| AI-S48 | [We created our own AI orchestrator and it became so much more! — Ricky van Rijn](https://www.youtube.com/watch?v=niBYuCuViGw) | Exact SRT 67281 chars/bytes, 930 cues 00:00:09.259–51:28.628 reopened 2026-12-10; public OpenJCockpit POM, architecture/runtime/ControlTower/spec-queue docs, Java transitions and Rego inspected; later repo snapshot distinct from lecture. Independent actual OPA/PostgreSQL and readiness lab; no original deployment or model/Git writes. CI pending. | [AGW-10](agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md), [source map](agentic-systems/governed-workflows/factory-lab/SOURCES-AND-EVIDENCE.md) |

| AI-S49 | [Who to blame? The AI, The Programmer, or The Prompt? — Makan Sepehrifar](https://www.youtube.com/watch?v=VmPMUGImB-M) | Exact SRT 66551 chars/bytes, 1004 cues 00:00:03.274–39:52.520 reopened 2026-12-10; CamoLeak primary report, Ollama advisory/auth docs, CVE CNA records and 2025 Anthropic poisoning research checked. Historical corrections and independent defensive Git/HTTP/ownership exercise; no original exploit or actual model. CI pending. | [AS-01](security/01-THREAT-MODELING.md), [source map](security/lab/responsibility/SOURCES-AND-EVIDENCE.md) |
| AI-S50 | [Why Java Is Perfect for AI Just Not the AI You’re Thinking Of](https://www.youtube.com/watch?v=hHu3rLsbYog) — Trisha Gee, Andrey Santrosyan (Devoxx 2026) | Exact SRT 85,141 bytes / 85,136 chars, 1,188 cues 00:00:03.274–45:47.811 reopened 2026-12-10; JEPs, provider rate-limit docs, pinned Nucleo v0.1.1 source. Independent Java 25 lab and isolated real API smoke; no actual provider/DB. CI pending. | [AA-20](agentic-systems/20-EMBEDDED-AI-EXECUTION.md) · [source/evidence](agentic-systems/lab/embedded-ai/SOURCE.md) |

| AI-S51 | [Wrap, Reshape, or Redesign: Retrofitting Your APIs for a World of Agents](https://www.youtube.com/watch?v=ymLlOAB8h_c) — Horacio Gonzalez (Devoxx 2026) | Exact SRT 61,529 bytes/chars, 881 cues 00:00:01.964–47:37.480 reopened 2026-12-10; source map distinguishes conference and later product docs. Independent HTTP and PG impact-plan contracts; reShapr 1.1.0 source verified, local fixture only and manual gateway. CI required. | [AA-21](agentic-systems/21-AGENT-READY-API.md) · [source map](agentic-systems/lab/agent-ready-api/SOURCES-AND-EVIDENCE.md) |

| AI-S52 | [Building and Securing MCP Servers for Java Developers — Dan Vega](https://www.youtube.com/watch?v=1LnpBJ6TLLc) | SRT 90 050 bytes, 1314 cues, 00:00:04.600–48:09.948; official talk page, mutable DVaaS README/POM/YouTubeTools, dated MCP spec and Spring AI 2.1 reference inspected 2026-12-15. Independent local domain and Spring wire fixtures; no original demo run or live IdP. CI pending. | [Secure server extension](agentic-systems/lab/modern-mcp/SECURE-SERVER.md), [AA-12](agentic-systems/12-MCP-MODERN.md), [AS-05](security/05-TOOL-AUTHORIZATION.md) |

За следващ източник: ID, оригинален линк, автор/дата ако известни, какво е прочетено/непрочетено, дата на проверка, засегнат canonical lesson и конкретен принос. За първоначалните agentic материали виж техните оригинални източници; този регистър не претендира за ретроспективно пълна инвентаризация.

## История

- 2026-11-25: създаден AI hub; добавени AI-S01/S02, 7 глави, учебен казус и връзки към наличните модули; AI-S03/S04 индексирани без дублиране.

- 2026-11-25: AI-S05/S06 — 10 глави за EDD, offline lab и opt-in live experiment.

- 2026-11-29: AI-S07/S08 — 13 AI security chapters, offline policy and Spring tool adapter lab; canonical cross-links.

- 2026-12-03: AI-S09 — четири collisions, review/ownership/cost/adoption; offline Java budget/routing lab, no paid inference.

- 2026-12-03: AI-S10 — maturity ladder, strict date, named test evidence, isolated compiler/static analysis/formatting/compatibility controls and experiment design.

- 2026-12-04: AI-S11 — task DAG, worktree resource isolation, review synthesis, Java semantic navigation, cache-aware budget, release and local BootUI diagnostics.

- 2026-12-04: AI-S12 — sandbox trust boundaries, credential proxy and capability grants, actual Docker container controls, kit/lifecycle and artifact handoff.

- 2026-12-04: AI-S13 — enterprise runtime agentic architecture, pattern catalog, decision models, bounded model selection, durable approval, MCP/A2A and isolated framework adapters.

- 2026-12-04: AI-S14 — context engineering, recursive advisors, sessions, progressive tools, decision filtering, community harness, durable confirmation and separate Agent preview; patch 2.0.3 security line.

- 2026-12-04: AI-S15 — context graphs, negative transfer, trajectory promotion, fixed retrieval, real Neo4j/Cypher, actual Java compiler and drift/grant governance.

- 2026-12-04: AI-S16 — build-enforced clean architecture for AI applications, actual multimodal adapters, independent behavioral tests, real PG publication and protected Git objects.

- 2026-12-05: AI-S17 — architecture observability, trace evidence, API compatibility, migration-derived schema, human review and protected guardrails.

- 2026-12-05: AI-S18 — statistical security contracts, Tiberius replay, PUnit, exact risk bounds and paired synthetic fairness.

- 2026-12-05: AI-S19 — ACP wire lifecycle, Koog graph, delegation and IDE intelligence.

- 2026-12-05: AI-S20 — first principles, intent revisions, verified planning, scoped memory and acceptance metrics.

- 2026-12-05: AI-S21 — production agent infrastructure, gateway/CNI, delegated identity, economics, worker lease and governance.

- 2026-12-05: AI-S22 — actual ADK/LC4j patterns, best-of-N, skills and interaction checkpoint.

- 2026-12-06: AI-S23 — constrained vector/spatial retrieval, real PG ANN and Hibernate, CAS lifecycle, grounded tools and Phoenix; Oracle/manual.

- 2026-12-06: AI-S24 — skills/MCP matrix, versioned references, DecisionJudge, budget and paired gate, local transcript replay.

- 2026-12-07: AI-S25 — actual LC4j runtime patterns, typed keys, dynamic model routing, local file suspension/restart, HTML monitor.

- 2026-12-07: AI-S26 — durable business specs, executable traceability, real PostgreSQL database-first jOOQ, actual API/HQL tests, lifecycle and brownfield.

- 2026-12-07: AI-S27 — typed filter DSL, trusted relative dates, actual four extraction arms and real PG Specification/QueryDSL, strict approval and read-only role.

- 2026-12-07: AI-S28 — regulated workflow, local external-doc CAS, real OpenRewrite and RTK, outside-in PG/Compose and evidence-aware scorecard.

- 2026-12-07: AI-S29 — independent outer sensor bank, ordered verification, fresh bounded repair, weak oracle, actual library-consumption audit and no-op ablation.
- 2026-12-07: AI-S30 — living architecture, human operational ownership, exact Git source coverage, real Groma findings and relational-query recovery.
- 2026-12-07: AI-S31 — intent/evidence/control loop, exact mandatory jury, lock ordering, actual durable workflow, persisted Journal/Markov, paired experiments and steward scope.
- 2026-12-07: AI-S32 — XP feedback, genuine RED/GREEN/refactor, file-touch churn, knowledge coverage, semantic merge and small release revert.
- 2026-12-07: AI-S33 — vector math, ID-based exact Java/SIMD, local Word2Vec, KD/LSH/toy graph, actual Elasticsearch and Weaviate with local non-person image embeddings.

- 2026-12-07: AI-S34 — modern MCP extends existing canonical topics; new MRTR, CIMD, Apps, Tasks concepts; isolated SDK, PG, SkillsJars and browser evidence.

- 2026-12-07: AI-S35 — text similarity vs truth, product quality rubric, scenario and judge calibration extension; existing Evaluation and ReleaseGate retained.

- 2026-12-08: AI-S36 — dependency-first modernization and sidetrack, actual Maven and runtime parity lab, bounded COBOL/Java and parser evidence, migration skill. Existing decision-engineering module retained.

- 2026-12-08: AI-S37 — legacy API facade, curated GraphQL MCP contracts, dynamic schema discovery and independent effect checks; existing AA module retained.

- 2026-12-08: AI-S38 — minimal coding-agent runtime, local model serving, bounded streaming, fixed Bash recipes and independent artifact checks; existing BBA module retained.

- 2026-12-09: AI-S39 — engineering depth and cognitive ownership, false asynchronous finding, context contamination, phased Git delivery and guided review; existing XP module retained.

- 2026-12-09: AI-S40 — workload federation, provider-specific contracts, keyless Java lifecycle and local platform evidence; existing AIG module retained.

- 2026-12-09: AI-S41 — sandbox taxonomy, independent policy and residual artifact/render/network boundaries; existing AS-SBX module retained.

- 2026-12-09: AI-S42 — risk-tiered autonomy, exact-head provenance and measured delivery; existing AE-SCALE module retained.

- 2026-12-09: AI-S43 — JIT skill/plugin lifecycle, dynamic plan constraints and session-bound developer sidecars; existing BBA module retained.

- 2026-12-09: AI-S44 — deterministic architectural checks, frozen violation ratcheting and structural mutation testing; existing AOG module retained.

- 2026-12-10: AI-S45 — actual framework guardrails, deterministic business extraction and independent quorum/stability/mirror verification; existing AS and AE modules retained.

- 2026-12-10: AI-S46 — evidence-first owned JDI runtime debugging, method/line events, thread-filtered path, deterministic race and independent regressions; BBA-11 extended without adding a chapter.

- 2026-12-10: AI-S47 — actual cross-server composition admission, exact tool definition/identity and artifact snapshot drift, bounded skill inventory and version-bound scan/approval lifecycle. AS-09/10 extended, no new chapter.

- 2026-12-10: AI-S48 — governed software factory, specification readiness, OPA policy and durable project queue, unknown-outcome reconciliation and integration eligibility; AGW-10 added, existing owners retained.

- 2026-12-10: AI-S49 — shared responsibility, incident-derived control ownership, agent configuration and context integrity, local model artifact lifecycle; AS-01 and existing chapters extended, no duplicate module.

- 2026-12-10 — AI-S50: AA-20, independent Java 25 contracts and isolated Nucleo 0.1.1 smoke tests.

- 2026-12-10: AI-S51 — agent-ready semantic API contracts, composite diagnostics, actual PG impact roster and dependency-lock protocol, scoped async operation and independent completion, manual reShapr 1.1.0; AA-21 in existing module.

- 2026-12-15: AI-S52 — secure MCP server adapter, bounded summaries, trusted actor, scope/ownership, local audit; existing AA/AS/Spring chapters extended.
