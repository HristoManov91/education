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
