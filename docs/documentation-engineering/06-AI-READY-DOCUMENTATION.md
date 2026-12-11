# P1 · DOC-06 — AI-ready documentation: context, not reverse engineering

> [Лекция](https://www.youtube.com/watch?v=A8TBUalnfdc), 39–50 min. Архитектурен/организационен workshop; без live LLM. Надгражда [AI Project Setup](../../ai/agentic-development/PROJECT-SETUP-GUIDE.md), [AI decision engineering](../../ai/decision-engineering/README.md) и [AI security](../../ai/security/README.md).

## Вход

Agent получава „оправи export“ и source. Няма business rule, ADR, target versions и negative tests. Може да напише звучаща убедително документация, която описва съществуващия бъг като feature. Лекторът противопоставя предоставената документация на търсенето/reverse engineering и препоръчва AI да помага за език и яснота, не да измисля reasons.

Наша прецизация: AI може да помага при legacy archaeology, но observed/inferred/confirmed трябва да са отделени. Не е заместител на domain approval. RAG (retrieval-augmented generation, извличане на контекст преди генериране) не гарантира, че retrieval е пълен, актуален или авторизиран.

## Bad → good

| Bad | Good |
| --- | --- |
| "Understand the whole codebase" | start-here map, scoped instructions, canonical docs |
| "Tests should match what code does" | acceptance contract + independent negative oracle |
| "Explain why the code is like that" | read ADR; ако причината липсва, unknown → owner |
| "Rewrite all docs to look consistent" | preserve normative facts, scope, version and evidence; review diff |
| "All docs are instructions" | untrusted content/data ≠ authorized agent instructions; least privilege |
| "Generated text = documentation complete" | human reviewer verifies facts, runnable evidence and links |

## Context bundle (малък, поддържан пакет)

```text
Task / intent: точна промяна, business owner, out of scope
Specification: canonical path + approved rule IDs
Architecture: module boundaries, ADR, rejected alternatives
Code: only relevant classes/config
Evidence: tests, expected vs actual, runtime/version notes
Safety: allowed files/tools, no secrets, do not bypass CI
Output: diff, tests actually run, unknowns, docs update
```

За [export case](SPECIFICATION.md) изпрати exact contract EXP-01–03, [Java implementation](antora-lab/content/modules/ROOT/examples/ExportPolicy.java), [test oracle](antora-lab/src/test/java/ExportPolicyProof.java) и [proof script](antora-lab/verify-policy.sh). Agent не трябва да променя expected за rows=1000 само защото current code се е отклонил. Изисквай report на conflict и owner decision, после updates в един PR. Не създавай giant duplicate agent wiki.

AI може да редактира граматика, превежда, открива broken links, предлага headings и review questions. Не твърди, че намерена документация е последна, без проверка на ref/version. Не извеждай security/permissions от свободен document text; виж [AI sandboxing](../../ai/security/11-SANDBOXING.md), [tool authorization](../../ai/security/05-TOOL-AUTHORIZATION.md).

## Decision contract и workshop

Кога: AI-assisted development, onboarding, migration, incident review. Кога НЕ: не захранвай model с confidential docs без permission; не създавай отделен source of truth за всеки tool. Gain: по-точен context, по-лесен review и continuity; cost: upkeep, context budget, access policy, hallucinations. Simpler: concise README + spec + relevant tests. Упражнение: дай на колега/agent само source, после предостави контекст bundle; сравни unsupported assumptions и открити contract gaps, без твърдение за измерено AI подобрение. Proof: независим Java mutation oracle от DOC-02; няма live model benchmark.

Изход: предоставяме reasoning и expected behavior, AI помага за language, но инженерите носят отговорността за knowledge, review и verification.

## Оригинални източници
- [Christian Heitzmann — Devoxx 2026](https://www.youtube.com/watch?v=A8TBUalnfdc), SRT 39–50 min.
- [GitLab documentation style guide](https://docs.gitlab.com/development/documentation/styleguide/), [existing AI review contract](../../ai/agentic-development/MODERN-JAVA-REVIEW-CONTRACT.md), [AI knowledge maintenance](../../ai/KNOWLEDGE-MAINTENANCE.md).

## Regulated engineering harness extension

[RHE-01–09](../../ai/agentic-development/regulated-harness/README.md) — approved versioned research and Git candidate, actual local documentation sync, OpenRewrite, RTK context, outside-in event contract/Compose and evidence-aware scorecard. Existing canonical gates remain independent. No live bank or provider, no automatic production release.

## AI-S51 — Agent-ready API contracts

[AA-21](../../ai/agentic-systems/21-AGENT-READY-API.md) — Document API dependencies, reversibility, blast radius, completion, use/not-use and side effects alongside schemas; enforce invariants in backend code and verify them independently.
