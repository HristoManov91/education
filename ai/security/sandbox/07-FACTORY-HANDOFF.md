# AS-SBX-07 · AI Factory, approved design and artifact handoffs

P1 · [Jean-Laurent de Morlhon — A Fleet of AI Agents, Each in Its Own Sandbox](https://www.youtube.com/watch?v=mnoUXIT4nMY), 14:40–20:05. Internal Docker AI factory: design dialogue and documents, human comments/review, PM agent decomposes tickets, implementers in separate sandboxes, automated review then human PR approval. Author describes usually ~4–5 parallel agents; examples with 15 tickets are illustrations, not benchmark. Most human time in design review in author's experience. Artifacts (documents/code) matter when execution is unattended. No implication that logs/provenance may be discarded.

```mermaid
flowchart LR
  I[Human intent] --> D[Design artifact]
  D --> H[Owner-approved revision]
  H --> T[Task contracts / DAG]
  T --> S1[Sandbox A]
  T --> S2[Sandbox B]
  S1 --> R[Receipt and independent evidence]
  S2 --> R
  R --> C[CI and exact-head review]
  C --> M[Authorized integration]
```

Reuse [TaskFleet](../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/fleet/TaskFleet.java), not second scheduler. Before start verify sandbox admission; before tool invocation host credential grant; before reportCandidate validate received artifact receipt; before merge verify actual diff/head/base, independent review and CI. A hash binds bytes, not source identity or content correctness. Record trusted task ID, producer and receiver, approved design version, head, digest, classification, bounded size; no execute/authorization from artifact text. Verify exact immutable bytes used (avoid TOCTOU), authenticity/provenance and safe archive paths externally. Stale head/design invalidates receipt. Sensitive classification cannot be downgraded by model; human-approved declassification separate. [ArtifactHandoff](../lab/src/main/java/bg/hristomanov/education/aisecurity/sandbox/ArtifactHandoff.java), [5 independent tests](../lab/src/test/java/bg/hristomanov/education/aisecurity/sandbox/ArtifactHandoffTest.java). Synthetic metadata from trusted caller, not signature validation or distributed scheduler wiring. Handoff acceptance is prerequisite, not merge authority.

Operational checklist: bounded WIP/cost; explicit per-task policy; checkpoint/lease, revoke on terminal failure, reconcile unknown in-flight calls; artifact access audit, no raw secret logs; review design before fanout, small PRs, preserve test names. PostgreSQL/Oracle distributed lease persistence only design, see [AE-FLEET-08](../../agentic-development/fleet/08-DELIVERY-LOOP.md). For system use exact current state not stale handoff; [existing handoff](../../agentic-development/HANDOFF-AND-RESUME.md).

Decision: useful for repeated scoped tasks, not unresolved business decisions or unsafe automation. Gain clear ownership and bounded blast radius; cost coordination/review/policy/attestation. Alternative sequential read-only planning and trusted CI. Proof: offline artifact guard + existing scheduler, no actual factory rollout.

## AI-S41 — residual boundary controls

[AS-SBX-09](09-RESIDUAL-ATTACK-PATHS.md) adds actual Git tree/blob promotion and protected metadata negative controls.
