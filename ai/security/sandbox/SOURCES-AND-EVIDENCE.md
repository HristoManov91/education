# AI-S12 · Evidence map

[Jean-Laurent de Morlhon — A Fleet of AI Agents, Each in Its Own Sandbox](https://www.youtube.com/watch?v=mnoUXIT4nMY): supplied English auto-generated SRT 00:00:03–20:48, read 2026-12-04; timestamps approximate. We do not publish transcript. Product features/demos and internal factory are speaker observations, not independent security benchmark. Initial promotion and early feature statements are not current plan/pricing; no claim CNCF adoption complete. Distinguish correction from lecture: current move is snapshot, not live migration or policy carryover. Hardware isolation is not absolute.

| Transcript | Our chapter |
| --- | --- |
| 01–02 | Broad GitHub token anecdote (AS-SBX-02/05) |
| 03:20–08:55 | four questions, microVM, workspace and proxy, deny example (01–03) |
| 09:00–11:08 | Dockerfile + kit YAML + digest, open spec intent (04) |
| 11:10–14:40 | local/cloud, MCP gateway tools (05–06) |
| 14:40–20:05 | internal factory, design documents, PM, implementers, artifacts and human review (07) |

Official docs checked 2026-12-04:
- [Architecture](https://docs.docker.com/ai/sandboxes/architecture/), [isolation](https://docs.docker.com/ai/sandboxes/security/isolation/), [default posture](https://docs.docker.com/ai/sandboxes/security/defaults/): separate VM/daemon, mounts and guest sudo.
- [Credentials](https://docs.docker.com/ai/sandboxes/configuration/credentials/), [network rules](https://docs.docker.com/ai/governance/local/network-rules/), [MCP gateway](https://docs.docker.com/ai/sandboxes/mcp-gateway/), [MCP policies](https://docs.docker.com/ai/governance/organization/policies/mcp/): host injection, approval, limitations, independent enforcement paths.
- [Kits V3](https://docs.docker.com/ai/sandboxes/customize/), [tool mixins](https://docs.docker.com/ai/sandboxes/customize/author/tool-mixins/): compatibility/EA, manual sample adapted without model/credential.
- [Move](https://docs.docker.com/ai/sandboxes/cloud/move/), [local/cloud](https://docs.docker.com/ai/sandboxes/cloud/local-vs-cloud/), [shell](https://docs.docker.com/ai/sandboxes/agents/shell/): snapshot and separate policies, shell mode.

Own synthetic Java policies are not vendor implementation, actual container proof is not microVM, and manual kit/sbx/cloud scenarios unexecuted. [CI](../../../.github/workflows/agent-sandbox.yml) and root Verify establish selected test evidence at exact commit only. No paid inference or Codex.
