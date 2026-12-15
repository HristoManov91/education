# AI-S34 source and evidence map

Reviewed 2026-12-07. User supplied English auto-generated SRT, 1,150 cues, 83,461 characters, 00:00:15.759–00:50:44.520. Caption errors normalized only for recognized terms (CIMD rather than SIMD, MCP, Scala/ZIO). [Talk](https://www.youtube.com/watch?v=fShgG3jtkXQ), James Ward. Original [mcp2 repository](https://github.com/jamesward/mcp2) and [slides source](https://github.com/jamesward/mcp2/blob/main/preso/mcp2.md), README, Java server and secure-server examples/tests, CIMD client config and shell flow reviewed; mutable main may differ from stage. A referenced scala-demo/wire.sh was unavailable. The live Apps example is not reproduced from original source. No original cloud/login/LLM flow executed.

| Approximate interval | Lecture contribution | Canonical destination |
| --- | --- | --- |
| 00:15–03:30 | History, deprecations, terminology | AA-10, AA-12 |
| 03:30–10:00 | Stateless, explicit handles, discovery | AA-12 |
| 10:00–14:25 | MRTR, elicitation, preferred airline/booking | AA-13 |
| 14:25–20:30 | Inspector/era negotiation | AA-12 |
| 20:30–31:45 | OAuth, DCR, CIMD; stage flow not full successful CIMD | AS-14 |
| 31:45–37:00 | Apps interactive UI | AA-14 |
| 37:00–38:30 | Tasks asynchronous result | AA-15 |
| 38:30–44:00 | Skills transport and JARs | AA-16 |
| 44:00–50:44 | Java migration, questions, extraction | AA-12, AA-16 |

## Independently checked reference boundaries

- [MCP dated spec](https://modelcontextprotocol.io/specification/2026-07-28), [authorization](https://modelcontextprotocol.io/specification/2026-07-28/basic/authorization). Date revision, not semantic version 2.0. Original demo Spring AI milestone/legacy SDK does not implement every modern feature.
- [Java SDK v2.2.0](https://github.com/modelcontextprotocol/java-sdk/tree/v2.2.0), modern client, server, transport, state codec, tool repository and tests. Distinct modern/legacy Java APIs; separate Spring AI 2.1.0 MODERN/STATELESS paths. Original talk used milestone configuration; later GA fixture uses resolved versions.
- [Tasks dated spec](https://tasks.extensions.modelcontextprotocol.io/specification/2026-07-28/tasks); [Apps](https://apps.extensions.modelcontextprotocol.io/api/documents/overview.html); [Skills beta](https://skills.extensions.modelcontextprotocol.io/specification/beta/skills). Tasks result fields are direct, not nested; Skills get uses full SKILL.md URI and skill envelope. These are separately evolving extensions, not universal core support.
- [CIMD draft -03](https://datatracker.ietf.org/doc/html/draft-ietf-oauth-client-id-metadata-document-03), RFC 9207, 9728, 8414, 8707. Draft is not RFC. Later draft must not silently replace the MCP revision's normative reference.
- [SkillsJars Maven plugin](https://github.com/skillsjars/skillsjars-maven-plugin), local pinned plugin 0.0.7; actual package/extract result is established only by CI.

Original lecture and source excerpts are paraphrased. New security contracts, synthetic examples, test harness, PG and browser checks are our extensions. No paid inference, real provider credentials, external skill execution, or Oracle runtime. CI status is not inferred from code presence.
- CI regression 2026-12-07: the native Spring Security PRM filter intercepted the well-known route before the MVC metadata fixture. The default request-derived resource differed from the configured JWT audience. Inspected Spring Security 7.1.0 tagged filter, configurer and metadata builder/tests. Replaced duplicate controller with the native metadata customizer, retaining the canonical HTTPS audience and adding a transport-URL negative case. This remains a local fixture, not a live CIMD authorization flow.

## AI-S52 — Dan Vega (2026-12-15)

[Подробен evidence/source map](SECURE-SERVER.md#оригинални-източници). SRT 1314 cues, 90 050 bytes, 00:00:04.600–00:48:09.948; SHA-256 f96d8f33fe7e32208be4c35fe8272e17d89e6de2ff3a58ed10833c13d3e3d8f2. Разграничени са статичен успешен demo, неприключил parameter demo и концептуална OAuth част. Новият код е независим учебен fixture. Изграждането и CI не се подразбират от присъствието на тестовете.
