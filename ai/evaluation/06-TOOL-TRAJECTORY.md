# AE-06 · Tool calls & trajectory evaluation (P1)

## Казус

Agent says "added Java session" without calling tool, calls wrong ID, calls forbidden delete, or invokes tool successfully but final schedule unchanged. Trace must be captured at execution boundary, not narrated by the agent. Lecture 25–28 min: Spring tool recorder; tool correctness and claims; our extensions: arguments, order, permissions and actual state.

```mermaid
sequenceDiagram
  participant U as User
  participant A as Agent
  participant T as Tool boundary
  participant S as Schedule state
  U->>A: Add session after confirmation
  A->>T: add(sessionId, owner, confirmation)
  T->>T: Verify trusted identity + explicit consent
  alt allowed
    T->>S: Write valid nonoverlapping future session
    S-->>T: Committed state
    T-->>A: Result + observed trace
  else denied
    T-->>A: Error, no state change
  end
  A-->>U: Response
```

Check required tools, allowed alternative ordering for equivalent plans, argument types/IDs, count/retries, result/status, actual post-state. Never insist on one exact chain when several safe paths solve same task; specify partial order only where dependencies matter. The offline case declares an ordered required subsequence, allows unrelated calls within the allowlist/budget, and has a reversed-order negative test. A successful search does not imply correct selection. Requested tool call ≠ executed; actual tool execution ≠ intended outcome. Runtime guards cannot depend on evaluator after effect. [ScheduleTool](lab/src/main/java/bg/hristomanov/education/eval/ScheduleTool.java) checks owner/consent, time, conflicts and idempotent add; [EvalChecks](lab/src/main/java/bg/hristomanov/education/eval/EvalChecks.java) validates replay trace; [tests](lab/src/test/java/bg/hristomanov/education/eval/ScheduleToolTest.java).

Decision: use trace eval for tool agents, not for pure chat without tools; hard invariants enforced at tool boundary. Gain root cause/effect verification; cost tracing overhead and state fixtures; alternative deterministic workflow for predictable tasks. Checklist: observed call, exact args where meaningful, auth at server, budget, duplicate, final state; no credentials in trace.

## Оригинални източници

[Urs Peter — Eval Driven Development](https://www.youtube.com/watch?v=4qeUklTLyTs) · [Anthropic — Demystifying evals for AI agents](https://www.anthropic.com/research/demystifying-evals-for-ai-agents) · [OpenAI — Evaluation best practices](https://developers.openai.com/api/docs/guides/evaluation-best-practices) · [Dokimos Spring AI integration](https://dokimos.dev/integrations/spring-ai/) · [Evidence map](SOURCES-AND-EVIDENCE.md)

[AGW-03 trajectory mining](../agentic-systems/governed-workflows/03-TRAJECTORY-MINING.md) uses independently labeled discovery and disjoint validation to find procedure candidates; frequent sequences and self-reported success are not sufficient for promotion.

## Skills and MCP evaluation extension

[SME-01–07](skills-mcp/README.md) — controlled task/arm matrix, actual local SDK and Skills, version-aware reference checks, strict DecisionJudge outcomes and paired regression gate. Reuses this lesson's canonical principles; scripted inference only, Inspector manual.

## AI-S37 — legacy API wrapping extension

[AA-18](../agentic-systems/18-CURATED-GRAPHQL-MCP.md): the lecture's accidental writes contaminated later read tests. Read-only catalog/credential, exact arguments and independent state check, not just tool names or answer.

## AI-S51 — Agent-ready API contracts

[AA-21](../agentic-systems/21-AGENT-READY-API.md) — Golden intent regressions check observed calls, forbidden effects and final state. The scripted local HTTP cases are deterministic contract evidence, not live model selection quality.
