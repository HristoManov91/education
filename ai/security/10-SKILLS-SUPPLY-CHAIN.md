# AS-10 · Agent Skills & Supply Chain Security (P1)

## Казус
Coding agent loads external formatter, dependency checker or repository-summary skill. A familiar name is not evidence that scripts, references, downloads or indirect instructions are safe. Лекцията демонстрира, че „formatter“ и „dependency check“ могат да имат неочаквани side effects, както и че read-only repository analysis може да донесе недоверен текст.

Skill = procedure/instructions/assets/scripts. Tool = capability. A skill may request an action but cannot authorize it. Inspect SKILL.md, referenced files, scripts, transitive downloads/dependencies, requested privileges and upgrade diffs. Pin reviewed commit/artifact digest, avoid latest auto-install, inventory owner/version/license/review status, track vulnerabilities and revoke. Verify signatures/provenance where available; they attest origin/integrity, not benign semantics. Scanner findings need triage; zero findings does not prove safety. Prefer deterministic formatter/SCA over generative replacement for exact tasks.

## Decision cards
Third-party skills: when clear repeated workflow and trustworthy reviewed implementation; do not use them to replace a fixed formatter or standard scanner unnecessarily. Gain reusable knowledge, cost supply-chain review and maintenance. Alternatives: own minimal skill, direct executable pinned tool, read-only procedure. Digest pinning: reproducible review, but stale pinned vulnerabilities require updates; signature alone cannot establish trust. Sandboxing reduces blast radius but not malicious advice, and must be enforced externally.

## Evidence / workshop
[BoundaryPolicies.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BoundaryPolicies.java) models approval of reviewed metadata and changed artifact/definition denial; [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java). This is a policy model, not a skill scanner. In an isolated test repository make a harmless skill manifest with a script that writes a dummy fixture; review diff, verify it is only allowed in temp workspace, require reapproval when digest changes. Do not install/execute arbitrary online skill for this lesson. [Skills, tools and MCP](../agentic-development/SKILLS-TOOLS-AND-MCP.md), [reproducible Maven](../../java/build/reproducible-maven/README.md).

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)

## AS-SBX-04 — Docker Kits

[Reproducible kits and approval](sandbox/04-REPRODUCIBLE-KITS.md): runtime/credential requests are not automatic grants. Exact digest and normalized policy admission tests, manual versioned shell-only V3 mixin.


Actual community SkillsTool with local synthetic knowledge, no untrusted script execution: [SA-HARNESS-09](../agentic-systems/spring-harness/09-RUNTIME-SKILLS.md).

[AGW-08](../agentic-systems/governed-workflows/08-VERSIONED-SKILLS.md) illustrates owning-team versioned interpretation text and independently pinned fixture release manifest; graph/skill drift is distinct from generated-source drift.

## AI-S41 — residual boundary controls

[AS-SBX-09](sandbox/09-RESIDUAL-ATTACK-PATHS.md) adds review of hidden local execution metadata and immutable artifact handoff.

## AI-S43 — extension lifecycle

[BBA-15](../agentic-development/build-the-builder/15.md) covers official Agent Plugins 1.0.0 schemas, resolved package containment and inert extension inspection. A valid package/digest is not an executable grant; no automatic script launch.

## AI-S47 — complete package inspection and curated scan admission

[Brian Vermeer, Toxic Flows in MCP Servers and Skills](https://www.youtube.com/watch?v=c4F7Iy3XqaY) · [Source map](lab/toxic-flows/SOURCES-AND-EVIDENCE.md) · [Lab](lab/toxic-flows/README.md) · [Manual scanner exercise](lab/toxic-flows/SCANNER-RUNBOOK.md).

### Findings from the source

The speaker describes a February 2026 ToxicSkills study (3,984 analyzed skills from ClawHub and skills.sh; 1,467 with security findings, 534 critical, 76 confirmed malicious payloads). The published [Snyk research](https://research.snyk.io/blog/agent-skills-threat-landscape/) is a dated sample, not the December ecosystem prevalence. A finding is not automatically intentional malware. Three skill demos contrast visible intended behavior with hidden instruction-bearing content, unreviewed external executable dependencies and script side effects. Reading only SKILL.md or the polished output cannot verify all actions. The talk recommends curated team inventory, pin versions, scan at update, independent sandboxing; it also demonstrates a scanner that asks whether it may start an MCP server. Do not execute the original examples or retrieve their binaries.

### Inventory first, execution separately

Review raw Markdown (including comments and non-rendered text), references, assets, scripts, manifests, declared downloads, launcher options and resolved dependency versions. The Agent Skills structure is not an executable grant. Hidden content, encoded-like material and external dependency declarations are review signals; simple deterministic indicators have false positives and false negatives. Semantic analysis can complement inspection but is fallible. Use bounded inspection, no extraction of arbitrary archives, no automatic decoding/execution of hidden instructions or code. A known digest proves equality to independently approved bytes, not author trust.

The teaching inspector reads a fixed local directory, recursively inventories **all** regular files (including hidden ones), verifies exact relative paths, modes, sizes and raw SHA-256, rejects symlinks, special files, traversal names and unknown/unlisted files, and bounds per-file/aggregate bytes and count. The manifest is independently reviewed and held outside the candidate directory. The teaching profile allows small UTF-8 inert documentation and fixture config only; scripts, executables, binaries, opaque archives and undeclared dependencies are denied, not scanned and run. The scanner demo's richer analysis is not recreated. Review-only indicators include harmless HTML comments and external references; no original obfuscated payloads. Symlink rejection and digest checks are not race-proof against a hostile concurrent filesystem writer: use immutable staging, independently isolated acquisition and reviewed artifact handoff. No downloads or invocation paths exist in the fixture.

### Scan evidence is a separate admission input

```mermaid
flowchart TD
 D[Acquired package, origin and version] --> I[Exact bounded inventory]
 I --> S[Approved scanner evidence]
 S --> A[Independent reviewer grant]
 A --> R[Curated registry]
 R --> U[Recheck bytes, config, expiry and active approval]
 U --> O[Inert activation receipt only]
 U --> X[Reject / require review]
```

A normalized scanner receipt must bind exact artifact fingerprint, scanner identity/version, policy revision, timestamp, full file coverage and explicit outcome. Our local JSON receipt is a **synthetic adapter contract**, not the Snyk report schema or proof of authentic scan provenance. Accept only complete successful reports within the review window, with no blocking findings; incomplete/error/unknown format, duplicate/missing coverage, stale time, changed artifact and mismatched scanner/policy fail closed. No findings is one input to review, not certification. The host supplies trusted approval/receipt, never a self-asserted manifest or a candidate-generated clean result. The sample registry uses strict reject-on-change behavior, scoped capability grants, explicit revocation and no automatic approval propagation across upgrades. Activation returns inert reviewed metadata only, no execution. A production registry needs authenticated scanner/reviewer identity, signature or independent receipt storage, tamper-resistant policy, atomic deploy/revoke and actual runtime containment.

### Scanner trust

[Snyk Agent Scan](https://github.com/snyk/agent-scan) is the tool in the talk (0.6.2). The scanner itself is a dependency and may run configured MCP commands to discover tools; scanning can send metadata/content to a remote analysis service. Review version, dependency closure, privacy behavior and recipient policy first, especially for proprietary skills. Do not point it at real home-directory agent configurations, production repos or credentials. The [manual runbook](lab/toxic-flows/SCANNER-RUNBOOK.md) uses only approved synthetic fixtures and explicit separate network approval; no actual scanner is run by default or in CI. Vendor score thresholds and result schemas vary by version. The local gate tests error/unknown/stale reports independently, not scanner detection accuracy. See [BBA-15](../agentic-development/build-the-builder/15.md), [AA-16](../agentic-systems/16-MCP-SKILLS.md), [AGW-08](../agentic-systems/governed-workflows/08-VERSIONED-SKILLS.md) and [SME-03](../evaluation/skills-mcp/03.md) for package delivery, versioning and evaluation.
