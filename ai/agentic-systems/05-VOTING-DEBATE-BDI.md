# AA-05 · Voting, Debate & BDI

P1 · [Mario Fusco & Kevin Dubois — A Year of Agentic AI Evolution](https://www.youtube.com/watch?v=nEW0kosJjc8), 15–17, 21–27. Voting demonstrated by writer plus style/originality/engagement critics; aggregate mean and edit loop. Debate and BDI are additional patterns documented in LangChain4j, not all live demos in transcript.

| Pattern | Mechanism | Failure guard |
| --- | --- | --- |
| Voting | independent assessment, explicit aggregate | all named critics, score range, independent oracle |
| Debate | critics see prior round, bounded iterations, judge | convergence is not truth, judge not authorization |
| BDI | beliefs, prioritized achievable desires, committed intentions | preempt at safe boundary, retain/compensate effects |

[DecisionPolicies.sumScores](lab/src/main/java/bg/hristomanov/education/agentic/DecisionPolicies.java) requires three exact dimensions in tenths; 80/85/90 → 255 (mean 8.5). No missing critic silently ignored. [Deliberation](lab/src/main/java/bg/hristomanov/education/agentic/Deliberation.java) supplies prior immutable round history to critics (sequential fixture calls, not actual parallel LLMs), judge and independent oracle. A unanimous wrong answer fails. BDI toy policy chooses higher-priority risk-review desire when risk flag arrives, then returns to quote after resolution. No forced interruption or rollback of live intention, no general BDI executor. [4 tests](lab/src/test/java/bg/hristomanov/education/agentic/DeliberationTest.java).

Bad: two models agree → approve payment. Good: synthesize proposals, independently verify business condition and authorization; disagreement can be an escalation signal. Debate can spread injected instructions, preserve data labels and restrict tools. [Existing review synthesis](../agentic-development/fleet/04-RUBBER-DUCKING.md) is for coding PRs, not debate; [AI evaluation](../evaluation/README.md) for judge calibration.

Decision: independent critics when diverse criteria useful; debate when actual competing hypotheses; BDI when goals change. Not needed for simple classification or deterministic invariant. Benefit exploration, cost more calls, latency, correlated errors. Alternative one approved validator. Proof: bounded synthetic score/position tests; library VotingPlanner/DebatePlanner/BDIPlanner not executed here. [Pattern docs](https://docs.langchain4j.dev/tutorials/agents/).

## LangChain4j advanced runtime extension

[LAR-01–11](langchain4j-runtime/07.md) extends this chapter with actual LangChain4j 1.22.0/beta32 runtime evidence. Original pure teaching policy remains canonical. Scripted inference; tagged cap/recovery limits documented, no live models or new database runtime.

## AI-S45 — secure extraction and fidelity

[AE-13](../evaluation/13-CONSENSUS-STABILITY-MIRROR.md) adds whole normalized record quorum over the full planned roster, including failure/missing accounting and independent source verification. Field voting and agreement alone do not prove truth.
