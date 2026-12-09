# AI-S40 — source and evidence

[Say Goodbye to LLM API keys with Workload Identity Federation — Siarhei Biarozkin](https://www.youtube.com/watch?v=xEAYnXyt3L4). Exact supplied auto-generated SRT read 2026-12-09: 66,058 characters, 943 cues, 00:00:01.964–43:28.950. Captions misrecognize Quarkus, LangChain4j, SPIFFE/SPIRE, Anthropic, WIMSE, SVID and JWT. Approximate ranges.

| Time | Lecture observation | Placement |
| --- | --- | --- |
| 01:07–06:37 | Static API keys, Zero Trust, dynamic agent flows | AIG-13 |
| 06:37–11:40 | Shared credentials, offboarding, forgotten keys and accidental exposure | AIG-13 |
| 11:40–16:02 | Token-based specs, transaction tokens, identity assertion, exchange | AIG-08/13 |
| 16:02–19:23 | User OAuth transition vs machine identity | AIG-13 |
| 19:23–22:46 | Provider federation, two token lifecycles, platforms | AIG-13 |
| 22:46–27:36 | SPIRE server/agent attestation, SVIDs, WIT | AIG-07/13 |
| 27:36–32:20 | Kubernetes vs SPIFFE, sidecar vs future in-memory acquisition, OpenShift | AIG-13/14 |
| 32:20–38:30 | Quarkus provider config, token file, discovery, Anthropic trust rule and audit | AIG-14 |
| 38:30–41:05 | Live model call and provider event; setup complexity | AIG-14 |
| 41:05–43:29 | Q&A: SPIFFE adoption, WIMSE and proof of possession | AIG-13 |

Verified primary references on 2026-12-09: [Anthropic WIF overview](https://platform.claude.com/docs/en/manage-claude/workload-identity-federation) and [reference](https://platform.claude.com/docs/en/manage-claude/wif-reference), [OpenAI WIF](https://developers.openai.com/api/docs/guides/workload-identity-federation) and [exchange reference](https://developers.openai.com/api/reference/workload-identity-federation), [Quarkiverse security](https://docs.quarkiverse.io/quarkus-langchain4j/dev/security.html), [SPIRE v1.16.0](https://github.com/spiffe/spire/releases/tag/v1.16.0), [tagged server CLI](https://github.com/spiffe/spire/blob/v1.16.0/doc/spire_server.md) and [agent CLI](https://github.com/spiffe/spire/blob/v1.16.0/doc/spire_agent.md), [Spring AI 2.1.0 OpenAiChatModel](https://github.com/spring-projects/spring-ai/blob/v2.1.0/models/spring-ai-openai/src/main/java/org/springframework/ai/openai/OpenAiChatModel.java). Dated provider behavior can change. Standards and runbook links are follow-up references, not proof of actual cloud calls. The lecture's original OpenShift deployment, provider organization and exact code not verified or replayed. Do not repeat credentials or reported survey as measured facts.

The Java concurrency/cache, rotation and fault tests are independent extensions. Real Kubernetes projected token and standalone SPIRE probes are separate local scenarios. No paid inference, Codex, production credentials, real provider requests or DB. CI results determine executed evidence.
