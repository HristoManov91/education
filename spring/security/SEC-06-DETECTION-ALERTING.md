# P1 · SEC-06 — Security Monitoring, event correlation и alerting

> [Лекция](https://www.youtube.com/watch?v=Upd5ZqUn1qY), ~1:20–1:32: monitoring, logs, patterns, dashboards и alerting. Нашият deterministic Java 25 lab е авторско допълнение; няма SIEM installation или production attack reproduction.

## Вход
API отхвърля опасна заявка, но никой не забелязва повтарящите се откази; друг endpoint логва entire request с токени. Preventive control без detection не позволява своевременна реакция. Raw logs без correlation, privacy, retention и responder ownership са риск.

Bad: text grep върху свободни messages, всяка грешка е alert, или няма alert при десетки откази. Good: structured event schema, verified actor/tenant where available, timestamp, opaque event ID, action/outcome/reason, correlation ID, service/release; never log auth secrets, session tokens or sensitive payload. Separate business audit from debug logs. Untrusted identifiers sanitized/encoded; access to audit storage restricted. 
   
| Event | Candidate signal | Caution |
| --- | --- | --- |
| LOGIN_FAILURE | bursts per account/tenant, distributed attempts | NAT/shared accounts, typo, avoid lockout abuse |
| ACCESS_DENIED | repeated denied access for same actor | stale UI/cache, permission rollout |
| ROLE_CHANGED | privileged operation, actor/target, old/new role | expected admin changes need review context |
| mass data reads | volume deviation and export permissions | normal reports and batch jobs |
| infrastructure events | unexpected workload/network/identity change | correlate with authorized deploy/change records |

## README → code → evidence
[SecurityEventDetector.java](threat-modeling/src/main/java/bg/hristomanov/education/securityengineering/SecurityEventDetector.java) and [8 tests](threat-modeling/src/test/java/bg/hristomanov/education/securityengineering/SecurityEventDetectorTest.java). Fixed processing-time buckets, key=(tenant, opaque subject, kind), threshold of unique events, alert once per bucket, explicit capacity signal. Bounded by maxKeys × threshold, identifiers length-limited; monotonic processing time required. Test duplicate, tenant separation, time boundary, capacity, success not resetting failures, types and malformed IDs. It does not deduplicate across windows or after threshold, detect slow distributed attempts, implement sliding windows, durable storage, event time/watermarks or production alert delivery.
```bash
mvn -pl spring/security/threat-modeling -Dtest=SecurityEventDetectorTest test
```
For a Spring adapter: publish events after trustworthy authentication/authorization decisions; emit failure before exception mapping; for durable successful business changes use transactional audit/outbox when appropriate. Keep detection independent from access decision. A capacity alarm means investigate ingestion, never allow protected access.
   
Production pipeline: application structured events → authenticated collector → durable searchable store → correlation/rules → alert with owner/runbook → incident response. Elasticsearch/Kibana/ElastAlert2 are examples, not mandatory; choose based on volume, retention, privacy, access controls, operational budget. Test the rule against authorized synthetic data, alert delivery, dropped events, dedup and suppression expiry; separately verify transport and storage integrity. Alert ≠ proof of compromise. Distinguish SLI/observability from security detection. [Existing observability lab](../observability/otel-agent-demo/README.md), [transactional outbox](../messaging/outbox-inbox/README.md).

## Decision contract
Problem: invisible denied actions or noisy unstructured audit. When: auth/administrative/high-risk access and production incidents. Not: block user solely from detector heuristic; do not collect sensitive data unnecessarily. Gain: measurable detection, triage and containment; cost: storage, alert fatigue, retention, false positives/negatives. Simpler: structured events + reviewed threshold + owner. Proof: deterministic clock/capacity tests, separate real collector and alert tests. Exit checklist: event source? safe schema? integrity? duplicates? time? budget? false positives? responder? replay/retention?
 
## Оригинални източници
- [Soroosh Khodami — Devoxx 2026](https://www.youtube.com/watch?v=Upd5ZqUn1qY).
- [OWASP Logging Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html), [OWASP A09:2025](https://top10.owasp.org/2025/A09_2025-Security_Logging_and_Alerting_Failures/).
- [OpenTelemetry logs](https://opentelemetry.io/docs/specs/otel/logs/), [ElastAlert2](https://elastalert2.readthedocs.io/).
