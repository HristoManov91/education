# AS-11 · Secure Agentic Development & Sandboxing (P1)

## Казус
Coding assistant reads issues, source, docs and build logs. It might have shell, Git credentials, SSH, environment secrets and broad home-directory access. Repository text and untrusted PRs may contain instructions, but are evidence, not authority. If agent can modify its own policy or CI and approve its own changes, checks lose independence.

Naive: unrestricted shell + autoapprove + full network, AGENTS.md says run security tests. Good: task-specific workspace and credentials, isolated non-root container/VM, minimal mounts (no home/SSH/host Docker socket), network default deny with explicit allowlist, temporary credentials, restricted writes, separate review and protected CI. Container is not automatically sandbox; OS policy and mount/egress actually enforce. Stronger VM isolation for arbitrary code; never run untrusted tests with privileged secrets. Protect CI from fork code; do not expose write tokens to untrusted PR jobs. Use reviewed artifact/image versions and reproducibility.

Deterministic tools: format, unit tests, SAST, SCA, secret scan, policy checks. Local hooks reduce forgotten checks, but can be skipped or changed; independent required CI on protected branch is enforcement. Agent review complements, not replaces scanners; scanners also miss logic issues. Protect hook definitions/scripts, log outcomes, fail on critical finding or missing evidence; do not ask model to self-certify.

## Decision cards
Sandbox mandatory for executing untrusted code/tools; do not give VM overhead to plain read-only explanation without execution. Gain containment, cost setup, limited debugging and dependency access. Alternative: read-only diff with separate trusted build runner. Hooks for fast deterministic feedback; not sufficient alone when actor controls them. Gain early feedback, cost duration/flakiness; alternative required CI and explicit gate. Independent human/agent review for logic and threat model; not replacement for test or authorization.

## Evidence / workshop (architecture note)
Use [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java) for budget and reviewed artifact policies. No operating-system sandbox or scanner invoked by this lab. In a disposable owned container, validate via harmless fixtures that out-of-workspace write, disallowed egress and unavailable secret fail; valid build still works. Record actual configuration and denial, not a prompt. Existing [Java container hardening](../../spring/testing/testcontainers/JAVA-IMAGE-HARDENING.md) and [AI-assisted testing](../../spring/testing/ai-assisted-testing/README.md) are canonical for those techniques.

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)

## AS-SBX-01–07 — Runtime evidence and credential separation

[Seven-chapter sandbox extension](sandbox/README.md) develops the existing architecture note with actual ordinary Docker filesystem/network positive/negative controls and deterministic Java credential, admission and receipt guards. Manual SBX shell is not a tested microVM guarantee.

## AI-S41 — residual boundary controls

[AS-SBX-08/09](sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md) add seven-layer taxonomy, fail-closed policy and residual Git/browser/network boundaries.
