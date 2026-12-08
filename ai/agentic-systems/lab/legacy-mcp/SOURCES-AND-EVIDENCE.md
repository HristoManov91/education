# AI-S37 · Sources and evidence

[No Country For Old APIs: Wrapping legacy Java services as MCP tools without rewriting them](https://www.youtube.com/watch?v=a5cQAl0g2AM), Željko Kozina, 7 October 2026 at [Devoxx Belgium](https://m.devoxx.com/events/dvbe26/talks/16426/no-country-for-old-apis-wrapping-legacy-java-services-as-mcp-tools-without-rewriting-them) (official schedule checked). Exact supplied English auto-generated SRT reopened 2026-12-08: 54,610 characters, 814 cues, 00:00:03.274–44:31.560. Captions misrecognize GraphQL, GATool, MCPJam, Promptfoo, Keycloak and SOAP/WSDL. Paraphrase, not full transcript.

| SRT range | Source claims and demonstration | Placement |
| --- | --- | --- |
| 00:03–05:50 | Stable old APIs, developer/business tension, BFF and GraphQL proposal | AA-17 |
| 05:50–10:04 | PetClinic Spring GraphQL, typed query/mutation, selected fields, GraphiQL | AA-17 |
| 10:04–17:00 | MCP/in-process, tool contract mapping, auto-generated 5 reads/5 writes, Inspector, MCPJam | AA-18 |
| 17:00–21:10 | Curated files, missing owner fields, telephone length, invented required birth date | AA-18 |
| 21:10–25:06 | Promptfoo, no-tool, tool+arguments+answer, accidental three writes corrupt later read cases | AA-18, AE-06/08 |
| 25:06–28:52 | Antwerp live SOAP dog zones; expensive selected field, two services | AA-17 |
| 28:52–33:18 | Keycloak baseline and extra write scope, denied read-only user then permitted write user | AA-18 |
| 33:18–37:29 | ~274 operations, ~111k tokens, schema search/introspection/execute, lexical/embedding and validate-only | AA-19 |
| 37:29–44:31 | Live multi-API questions, varying model results, curated vs dynamic and restricted override | AA-19 |

Follow-up references: [GATool v0.1.0 README](https://github.com/api-agent-bridge/gatool/blob/v0.1.0/README.md), [tagged POM](https://github.com/api-agent-bridge/gatool/blob/v0.1.0/pom.xml), [released MCP starter](https://central.sonatype.com/artifact/io.gatool/gatool-mcp-spring-boot-starter/0.1.0), [Spring GraphQL controllers](https://docs.spring.io/spring-graphql/reference/controllers.html), [GraphQL September 2025](https://spec.graphql.org/September2025/), [Promptfoo deterministic assertions](https://www.promptfoo.dev/docs/configuration/expected-outputs/deterministic/), [OWASP GraphQL](https://cheatsheetseries.owasp.org/cheatsheets/GraphQL_Cheat_Sheet.html), [Keycloak docs](https://www.keycloak.org/documentation). Tagged GATool docs and POM inspected; no claim that conference demo used precisely this release. In-process vs MCP validation/security difference and legacy stateless protocol are tag-specific. GraphQL != necessarily CQRS; batch mapping, independent DB effects, explicit allowlists and timeout/idempotency are teaching extensions.

The original PetClinic demo branch, live Antwerp/Eurostat APIs, original benchmark and model results have not been independently replayed. All data synthetic; no production API, real personal data or paid inference. The lab README and CI define actual evidence boundaries. No new Oracle runtime or full MCP conformance claim.
