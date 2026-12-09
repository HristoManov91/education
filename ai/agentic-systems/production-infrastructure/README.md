# AI-S21 — Production AI Agent Infrastructure & Governance

P1/P2 · [Tom O'Rourke, Ep Heijting — Building, Shipping and Governing AI Agents on Kubernetes](https://www.youtube.com/watch?v=OCCOIgkCnjE). Supplied auto-generated SRT 00:00:03.274–00:51:32.345, 1369 blocks. Vendor examples inform independent engineering lab; no claims of independent reproduction of their performance or commercial stack.

| ID | Chapter |
| --- | --- |
| AIG-01 | [Production Agent Architecture & Threat Model](01.md) |
| AIG-02 | [LLM, MCP, A2A & Inference Gateways](02.md) |
| AIG-03 | [Token Economics & MCP Tool Discovery](03.md) |
| AIG-04 | [Model Routing, Data Residency & Cost Control](04.md) |
| AIG-05 | [kagent — Kubernetes-native Agent Deployment](05.md) |
| AIG-06 | [Agent Registry, Artifact Security & GitOps](06.md) |
| AIG-07 | [SPIFFE/SPIRE, Workload Identity & mTLS](07.md) |
| AIG-08 | [OAuth Token Exchange & Delegated Authorization](08.md) |
| AIG-09 | [Default-deny Egress & L4/L7 Security](09.md) |
| AIG-10 | [Agent Substrate, Worker Pools & Sandboxing](10.md) |
| AIG-11 | [Agent Observability, Evaluation & Audit](11.md) |
| AIG-12 | [Enterprise Governance & Production Checklist](12.md) |
| AIG-13 | [Workload Identity Federation for LLMs](13.md) |
| AIG-14 | [Keyless Java applications and credential lifecycle](14.md) |

## Six practical tracks

| Lab | Evidence |
| --- | --- |
| 1 — governed Java workload | [kind deployment](lab/cluster/README.md): actual Java image, readiness, limits, non-root, SA/RBAC |
| 2 — L4/L7 & gateway | [Calico and agentgateway](lab/cluster/README.md): baseline vs denied reachability, real HTTP/MCP authorization, backend effect |
| 3 — identity & delegation | [RSA signed tokens](lab/src/main/java/bg/hristomanov/education/aig/DelegationService.java) and [actual local mTLS](lab/tls/test_mtls.py); manual SPIRE |
| 4 — economics, routing and registry | [ToolEconomics](lab/src/main/java/bg/hristomanov/education/aig/ToolEconomics.java), [RoutingPolicy](lab/src/main/java/bg/hristomanov/education/aig/RoutingPolicy.java), [RegistryGate](lab/src/main/java/bg/hristomanov/education/aig/RegistryGate.java) |
| 5 — lifecycle | [ActorPool](lab/src/main/java/bg/hristomanov/education/aig/ActorPool.java), [manual real Substrate counter](PLATFORM-RUNBOOK.md) |
| 6 — governance | [actual OTel SDK](lab/src/test/java/bg/hristomanov/education/aig/GovernanceTraceTest.java), policy tests, release checklist |

```mermaid
flowchart LR
  A[Agent pod / SA] -->|allowed L4| G[agentgateway HTTP / MCP]
  G -->|allowed method or tool| B[Java fixture]
  A -. direct denied by CNI .-> B
  P[Identity / route / budget / registry policy] --> G
  W[Bounded actor lease + snapshot model] --> A
  G --> T[Audit / telemetry design]
```

Diagram: logical architecture; only solid agent→gateway→fixture and denied direct path are cluster integration. Other policy and lifecycle tests run independently offline, not wired to real gateway. Java25, Boot BOM 4.2.0, OTel SDK 1.49.0; `mvn -B -f lab/pom.xml clean verify`, `python3 lab/verify_inventory.py`, `python3 -m unittest discover -s lab/tls -v`. Dedicated CI cluster job uses kind, Calico 3.32.3, agentgateway 1.7.0. No paid inference or cloud resources. CI is runtime evidence; external downloads required. [Contracts](SPECIFICATION.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [NotebookLM](NOTEBOOKLM.md) · [Manual platform integrations](PLATFORM-RUNBOOK.md).

## AI-S40 — keyless LLM credentials

[AIG-13/14](13.md) and [isolated workload identity lab](lab/workload-identity/README.md): provider-specific exchanges, real Spring AI HTTP, refresh and rotation, independent projected-SA and local SPIRE probes. Existing CNI/mTLS/authorization fixtures unchanged. No live provider or production OpenShift.
