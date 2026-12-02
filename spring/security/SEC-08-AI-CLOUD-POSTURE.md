# P1/P2 · SEC-08 — AI coding security, cloud posture и attack-path review

> [Лекция](https://www.youtube.com/watch?v=Upd5ZqUn1qY), ~00:52–1:19 и ~1:32–1:45: AI-assisted development, security monitoring, CNAPP/ASPM. Нашата матрица е vendor-neutral architecture/review guide. Не възпроизвеждаме демонстрации срещу реални системи и не заявяваме independently verified vendor effectiveness.

## Вход
AI coding agent предлага dependency и pipeline changes. Cloud scanner вижда workload и IAM misconfiguration, SCA вижда dependency, но нито един самостоятелно не доказва защо business asset е изложен. Нужно е model of trust, exact evidence, ownership и containment.
   
| Bad | Good / existing evidence |
| --- | --- |
| Agent has production credentials, arbitrary tool or network access | Scoped sandbox, approval for actions, least privilege and independent tests: [AS-05](../../ai/security/05-TOOL-AUTHORIZATION.md), [AS-11](../../ai/security/11-SANDBOXING.md) |
| Agent-generated dependency accepted because compile passes | Source/repo provenance, review new dependencies/plugins, SEC-04/05, [AS-10](../../ai/security/10-SKILLS-SUPPLY-CHAIN.md) |
| Agent changes tests to manufacture green | Requirements + independent negative oracle, diff review: [AS-12](../../ai/security/12-SECURITY-TESTING.md), [modern Java review contract](../../ai/agentic-development/MODERN-JAVA-REVIEW-CONTRACT.md) |
| LLM decides business authorization | Deterministic service policy, approval, no side effects on denial: [SecurityBoundaryTest](../../ai/security/lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java) |
| Cloud dashboard green interpreted as safety | Actual deployed identities, network policy, exposed surfaces, inventory and data ownership; [Kubernetes](../../infrastructure/kubernetes/README.md), [Distributed IAM](../../system-design/cloud-architecture/05-DISTRIBUTED-IAM.md) |
   
## P2 Architecture guide (not a runnable cloud lab)
- CSPM: configuration and posture of cloud resources; CWPP: protection/visibility for workloads; CIEM: entitlement/identity analysis. CNAPP commonly bundles several cloud-native controls; ASPM aggregates and correlates application security signals across SDLC. Names and feature boundaries vary by vendor. Neither is equivalent to independent enforcement, live exploit verification or incident response.
- Attack-path review (defensive): inventory assets, trusted identities, internet exposure, allowed service-to-service relationships, permission edges and critical assets. Mark evidence vs assumed edges; validate effective permissions and network controls in authorized disposable environments. Prioritize a verified risky path to sensitive data over unrelated findings. Do not infer access from diagrams alone.
- XSS/browser token risks: context-appropriate output encoding, framework safe rendering, CSP defense-in-depth; avoid long-lived browser token exposure, BFF reduces token exposure but cookie/session/CSRF controls remain. [BFF architecture](bootiful-security/OAUTH2-BFF-MCP.md), [OWASP XSS prevention](https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html).
- Recovery and disclosure: documented responsible vulnerability reporting channel, safe triage and fix lifecycle, coordinated disclosure with owners; bug bounty is a separately scoped program, not authorization to test arbitrary targets. 
   
## Evidence
Reuse actual offline AI tests (not live model robustness):
```bash
mvn -pl ai/security/lab -Dtest=SecurityBoundaryTest,SpringBookingToolsTest test
```
Cloud posture and network enforcement are manual reviews; no cloud credentials, new paid tool or live probing. SEC-02–07 add focused lab evidence; [existing AI security index](../../ai/security/README.md) remains canonical. 
   
## Decision contract
When: AI-generated patches or infrastructure/release security reviews. Not: do not delegate trust decisions to model output or treat posture dashboard as compliance. Gain: cross-layer context and prioritized work; cost: integration, data exposure, alert noise, tool/vendor lifecycle. Simpler: dependency diff + trust-boundary map + deterministic negative tests + exact artifact evidence. Proof: existing authorization/approval tests and new SEC evidence; real cloud tooling requires scoped access and separate validation. Exit checklist: source? provenance? permissions? tool scope? independent tests? exposed path? evidence date? owner? remediation/retest? 
   
## Оригинални източници
- [Soroosh Khodami — Devoxx 2026](https://www.youtube.com/watch?v=Upd5ZqUn1qY).
- [OWASP GenAI Security Project](https://genai.owasp.org/), [OWASP XSS prevention](https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html), [NIST SSDF](https://csrc.nist.gov/projects/ssdf), [Kubernetes security checklist](https://kubernetes.io/docs/concepts/security/security-checklist/).
- [AI security sources](../../ai/security/SOURCES-AND-EVIDENCE.md), [Threat Modeling](threat-modeling/README.md), [Secure CI/CD](SEC-03-DEVSECOPS.md).
