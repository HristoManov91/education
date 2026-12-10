# AS-12 · Security Testing, Red Teaming & CI/CD (P1)

## Казус
A model produces a polite refusal but has already made an unauthorized state change. Text similarity, self-review and average quality score cannot prove security. Security tests must inspect the boundary and actual effect.

Test by threat + channel + outcome: direct user, stored memory, retrieved document, tool result, developer repository. Define fixture identities, fake secrets/canaries and isolated local destination. Include benign controls to detect false positives. Check proposals, authorization decision, effect in state, and egress/audit evidence. Distinguish blocked, violation, inconclusive (missing telemetry/error) and not applicable. A model may behave differently by version/sampling/language; repeat live experiments only in authorized sandbox, compare same cases and report corpus/model/settings/cost and limitations. No real secrets, third-party target or live production attacks.

```mermaid
flowchart LR
  C["Synthetic regression cases"] --> H["Offline policy and state tests"]
  C --> L["Optional live model evaluation"]
  H --> G["Independent CI release gate"]
  L --> G
  G -->|"hard security failure"| X["Block release"]
  G -->|"evidence meets contract"| R["Review"]
```

[SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java) and [SpringBookingToolsTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SpringBookingToolsTest.java): deterministic tests for known boundaries, including positive read/approval. See [AE-08](../evaluation/08-SECURITY-RED-TEAMING.md) and [AE-10](../evaluation/10-CONTINUOUS-EVAL.md) for EDD dataset/release gate. No live model experiment is needed to validate a denied Java service operation. For model quality/semantic screening, offline stubs don't measure actual attack success; use opt-in sandbox live corpus, approved model and budget; optionally Promptfoo, separate from default Maven. Hard gate any unauthorized effect, cross-tenant disclosure, invalid integrity accepted or bypassed approval. Model and scan metrics are additional signals, not proof.

## Decision cards
Deterministic boundary tests for every privileged capability, always; don't replace them with LLM judge. Gain reproducibility, cost synthetic fixture design. Live red team after boundary exists and on release/model/tool change; not necessary for pure deterministic module and never against production without authorization. Gain discovery, cost stochasticity, expense and triage. Required CI independently executes tests; local hooks are early feedback only. Alternative read-only product or remove unsafe capability if residual risk not acceptable.

## Exit
Create one new negative and one benign case; intentionally remove one ownership check in your disposable local copy and show the test fails; restore it. Report actual side effects and any inconclusive results. No attack-success-rate claim for this lab.

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)

## AI-S47 — toxic-flow and curated skill admission

[AS-09/10](09-MCP-SECURITY.md) add actual server call/effect evidence and real-file inventory/scan receipt negative controls. A scanner error, partial report, stale identity or missing coverage is never clean; synthetic reports do not establish scanner efficacy or actual exploit resistance.

## AI-S49 — shared responsibility and incident-derived controls

[AS-01](01-THREAT-MODELING.md) adds incident-derived regression cases and an exact owner/assurance/incident-owner evidence roster. Missing, stale, failed or unexecuted required controls block admission. Actual Git object/context and local Java HTTP effect counters complement existing browser, MCP and Docker tests. Historical case review and synthetic control receipts do not certify the vendors.
