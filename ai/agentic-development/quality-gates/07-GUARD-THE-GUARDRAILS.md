# AE-GATE-07 · Guard the guardrails

P1 · [Ed Burns — 10 boring reasons why Java is the best ecosystem for agentic development](https://www.youtube.com/watch?v=Qg7Uu_XBvpI), 16–22, 33–35, 44–47 min. During treatment setup, an agent limited SpotBugs to correctness/threading/security; according to author this hid about 120 findings outside the narrower scope. Tool still detected some legacy bugs. During feature work, edits to gate filters registered tests; no observed intentional weakening. The important distinction is scope, not assumed agent motivation.

| Change | Review requirement |
| --- | --- |
| Test inventory/report paths, skips | approved acceptance IDs, fresh reports, no silent reduction |
| Analyzer categories, severity, exclusions, suppressions | exact old/new scope; known fault remains detected |
| POM, build lifecycle, wrapper, dependency coordinates | owner-approved compatibility/provenance; no unrequested changes |
| Workflow/branch rules | protected review, required status, trusted execution identity |
| Diff/ratchet baseline | reviewed base ref and consistent scope |

## Evidence and external enforcement
[Inventory verifier](evidence/verify_test_inventory.py) compares base and candidate manifests; its tests reject same-count replacement and relaxed scope. [Analyzer runner](analyzer-lab/verify_gates.py) expects named failure rather than arbitrary nonzero exit. Existing [SEC CI trust boundaries](../../../spring/security/SEC-03-DEVSECOPS.md) remain canonical for provenance. A PR can modify its own gate/manifest/workflow; therefore candidate self-check is not an immutable independent authority. Protected branch/rulesets with required code owner approval, restricted bypass/permissions and checks on current head are required externally. We do **not** configure live CODEOWNERS/rulesets in this lesson. Example path patterns for real team: /.github/workflows/ and /ai/agentic-development/quality-gates/evidence/ → designated owners; validate effective protection. No secrets to untrusted PR workflows. Use read-only contents and no deploy.

Three layers answer different questions: (1) named inventory and negative controls show the intended tests ran and detect known faults; (2) compare exact Git objects or trusted file hashes to approved revision to detect edits to evidence/build policy; (3) independent required CI, approval and runtime permissions prevent a candidate from controlling its own acceptance. None alone proves semantic correctness. Instructions, an unprotected CODEOWNERS file, or a pinned submodule with candidate-editable gitlink are not sufficient enforcement. First-time verifier installation is a reviewed bootstrap, not existing trusted policy. Do not execute untrusted PR code using pull_request_target with secrets.

Baseline tests: new contract should add names. Intentional rename/removal requires explicit reviewed migration of acceptance policy, not a silent edit to baseline or workflow. Keep separate negative fixtures and prove the rule catches intended defect. No reason to claim all tests meaningful solely from the report. Build report verifier does not verify signature/provenance. For genuine protected checks use trusted code/config from protected base or independent CI service and reviewed update process.

## Decision contract
Кога: high-risk gates, coding agents with write access, legacy baselines. Кога НЕ: block legitimate improvements forever; use documented exceptions with scope/owner/expiry. Gain: confidence in unchanged control semantics; cost: owner review and baseline maintenance. Alternative: human review of gate files plus one negative control on important invariants. Proof: parser baseline/negative tests and isolated runner; actual merge protection is external policy, not guaranteed by this module.

[Contribution governance](../../decision-engineering/scale/04-CONTRIBUTION-GOVERNANCE.md); [GitHub CODEOWNERS](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/about-code-owners); [rulesets](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/available-rules-for-rulesets).

[ACA-07 protected Git objects](../../agentic-systems/clean-architecture/07-PROTECTED-TESTS-MIGRATIONS.md) adds actual disposable Git repository tests for unchanged existing test source, manifests, build/gate configuration and versioned migrations. The scoped checker is loaded from the reviewed PR base after bootstrap; candidate-controlled workflow and external branch protection are distinct trust boundaries.

[CAH-07](../coding-harness/07.md) applies these principles to trusted probes and an actual ArchUnit bytecode sensor; [AOG-12](../architecture-observability/12.md) applies them to architecture contracts and Git base-policy checks. ACA-07 retains migration-specific checks and the distinction from Flyway validation.

## AI-S41 — residual boundary controls

[AS-SBX-09](../../security/sandbox/09-RESIDUAL-ATTACK-PATHS.md) extends exact-head review with Git metadata and isolated artifact admission; existing CI guard remains canonical.

## AI-S44 — deterministic architecture drift

[AOG-13](../architecture-observability/13.md) adds real FreezingArchRule store creation, read-only admission and reviewed shrink-only behavior; equal-count replacement is rejected. External baseline/rule ownership remains mandatory.

## AI-S49 — shared responsibility and incident-derived controls

[AS-01](../../security/01-THREAT-MODELING.md) adds actual disposable Git direct-child base/head checks including agent instructions, IDE settings, MCP configuration and CI definitions; deny unknown paths and mode changes by default. Configuration is part of the authority boundary, not a harmless code change. Effective global/host/plugin settings may live outside the repository; enforce protected policy and review externally. The fixture never executes a candidate, changes real IDE settings or configures GitHub rulesets.
