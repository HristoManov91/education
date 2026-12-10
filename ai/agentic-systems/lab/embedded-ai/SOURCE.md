# AI-S50 — Source and evidence

Trisha Gee, Andrey Santrosyan — [Why Java Is Perfect for AI Just Not the AI You’re Thinking Of](https://www.youtube.com/watch?v=hHu3rLsbYog). Devoxx Belgium 2026. Прегледан предоставеният английски auto-generated SRT на 2026-12-10: 85,141 bytes, 85,136 decoded characters, 1,188 cues, 00:00:03.274–00:45:47.811; SHA-256 `70afea1e51a43afdfbc24984b199c13d154b3dfead341595d6a33964e16b751d`. Не препубликуваме transcript. Времената са приблизителни ориентири; auto captions могат да съдържат грешки.

| Segment | Source-derived idea | Our implementation/limit |
| --- | --- | --- |
| 00:31–08:00 | Java и analogy с cloud | Engineering background |
| 08:00–13:00 | Interactive vs enterprise agents | Application-owned workflow |
| 13:00–17:10 | Messy input; uncertainty | Deterministic first |
| 17:10–20:30 | Pizza intent vs order; invoice 1870 EUR vs approved expense | Proposal / verified / published distinction |
| 20:30–24:30 | Authorization vs exact item (17/23) | Trusted host scope, negative tests |
| 24:30–27:45 | Who calls whom; embedded agent architecture | Read-only model port |
| 27:45–29:45 | Agentic Telephone Game; typed errors | Immutable artifact refs, independent verification, bounded retry |
| 29:45–33:15 | Resource admission, connection pool analogy, RPM/TPM, Loom | Conservative single-JVM gate; actual virtual threads |
| 33:15–35:25 | Deterministic parser then fallback; model choice | Synthetic routing and parser, not real provider benchmark |
| 35:25–39:00 | Java experience and open-source platform | Nucleo version-pinned example |
| 39:00–45:48 | Q&A | Context only |

Speaker-reported industrial volume (hundreds of thousands of agents, millions of tool calls) and reduction from $3000 to $126 per support ticket are not reproduced or independently audited; no performance/price guarantee. Our tests demonstrate local invariants, not model accuracy or production savings.

Primary references: [JEP 444](https://openjdk.org/jeps/444), [JEP 506](https://openjdk.org/jeps/506), [JEP 505](https://openjdk.org/jeps/505), [provider rate limits](https://platform.claude.com/docs/en/api/rate-limits), [Nucleo exact source tag commit](https://github.com/redouble-ai/nucleo/tree/e6fc3d0deee1ea4357c4138571a14816a8a58824), [Nucleo 0.1.1 artifact](https://central.sonatype.com/artifact/ai.redouble/nucleo-core/0.1.1). Java release facts are documented by JEPs; actual Java 25 runtime behavior belongs to CI evidence. Nucleo source was opened at exact v0.1.1 tag; current online docs can describe a later API. Pin is not a latest/safe-version recommendation.
