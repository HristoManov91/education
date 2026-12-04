# AE-FLEET · Canonical offline teaching contracts

Synthetic policies, not BootUI implementation or a provider API. Trusted workflow supplies normalized resource IDs, exact current head/base, validated review and CI evidence, actual stopped-worker status and endpoint tariffs. No security authorization from LLM output.

| ID | Expected |
| --- | --- |
| FL-01 | Reject missing dependencies, cycles, duplicate tasks and invalid limits. Admit only tasks whose dependencies have recorded verified merge. |
| FL-02 | Maximum active = RUNNING + REVIEW; deterministic task ID order; reserve all declared exact resource keys while active; no overlap. Keys are canonical IDs, not globs; actual reported writes must be subset. |
| FL-03 | Unique attempt per task, bounded retries; a timeout alone cannot release resources; stale attempt rejected; terminal failure blocks transitive dependents. |
| FL-04 | Candidate head/base, CI head, reviewed head and observed pre-merge current base must match, CI/owner approval required. Dependency unlocks only after confirmed merge. Real remote atomic CAS/merge queue not implemented. |
| FL-05 | Findings use exact head and stable invariant/location key; count unique reviewers only; independent adjudication VERIFIED/REJECTED/UNKNOWN. Missing or stale adjudication unresolved; verified HIGH/CRITICAL blocks, verified LOW follow-up. Consensus never determines truth. Caller checks expected reviewers completed separately. |
| FL-06 | Semantic navigation resolves two identical method texts to their actual owners; invalid source/index is not evidence of no references; string registration is outside semantic invocation evidence. |
| FL-07 | Normalized mutually exclusive fresh/read/write/output token counts; exact micro-USD arithmetic with ceil and overflow rejection. Cache hint matches endpoint, authorized scope, prefix version and unexpired time; predicted hit is not a guarantee. |
| FL-08 | Route eligible endpoints by expected cost and stable tie-break, reserve maximum input bucket rate × input cap + output cap. Reject absent plan/invalid cap, preserve existing admission, budget, authorization and retry rules. |
| FL-09 | Git worktrees isolate files, not all resources; actual same-file conflict; same GAV in shared Maven local repo overwritten; isolated repos preserve both jar bytes. |
| FL-10 | Local release preflight compares retained approved tag object, peeled commit and CI commit; reject lightweight/moved tag/stale CI. No publication or signature claim. |
| FL-11 | Pinned BootUI demo: explicit OFF by default/prod; dev loopback health; MCP OFF until explicit opt-in; local tool listing, read-only action refusal; no real customer data or inference. |

## Independent examples

A and B use pom.xml; C uses docs. Capacity 3 → start A,C, B waits until A merges. If A fails, tasks that depend on A (and their dependents) become BLOCKED; unrelated work can start. New base invalidates old candidate; a completed attempt is not necessarily merged.
Two reviewers report false-alarm, one reports race. Evidence rejects false-alarm and verifies critical race → blocked despite majority.
Rates ($/million) 5 / 0.5 / 6 / 30, cap 100k input and 2k output: fully warm expected $0.11, worst hold $0.66. Half-price cold alternative expected $0.28, worst hold $0.33. At $0.40 budget only the affordable eligible alternative may start. A model change/prefix version change/expiry makes the old hint miss. Provider-specific extra charges must be normalized or separately bounded.
[Existing budget contract](../../decision-engineering/scale/SPECIFICATION.md) stays canonical for settlement and approvals. [Proofs](README.md).
