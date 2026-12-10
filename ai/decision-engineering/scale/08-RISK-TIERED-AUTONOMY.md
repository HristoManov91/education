# AE-SCALE-08 — Risk-tiered autonomy and engineering accountability

P1 · **TEAM-RISK-AUTONOMY**. AI-S42 — [Bert Jan Schrijver, Software engineering in the age of AI agents: who's in control?](https://www.youtube.com/watch?v=Z64CjgCO5gk). [Source map](accountability-lab/SOURCES-AND-EVIDENCE.md) · [Executable contracts](accountability-lab/SPECIFICATION.md).

## Control and accountability

The speaker asks who can identify the agent that changed a repository and the person who decided the change was good enough (02:30–04:06). Generation is not approval; a plausible result is not proof. His greenfield dice, photo booth, plasma and study-app anecdotes (05:05–08:10) deliberately omit most production responsibilities. They are not benchmarks for maintained backend applications. Keep intent, architecture, access, independent verification and human accountability.

Capability (what must the software do, including nonfunctionals), acceptance (what counts as done), and evidence (what demonstrates acceptance) are the lecture's three controls (14:26–15:26). We add execution boundaries: what may the agent reach, change and spend, and when must it stop even if not done? [ACT-02](../../agentic-development/agent-control-theory/02.md) owns testable intent; [CAH-01](../../agentic-development/coding-harness/01.md) and [CAH-07](../../agentic-development/coding-harness/07.md) own independent verification and protected tests. Loop engineering (12:05–14:26) is controlled iteration, not a second workflow engine. A stop condition is not a permission grant; a candidate must not weaken its own acceptance oracle.

## Traffic-light model (34:01–34:36)

| Risk | Lecture principle | Our conservative teaching adaptation |
| --- | --- | --- |
| GREEN | Low impact, cannot reach anything serious | Bounded local edits and verification; automated candidate review allowed; accountable human still reviews/accepts exact candidate before integration |
| YELLOW | Agent implementation, human review | Additional independent named human reviewer; no unreviewed integration |
| RED | Money, security, privacy, serious consequences: no agent changes or very strict supervision | Read-only planning; human implementation, separate owner authorization and independent specialist review before integration |
| UNKNOWN | Not explicitly a fourth tier in lecture | Hold execution and acceptance until authorized classification; do not silently map to green |

Classification follows impact, actual permissions, data classification and reversibility, not file extension or developer seniority. A doc can disclose private data; a one-line configuration change can remove a security boundary. A sandbox does not turn a red operation green. Our fixture is stricter than the speaker's low-risk autonomous scenario. It prohibits autonomous release at every tier. Organizations may choose a different reviewed policy with independent enforcement and incident obligations.

Use trusted task facts (including an explicit assessed/unknown state), immutable policy revision, allowed paths and actor identities. Determine risk externally. A model-proposed risk label is advisory and cannot decrease permissions. On newly discovered higher-impact facts, reclassify, stop old authorization, invalidate stale evidence and obtain a new decision. Unknown is not a score to average away. Keep authorized routes and explicit per-tier budgets separate; reuse [AE-SCALE-05](05-BUDGET-ENFORCEMENT.md), [AS-SBX-08](../../security/sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md) and [ACT-06](../../agentic-development/agent-control-theory/06.md). The lab models decision admission, not a sandbox, IAM server, deployment system or distributed budget ledger.

## Provenance and review

```mermaid
flowchart TD
 S[Approved spec and trusted risk facts] --> P[Exact policy and capability budget]
 P --> A[Authorized execution or human-only path]
 A --> C[Candidate Git head]
 C --> E[Independent tests and exact-head evidence]
 C --> R[Responsible engineer self-review]
 E --> H[Separate approval / risk-specific reviewer]
 R --> H
 H -->|missing/stale evidence or changed risk| X[Hold or reauthorize]
 H -->|all criteria satisfied| Y[Eligible for integration review]
```

Record task ID, approved specification and policy digest/version, risk decision, actual execution runtime/model version or human-only marker, candidate base/head and changed paths, independent CI receipt, responsible engineer and review/approval decisions. Identify which facts come from trusted orchestration/CI/authentication and which are only agent statements. A Git author line or co-author trailer is not authentication; a SHA binds content, not human understanding. A new head invalidates exact-head evidence; regenerate relevant evidence and obtain renewed review. Reviewers must have actual assigned authority. The responsible engineer should be able to explain and maintain the change, not merely repeat generated prose.

[Oxide RFD 576](https://rfd.shared.oxide.computer/rfd/0576/) emphasizes self-review before peer review and preserving incremental review rather than wholesale regeneration. Our gate requires self-review and independent human review on yellow/red, and binds receipts to the exact candidate. The fixture's reviewer metadata is synthetic trusted input; it does not establish a real person's identity or comprehension. A human-review checklist remains manual ([XP-09](../../agentic-development/extreme-programming/09.md), [XP-10](../../agentic-development/extreme-programming/10.md)). For third-party contributions verify current upstream rules instead of assuming all communities accept generated changes.

## Provider continuity and learning (34:40–42:14)

A provider or model can become unavailable independently of our service. Versioned specs, portable skills, an approved fallback tested against the same criteria, independent logs and human-operable recovery reduce dependency. Never fall back to an unauthorized endpoint or send restricted data because the preferred model is down. Reuse [AE-SCALE-06](06-MODEL-ROUTING.md). The speaker's named incidents, costs and vendor claims are not independently reproduced here.

Preserve deliberate debugging, design, boundary prediction, operations and paired teach-back for junior engineers. Delegating mechanical work can help; delegating comprehension and responsibility cannot satisfy an ownership contract. Do not rank people by generated code or number of accepted AI suggestions. Start with a low-risk bounded pilot, then scale only on measured useful outcomes ([AE-SCALE-07](07-COMMUNITIES-METRICS.md)).

## Practice

[Risk and provenance lab](accountability-lab/README.md): evaluate synthetic cases and trusted evidence receipts; actual disposable Git verifies changed paths and revision binding. [Pilot worksheet](accountability-lab/PILOT.md). No new database runtime; use the existing PostgreSQL/Oracle migration, permission and transaction material for real persistence risks. No production permissions or automatic merge.

## AI-S48 — governed software factory

[AGW-10](../../agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) adds a concrete OPA policy and exact-head eligibility for reviewed low-risk candidates with project/task opt-in. ELIGIBLE never writes Git; a separate trusted human integration observation advances the fixture queue. Medium-risk manual record is distinct from auto-merge eligibility.

## AI-S49 — shared responsibility and incident-derived controls

[AS-01](../../security/01-THREAT-MODELING.md) adds the three lecture stakeholder roles plus platform/security and independent assurance/incident ownership. Each mandatory control needs a named accountable owner, independent current evidence and incident action. A new revision or quarantine invalidates the previous assessment. Synthetic receipt admission does not prove operational recovery or legal liability.
