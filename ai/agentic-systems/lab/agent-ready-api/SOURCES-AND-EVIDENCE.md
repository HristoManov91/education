# AI-S51 — Source and evidence map

[Horacio Gonzalez — Wrap, Reshape, or Redesign: Retrofitting Your APIs for a World of Agents](https://www.youtube.com/watch?v=ymLlOAB8h_c), Devoxx Belgium 2026. [Speaker deck](https://noti.st/lostinbrittany/bxObJc/wrap-reshape-or-redesign-retrofitting-your-apis-for-a-world-of-agents). Exact supplied auto-caption SRT reopened 2026-12-10: 61,529 UTF-8 bytes / 61,529 decoded characters, 881 cues, 00:00:01.964–47:37.480, SHA-256 a5af95adfafee0f3841b8288e53d0882a65bc13ee934d9305117b24175be6fbb. Auto transcription variants include "NCP", "complexion" (completion), "delayed" (delete), and synchronous/asynchronous ambiguity. Use context and RFC 9110 for async clarification. No transcript committed.

| Approx. time | Speaker observation | Placement / independent evidence |
| --- | --- | --- |
| 01:53–06:57 | Java env change accepted but runtime not restarted; four hidden questions | AA-21 semantic contract; desired/effective real HTTP fixture |
| 08:45–12:18 | Per-capability wrap/reshape/redesign | SemanticContracts; explicit exclusion |
| 12:18–19:52 | Wrapper and Code Mode search/execution | AA-19, typed read plan; no generated-code runtime |
| 19:58–27:58 | Seven atomic diagnostics, intent-oriented composite, Postmark | Actual seven local HTTP reads, dependency root then six independent leaves; not original service |
| 28:59–34:32 | Unlink vs destruction; prepare/inspect/execute and impact/backup | Real PG plan + explicit independent approval and version recheck (our design extension) |
| 34:32–38:10 | Safer architecture, async operation handle/status, excluded billing capabilities | Real HTTP 202 and scoped poll; simulated worker, unknown hold |
| 39:13–44:30 | Tool descriptions and behavioral test matrix | Scripted prompt/trajectory cases, no model |
| 45:17–47:37 | Recap, reShapr | Version-pinned manual example and actual local fixture |

Speaker reports two of seven harness/model cases selected destructive operation rather than unlink, and describes empirical benefits of composite tools/descriptions. Small noncontrolled observations; not independently reproduced rates or proof of a universal 80%/20% result. Our fixed test corpus intentionally does not recreate real resource destruction.

## Primary references checked on intake

- [Cloudflare MCP README](https://github.com/cloudflare/mcp/blob/main/README.md): later moving snapshot describes 2,594 operations, 1,170,523 full schema tokens vs about 1,100 for three Code Mode tools. The talk describes two functions and roughly 1k tokens; distinguish versions, upfront definition cost from complete task cost. No independent tokenizer or model benchmark.
- [Clever Cloud sample MCP server](https://github.com/CleverCloud/mcp-simple-server): speaker's search/doc/execute example; actual generated JS execution not implemented here. Existing AA-19 and sandbox modules retain canonical technical boundaries.
- [Postmark July 14 2026 update](https://postmarkapp.com/updates/type/labs): v2.0 composite diagnoseDelivery checks suppression, history and bounce evidence. No external email or test of claimed rates.
- [Guo et al., Learning to Rewrite Tool Descriptions for Reliable LLM-Agent Tool Use](https://arxiv.org/abs/2602.20426): specific Trace-Free+ evaluation of description rewriting, not a universal improvement. The previously examined StableToolBench multi-step comparison reports 33.5% vs 44.6% for a defined teacher-forced protocol. Do not reproduce as autonomous production benchmark; paper version/model/harness/protocol matter. In our lab no inference, only hand-scripted behavior/effect assertions.
- [RFC 9110 202 Accepted](https://www.rfc-editor.org/rfc/rfc9110.html#section-15.3.3), [MCP tool hints explanation](https://blog.modelcontextprotocol.io/posts/2026-03-16-tool-annotations/): processing acceptance and tool annotations do not guarantee completion or security.
- [PostgreSQL 17 locking](https://www.postgresql.org/docs/17/explicit-locking.html), [application consistency](https://www.postgresql.org/docs/17/applevel-consistency.html), [Oracle 19c SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html): actual JDBC PG fixture, Oracle manual only; parent-lock protocol requires participating writers.
- [reShapr 1.1.0 exact tag commit](https://github.com/reshaprio/reshapr/tree/bd55008a322e56f7d2dac7e96cadc7211e5c09a9) checked root POM and Compose; [docs](https://reshapr.io/docs/), [CLI reference](https://reshapr.io/docs/references/cli-commands/). Current docs already show later release details; pinned source not "latest" claim. Upstream Compose uses nightly and developer defaults; manual exercise does not run that file unmodified. No real gateway execution; independent local fixture only.

The implemented examples are independent; no original demo source copied, no vendor API, arbitrary generated code, production backup/deletion or live model. CI must demonstrate observed 26 Java HTTP, 13 PG JDBC and four local fixture tests; existing general approval, GraphQL discovery, evaluation, quotas and MCP Tasks remain canonical.
