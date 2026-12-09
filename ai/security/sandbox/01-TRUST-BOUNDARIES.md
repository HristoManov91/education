# AS-SBX-01 · Worktree vs container vs microVM

P1 · [Jean-Laurent de Morlhon — A Fleet of AI Agents, Each in Its Own Sandbox](https://www.youtube.com/watch?v=mnoUXIT4nMY), 03:20–08:50. Лекторът описва отделна microVM с Docker daemon за всеки агент, filesystem manager и network proxy. Seatbelt analogy: автономност в ограничена среда, не unrestricted host shell. Това е заявена архитектура, не proof of no escapes.

| Mechanism | What is isolated | What remains shared/trusted |
| --- | --- | --- |
| Git worktree | checked-out files/branch | OS, kernel, home, git objects/refs, network/credentials |
| Ordinary Linux container | namespaces, mounts, cgroups; configurable capabilities | Linux kernel; daemon, configured host mounts/network |
| Docker Desktop VM | Linux engine inside VM on macOS/Windows | containers within same Linux VM still share kernel |
| Per-agent microVM | separate guest kernel and virtual devices, private guest Docker Engine | hypervisor, host management/proxy, explicitly shared files, external API permissions |

```mermaid
flowchart LR
  H[Trusted host orchestrator] --> V1[MicroVM A with guest Docker]
  H --> V2[MicroVM B with guest Docker]
  V1 --> P[Host egress and credential proxy]
  V2 --> P
  P --> S[Approved destinations]
  H --> W[Explicit workspace policy]
  W --> V1
```

Avoid host docker.sock, privileged host containers, host home or broad credential mounts. A Docker socket permits controlling its daemon; a VM's private engine is different. Guest sudo inside Docker Sandboxes is possible; host isolation does not mean least privilege in guest. Hardware-assisted boundary reduces certain risks, not all hypervisor bugs, supply-chain compromise, malicious permitted changes or data exfiltration. Isolation must match threat and be measured separately from file worktree coordination.

[AE-FLEET-03](../../agentic-development/fleet/03-WORKTREE-ISOLATION.md) remains canonical for real Git/Maven proof; [Docker hardening](../../../spring/testing/testcontainers/JAVA-IMAGE-HARDENING.md) for image security; [runtime proof](docker-lab/README.md) tests ordinary container. Manual microVM in [MANUAL-SBX](MANUAL-SBX.md).

Decision: use container for controlled tooling, stronger isolated VM/runner for autonomous hostile code; neither required for read-only textual explanation. Gain containment, cost startup, memory/disk, management and debug; simplest alternative read-only tool + trusted CI. Verify actual boundary and mounts. [Docker isolation layers](https://docs.docker.com/ai/sandboxes/security/isolation/).

## AI-S41 — residual boundary controls

[AS-SBX-08](08-HOSTILE-AGENT-THREAT-MODEL.md) assesses actual boundary strength, granularity and environment; no microVM escape guarantee.
