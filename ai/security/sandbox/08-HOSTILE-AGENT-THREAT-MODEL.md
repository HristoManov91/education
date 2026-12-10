# AS-SBX-08 — Hostile agent threat model and sandbox taxonomy

P1 · **SEC-SANDBOX-TAXONOMY**. AI-S41, [Richard Gross — Secure Your Coding Agent Like It’s Malware](https://www.youtube.com/watch?v=GLJGhkxMdgU), 02:56–25:22. [Source map](residual-lab/SOURCES-AND-EVIDENCE.md) · [Executable contracts](residual-lab/SPECIFICATION.md). Extend [AS-02](../02-PROMPT-INJECTION.md), [AS-11](../11-SANDBOXING.md), [AS-SBX-01](01-TRUST-BOUNDARIES.md) and [AS-SBX-03](03-RUNTIME-POLICIES.md), not a new general sandbox course.

## Trust the boundary, not the agent

The speaker describes a harness forwarding model tool-use proposals to real local processes, repeated execution, untrusted issues, comments, skills, websites, model/supply-chain risk and vulnerabilities in the harness itself. Treat all generated actions as proposals. Alignment, input screening and confirmations can reduce mistakes but are not isolation. A well-intentioned agent can still cause harm. Reports of attacks and escape benchmarks in the talk are not our reproduced experiments; do not infer universal success rates or that a microVM cannot be escaped.

Separate capability sets using [Simon Willison's Lethal Trifecta](https://simonwillison.net/2025/Jun/16/the-lethal-trifecta/): private data, untrusted instructions/content, and an external communication channel. A combination creates a disclosure risk; our conservative teaching policy includes external state changes too. Removing one element reduces this specific risk, not every threat. Example: public-source research without private data; offline code analysis with a scoped working copy; separate reviewed promotion service. A handoff can reintroduce the combination if the next service treats untrusted text as authority. Data classification, user consent, exact recipient and permitted operation must survive handoff; do not automatically declassify a model-generated summary.

## Seven threats and defense layers

The [Agent Sandbox Taxonomy](https://github.com/kajogo777/the-agent-sandbox-taxonomy) distinguishes vectors from threats and mechanisms. Use its terminology as a discussion vocabulary, not a product endorsement. Seven outcomes: T1 exfiltration, T2 supply-chain compromise, T3 destructive operations (local and remote separately), T4 lateral movement, T5 persistence, T6 privilege escalation, T7 denial of service.

| Layer | What to examine | Concrete evidence |
| --- | --- | --- |
| L1 Compute isolation | process vs shared kernel vs separate guest kernel | actual boundary, configuration, denied access; not escape immunity |
| L2 Resource limits | externally enforced quotas and cleanup | configured CPU/memory/PIDs/time/disk; distinguish configuration from stress measurement |
| L3 Filesystem | readable/writable mounts, persistence | allowed workspace and denied protected file |
| L4 Network | permitted recipient and connection enforcement | actual allowed/denied requests and independent receiver counters |
| L5 Credentials | who can see and use tokens | external broker, narrowly scoped temporary identity |
| L6 Action governance | domain-level operation and effect | authorization tests for approved and denied action |
| L7 Observability | evidence outside actor control | bounded audit of admitted/denied actions and correlation |

Strength S0–S4: absent, cooperative, software-enforced, kernel-enforced, structural. Granularity is a separate dimension (binary vs narrowly scoped policies); portability records OS/infra dependencies. Inspect enforcement dependencies and bypass/escape hatches. A layer dependent on the compromised process cannot independently protect it. Use [worksheet](residual-lab/TAXONOMY-WORKSHEET.md) for all seven layers with evidence status, granularity and environment. The Java exercise evaluates an independently supplied conservative minimum-strength policy, not the upstream product ranking algorithm. A missing critical layer, unknown evidence, or invalid/changed policy revision blocks admission; never average away a gap. A passing fixture is not a security certification.

## Built-in sandbox and microVM caveats

At 18:13–22:42 Gross compares built-in sandboxing, containers and microVMs. His blanket characterization of built-in sandbox as inadequate is an argument about actual coverage and escape hatches, not proof there is no OS enforcement. [Claude Code sandboxing documentation](https://code.claude.com/docs/en/sandboxing) documents platform-specific Bash sandboxing and configurable unsandboxed fallback; verify the installed version, managed settings, file tools, MCP processes, hooks and failure behavior. Native Windows and WSL2 are distinct environments. Do not equate approval UI with enforcement. For hostile execution require external policy and fail closed on missing isolation, mismatched revision or unavailable evidence. The Java lab models admission only; [existing Docker runner](docker-lab/README.md) provides actual ordinary Linux container evidence.

Docker-in-Docker within a dedicated microVM's private engine is different from exposing the host daemon. For Java Testcontainers choose a disposable private engine/runner; do not grant host daemon or production credentials. [Firecracker design](https://github.com/firecracker-microvm/firecracker/blob/main/docs/design.md) reduces emulated devices and shared surface, but hypervisor/kernel vulnerabilities, mounted files and allowed external actions remain. Maintain versions and patching, constrain filesystem/network, credentials, resource limits, monitoring and independent action policy. No actual microVM escape or sandboxed malicious code exercise.

Exercise: score a read-only reviewer, a local Java builder and a release service separately. Identify the first unverified hard boundary, say what observed evidence would resolve it, and explain why a green L1 test does not prove L4–L7. Reuse [AS-SBX-02](02-CREDENTIAL-BROKER.md) and [AIG-13/14](../../agentic-systems/production-infrastructure/13.md) for temporary credentials.

## AI-S42 — accountable autonomy extension

[AE-SCALE-08](../../decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md) adds external risk classification to task admission; sandbox presence does not lower impact or convey release authority.

## AI-S43 — extension lifecycle

[BBA-16](../../agentic-development/build-the-builder/16.md) adds an actual local child-process lifecycle and session-specific grant boundary; subprocess setup is not a kernel sandbox and the browser remains a separate principal.

## AI-S47 — toxic-flow and curated skill admission

[AS-09](../09-MCP-SECURITY.md) implements a bounded modern MCP composition fixture for the Lethal Trifecta. Independent server counters show denied-before-dispatch versus accepted local effect; the sample gateway does not enforce OS isolation.

## AI-S49 — shared responsibility and incident-derived controls

[AS-01](../01-THREAT-MODELING.md) adds the lecture's Mental Model Gap and assigns accountable owners, independent verifier and incident owner for eight mandatory controls. Missing or unknown evidence holds release. This is complementary to the seven-layer sandbox taxonomy, not a second taxonomy or averaged risk score.
