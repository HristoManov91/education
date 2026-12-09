# AE-FLEET-04 · Independent multi-model critique and evidence synthesis

P1 · [Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg), 10:53–12, 14:10–14:35, 43:16. Author uses strong workhorse, other models for difficult audit, smaller for fast simple tasks. Later [BootUI rubber-duck skill](https://github.com/jdubois/boot-ui/blob/main/.github/skills/bootui-rubber-duck/SKILL.md) specifies three distinct models, stateless briefs, read-only critics and evidence reconciliation. Model names are not permanent recommendations.

```mermaid
flowchart LR
  A[Exact spec and diff] --> B[Critic A]
  A --> C[Critic B]
  A --> D[Critic C]
  B --> E[Independent evidence]
  C --> E
  D --> E
  E --> F[Verified blockers and follow-ups]
```

Send same minimal authorized brief: goal, exact head, relevant files and constraints, expected cases, CI reports. Critics don't see each other; no unapproved external data transfer; all read-only. Consolidate by invariant/location key, deduplicate per reviewer, verify each against source/repro. Consensus is triage, not proof. One confirmed severe defect blocks despite disagreement; unresolved evidence is not green. Require completion of expected critics and owner review externally. No "AI voted approve"; findings based on changed head are stale.

[ReviewSynthesis](../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/fleet/ReviewSynthesis.java) and [5 fixtures](../../decision-engineering/lab/src/test/java/bg/hristomanov/education/ai/fleet/ReviewSynthesisTest.java) implement grouping, stale-head rejection, independent adjudication and severity gating. Adjudication is trusted input (not a proof engine); max reported severity conservative; owner must reconcile severity/evidence. No model calls, no assertion of reviewer independence or live benefit.

## Decision contract
Кога: complex design/security/migration decision. Кога НЕ: trivial mechanical changes or prohibited data. Benefit: diverse hypotheses; cost: time, token budget, common bias/false positives. Simpler: independent human reviewer and targeted test. Proof: one verified critical finding beats two rejected claims; [existing review capacity](../../decision-engineering/scale/03-REVIEW-CAPACITY.md).

## AI-S39 — cognitive ownership extension

[XP-09](../extreme-programming/09.md) shows why repeating a false asynchronous finding in separate sessions is not evidence; use actual runtime negative controls.

## AI-S43 — extension lifecycle

[BBA-16](../build-the-builder/16.md) uses behavioral skills (uno-reverse, parallel, Grill Me) as the speaker's examples. Multiple critics sharing a model or context do not automatically provide independent evidence.
