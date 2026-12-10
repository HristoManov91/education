# AS-SBX-03 · Filesystem, network & resource policy

P1 · [Jean-Laurent de Morlhon — A Fleet of AI Agents, Each in Its Own Sandbox](https://www.youtube.com/watch?v=mnoUXIT4nMY), 05:15–08:55. Filesystem manager selects mounts and proxy applies destination policy; organization controls can constrain local rules. Our hardened container lab is an independent teaching extension, not execution of Docker's microVM demo.

| Boundary | Deny/default | Positive need |
| --- | --- | --- |
| Mounts | no host home, SSH, docker.sock, arbitrary paths | scoped task workspace or read-only fixture |
| Egress | deny unknown destinations, no arbitrary inbound/public ports | exact approved endpoint with operation/data authorization |
| Identity | no root in our worker container, drop capabilities, no-new-privileges | nonroot process, scoped credentials |
| Resources | capped CPU/memory/pids/time/disk and budget | bounded build and explicit retry |
| Cleanup | no global prune or kill by port | remove only owned objects after reconciliation |

Paths need real normalized/canonical resolution including symlinks, archive extraction and TOCTOU defense. A logical mount enum is not filesystem enforcement. Network hostname rules are not IP/TLS guarantees; Docker documents hostname attribution limitations when IPs are shared and traffic isn't decrypted. Use policy logs plus actual allowed/denied connections; treat blocked and unavailable distinctly. Do not blanket allow domains for build troubleshooting. Configure Docker network policies separately from MCP. Container security includes OS kernel updates, seccomp/AppArmor/SELinux where applicable, image provenance and no privileged daemon.

[Docker runner](docker-lab/verify_isolation.py) uses hardened read-only container and private internal network, positive HTTP fixture and network-none negative on same service followed by positive recheck. Inspects limits, uid, caps and NNP; no kernel exploit, no exhaustion stress. [Six admission tests](../lab/src/test/java/bg/hristomanov/education/aisecurity/sandbox/SandboxAdmissionTest.java) model unsafe flags and requested scope. [Docker manual](docker-lab/README.md). [Docker run reference](https://docs.docker.com/reference/cli/docker/container/run/), [local network rules](https://docs.docker.com/ai/governance/local/network-rules/).

PostgreSQL and Oracle: sandbox does not authorize DB calls; use dedicated disposable database/schema and low privilege; PostgreSQL roles/schema grants differ from Oracle users/schema/PDB and privileges. No production DB credentials. Existing [SEC-02](../../../spring/security/SEC-02-DEFENSE-IN-DEPTH.md) has engine-specific evidence; no new DB tests.

Decision: use least privilege and default-deny for executing agents; choose narrow read-only alternative if possible. Cost: registry access, resource monitoring, false refusals; proof must include positive intended workflow and negative denied side effect.

## AI-S41 — residual boundary controls

[AS-SBX-09](09-RESIDUAL-ATTACK-PATHS.md) tests fixed local HTTP routes and redirect denial; allowed intermediaries and renderer have their own trust boundary.

## AI-S49 — shared responsibility and incident-derived controls

[BBA-14](../../agentic-development/build-the-builder/14.md) extends local model-serving deployment review after the historical Ollama advisory. Bind/address, host port publication, authentication and isolation are distinct. [AS-01](../01-THREAT-MODELING.md) adds a separate actual loopback Java service with role separation and bounded inert artifact digest checks, not Ollama or OS isolation. Existing Docker runner remains the actual isolation evidence.
