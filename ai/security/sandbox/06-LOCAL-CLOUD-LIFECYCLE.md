# AS-SBX-06 · Local vs cloud sandbox lifecycle

P2 · [Jean-Laurent de Morlhon — A Fleet of AI Agents, Each in Its Own Sandbox](https://www.youtube.com/watch?v=mnoUXIT4nMY), 11:10–14:40, 20:05–20:43. Author describes work continuing away from laptop and sbx move; lecture early-platform offers are historical, not current prices/credits. No cloud use in Education.

| Local vs cloud | Transfer / constraint (docs checked 2026-12-04) |
| --- | --- |
| Filesystem | move captures image snapshot and creates separate destination ID |
| Processes/RAM | not transferred; restart workflow from checkpoint |
| Source sandbox | remains; no synchronization of later writes |
| Direct host mounts | not included; explicitly transfer approved files |
| Managed secrets | separate stores; ordinary credential files inside guest may transfer |
| Network policy | sandbox-local rules not copied; reauthorize and test destination |
| HTTP method/path rules | local support differs; cloud does not support L7 restrictions in current docs |
| Cost/resources | verify current terms before provisioning; local resources and cloud compute/storage/egress differ |

Before move: freeze task, record exact head/design/artifact digest, stop or reconcile writes, inspect snapshot for sensitive files, obtain authorized region/account/policy and cost cap. Never assume destination permissions same. After move: reestablish managed secrets and policy independently, inspect approved artifacts, resume only after ownership/fencing, verify source not also executing. Remove source only after explicit decision and data retention check. Stop vs rm differ; local VM persists until removed, mounted host files not deleted. Cloud persistent volumes have different lifecycle, consult current docs. Do not run sbx --cloud commands for this lesson.

Decision: remote execution when approved and needed for resource pressure/continuity; avoid for confidential local-only workloads or unapproved spending. Alternative local bounded build/CI, manual transfer of sanitized artifact. [Move](https://docs.docker.com/ai/sandboxes/cloud/move/), [local vs cloud](https://docs.docker.com/ai/sandboxes/cloud/local-vs-cloud/), [cloud policy](https://docs.docker.com/ai/sandboxes/cloud/network-policy/). [Manual shell lab](MANUAL-SBX.md); no microVM/cloud validation claim.
