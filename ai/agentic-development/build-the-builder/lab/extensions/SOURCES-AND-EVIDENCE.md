# AI-S43 — source and evidence

[Daniela Petruzalek — State of Agentic Coding](https://www.youtube.com/watch?v=nHRSwiFNQ9E); [Devoxx 2026 slides](https://speakerdeck.com/danicat/devoxx-2026-state-of-agentic-coding); [demo companion](https://github.com/danicat/devoxx2026). Exact supplied auto-generated SRT reopened 2026-12-09: 88,276 characters/bytes, 1,343 cues, 00:00:03.274–48:01.433. Caption errors include Antigravity, agentic, skill, harness and agentapi. Approximate time ranges.

| Time | Conference observation | Placement |
| --- | --- | --- |
| 02:00–05:50 | Seven stages, trust and experience | BBA-15; AS-SBX/AE-SCALE |
| 05:50–10:00 | Code-first, agent-first, headless; SDK mention | BBA-15; BBA-01/05 |
| 10:00–15:35 | Conversational prompts, Grill Me, repeated prototypes, plan mode and certainty | BBA-15; SDD |
| 15:35–20:30 | Lean rules; context rot and version drift | BBA-15; instruction layers |
| 20:30–24:10 | Hooks and MCP vs skills/scripts | BBA-15; protected gates |
| 24:10–33:00 | KungFu discovery/JIT, skill categories | BBA-15 |
| 33:00–39:00 | Dynamic subagents, behavioral skills, ten critics, tool output pagination | BBA-16 |
| 39:00–45:30 | Antigravity sidecar, Paint Studio, artifacts and conversation ID | BBA-16 |
| 45:30–48:01 | Plugin v1, custom extensions, personalization | BBA-15 |

Reopened [rules](https://github.com/danicat/devoxx2026/blob/main/02-rules/GEMINI.md), [skill demo](https://github.com/danicat/devoxx2026/blob/main/05-skills/README.md), [review demo](https://github.com/danicat/devoxx2026/blob/main/06-subagents/README.md), [sidecar demo](https://github.com/danicat/devoxx2026/blob/main/07-sidecars/README.md) and [plugin reference](https://github.com/danicat/devoxx2026/blob/main/08-plugins/README.md). No hooks/MCP/plugins live demo in companion; the stage game's and reviews' final quality not established. [KungFu README](https://github.com/danicat/kungfu), [Paint Studio](https://github.com/danicat/agy-paint-studio) are evolving repositories; inspect/pin exact version before any actual execution. Do not install their scripts into a personal agent for this exercise.

Independent references: [Agent Skills](https://agentskills.io/specification); [discovery draft 0.2.0](https://github.com/cloudflare/agent-skills-discovery-rfc/blob/main/README.md); [Agent Plugins 1.0.0](https://agent-plugins.org/specification), official local schema copies recorded separately; [MCP Skills beta extension](https://skills.extensions.modelcontextprotocol.io/specification/beta/skills), [MCP Apps](https://apps.extensions.modelcontextprotocol.io/api/documents/overview.html). The published plugin core is distinct from the discovery draft and separately versioned MCP extensions. No full implementation of any external vendor runtime; source study of original tools only. Dynamic planner, digest approval, instruction release policy, local session bridge and process manager are independent adaptations. No claims of actual measured token savings, model quality, security certification or autonomous productivity. CI determines executed evidence.
