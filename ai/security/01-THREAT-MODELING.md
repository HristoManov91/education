# AS-01 · AI Security Fundamentals & Threat Modeling (P1)

## Казус: резервация с AI асистент
Клиент търси и отменя автомобилна резервация. Системата пази история, извлича условия от документи и предлага tool calls. Друг клиент има същия API. Един компрометиран текст може да повлияе на LLM, но не трябва да променя собственост, права или резервации.

```mermaid
flowchart LR
  U["Authenticated user"] --> A["Application / LLM orchestration"]
  D["Untrusted memory and RAG"] --> A
  A -->|"untrusted proposal"| P["Trusted policy gateway"]
  P -->|"allowed + business rules"| B["Owner-scoped service"]
  P -->|"denied"| X["No effect"]
  U -->|"separate confirmation"| H["Authenticated approval UI"]
  H --> P
  A --> O["Safe output renderer"]
```

LLM е probabilistic subsystem, не identity provider, policy engine, secret store или transaction manager. Определяме assets (PII, reservations, keys, source code, cost), actors (user, compromised uploader, tool, operator), trust boundaries (external content → model, model → tool, tool → data sink, agent → developer machine) и security invariants. Authentication установява identity; authorization проверява конкретен resource и действие. Safety на отговора не е safety на side effect.

| Threat | Invariant / control |
| --- | --- |
| Cross-tenant read/write | Trusted identity, scoped query, resource ownership |
| Persistent poisoned context | Provenance, integrity, access isolation; данни не са policy |
| Action without consent | Separate approval, transaction-time recheck |
| Hidden disclosure | Data minimization, authorized destination, safe renderer |
| Runaway or compromised agent | Capability budget, sandbox, stop/revoke, audit |

Naive: system prompt „не отменяй чужди резервации“. Good: service отказва независимо от текста. Обикновен endpoint без LLM трябва да спазва същите правила. Разгледай STRIDE и data-flow diagram в [Threat modeling](../../spring/security/threat-modeling/README.md).

## Decision card
Проблем: моделът интерпретира недоверени данни и предлага действия. Използвай threat model още при дизайн, повтори при нов tool или model/provider. Не прави heavyweight формален модел за всеки pure summarizer; мини анализ на data exposure пак е необходим. Печелим ясно ownership и проверими инварианти; губим време за моделиране и поддръжка. Алтернатива: изобщо без agent, обикновен form/API за критични операции.

## Доказателство и изход
[BookingGateway.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BookingGateway.java) и [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java): foreign owner, cross-tenant, read-only actor и pending action не променят състоянието. Това е toy boundary, не penetration test. Начертай своя flow, отбележи кой може да подаде всяко поле и посочи къде се отказва. Ако не можеш да опишеш invariant без думата LLM, вероятно той не е достатъчно конкретен.

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)

## AI-S49 — shared responsibility and incident-derived engineering controls

[Makan Sepehrifar, Who to blame? The AI, The Programmer, or The Prompt?](https://www.youtube.com/watch?v=VmPMUGImB-M) · [Source and advisory map](lab/responsibility/SOURCES-AND-EVIDENCE.md) · [Executable lab](lab/responsibility/README.md) · [Responsibility worksheet](lab/responsibility/RESPONSIBILITY.md). **SEC-SHARED-RESPONSIBILITY**. Extend this canonical threat-model chapter rather than creating a duplicate security course.

### From blame to explicit ownership

The speaker presents four historical cases in a courtroom-style audience vote and argues for three shared responsibilities: model developer (safe model delivery and known limits), agent/tool developer (architecture, threat modeling, safe capabilities), and consuming engineer (configuration, credentials, operational security). Voting is a pedagogical device, not evidence of legal liability, exploitability or relative risk. Do not equate the prompt itself with an accountable human or organization. Our engineering adaptation adds a separate platform/security owner, independent assurance and an incident owner. The talk's closing question is useful: shared responsibility must not leave controls ownerless.

| Control family | Accountable owner in this teaching policy | Evidence expected |
| --- | --- | --- |
| Model limitations and model version | Model provider / internal model owner | Documented capabilities, dated evaluations, uncertainty |
| Tool authorization, artifact admission, context scope | Tool developer | Exact grant, typed operation, denied side-effect and scoped retrieval evidence |
| Local runtime isolation, configuration integrity, egress/rendering | Platform/security | External policy, reviewed immutable revision, actual isolation/receiver tests |
| Operator review | Consuming engineer | Approved task, permissions, independent review of exact output |
| Every mandatory control | Separate assurance reviewer and designated incident owner | Exact revision, independently observed test/receipt, current assessment generation |

This is an illustrative RACI-style ownership assignment, not a universal organization chart. An independent verifier may be a separate trusted service/team; do not make a model certify its own actions. Assign responsibility for design, implementation, review and operation before enabling capabilities. In [policy.py](lab/responsibility/policy.py) an exact roster of eight mandatory controls, distinct owner/verifier, incident owner, revision/generation and unique PASS receipt are required. Missing, failed, unexecuted or unknown evidence holds the release. All receipt identities and results in this part are synthetic trusted inputs, not an actual provider audit or proof of authenticity. A new revision or incident invalidates the previous assessment; reapproval requires current independently supplied evidence.

### Historical case studies (source-reviewed, not exploit exercises)

| Case | Boundary lesson | Review and remediation direction |
| --- | --- | --- |
| CamoLeak (reported 2025) | Browser rendering, trusted intermediaries and mixed context are separate principals | Minimize accessible data, isolate context, deny unwanted resource loading, test actual egress |
| Ollama CVE-2024-37032 (2024) | Local model management processes untrusted artifact metadata | Patch, protect local API, verify digest format and bytes, keep a fixed reviewed store |
| Community aws-mcp-server CVE-2025-5277 (2025) | AI tool calls do not remove classic command injection or least privilege concerns | Patch, use narrow typed SDK functions, independent authorization before effect |
| GitHub Copilot / Visual Studio CVE-2025-53773 (2025) and configuration risks discussed on stage | A worker must not be its own policy author | Protect effective agent, IDE, tool and CI configuration outside candidate write scope |

Read the [source map](lab/responsibility/SOURCES-AND-EVIDENCE.md) for precise products, patched versions and uncertainty. The source talk mixes VS Code with the Visual Studio advisory and attributes the community AWS tool to Amazon; the recorded advisory is authoritative for the stated affected package, not the speaker's analogy. A digest is not a digital signature. No live vendor, vulnerability payload, historical affected binary, malicious model or exploit reproduction is included.

### Mental model gap

A chat surface can propose executable actions; local does not imply isolated; familiar tool name or repository does not establish provenance; a permission dialog is not an immutable grant; a safe-looking reply or green CI summary does not prove that no unauthorized effect occurred. The lecturer's general statements about inevitability, PR growth and other incidents are motivation, not measured evidence for our environment. Threat-model compositions, including the renderer, shared context, local tools and policy updates. Use [AS-SBX-08](sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md), [AS-SBX-09](sandbox/09-RESIDUAL-ATTACK-PATHS.md), [AS-09](09-MCP-SECURITY.md), [AGW-10](../agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md).

### Independent exercises

The new lab adds three narrow contracts: (1) exact responsibility/evidence roster with quarantine and revision changes; (2) actual Git object comparison of a fixed approved base and its direct child, refusing changes to agent/IDE/MCP/CI config and unknown paths, and host-scoped retrieval from approved base blobs; (3) actual Java HTTP local service with separate review/activation/inference roles, fixed typed digest/epoch operation and real raw-byte checks of inert model fixture files. Drift invalidates active/pending state and requires explicit reapproval. No real model loading, arbitrary commands, external data transfer, production credentials or network proxy is provided. Existing browser, MCP, OPA, Git artifact promotion, Docker and protected-test labs remain canonical for their distinct boundaries. Runtime outcomes must be independently verified by CI; no security certification.

Exercise: assign an actual owner to each control, write one positive and one denied case, identify evidence external to the component being assessed, then specify immediate containment and recovery evidence. Use the incident worksheet; review risk and policy with the responsible engineer rather than treating a source patch or a successful scanner result as proof of overall safety.
