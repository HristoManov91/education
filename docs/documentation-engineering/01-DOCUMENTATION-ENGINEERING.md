# P1 · DOC-01 — Documentation engineering: audiences, altitudes, Docs as Code

> [Лекция](https://www.youtube.com/watch?v=A8TBUalnfdc), 00–19 min и 30–39 min. Организационен workshop, не отделен Java module. Свързани: [style guide](../DOCUMENTATION-STYLE-GUIDE.md), [C4/ADR](../../system-design/06-C4-ADR-REVIEWS.md).

## 1. Реален казус: нов колега трябва да започне работа

Backend услугата има README с Maven команда, Confluence страница с настройки отпреди две версии и 40 класа. Само един колега знае защо има два datasource-а. При проблем се четат Jira, commit history, чатове и тестове. Лекторът нарича това реконструиране на знание, вместо предоставяне на знание.

**Bad:** „кодът е self-explanatory“, „ние сме agile“, „нямаме време“. Кодът може да е ясен на локално ниво и пак да не описва системната архитектура или причините за бизнес решение. Agile Manifesto предпочита работещ софтуер пред изчерпателна документация, не казва да няма документация. Документирането струва време; ползата трябва да се оценява спрямо onboarding, rework, incidents и maintenance, без измислени ROI проценти.

## 2. Две независими измерения

Audience (аудитория) = кой чете. Altitude (ниво на детайл) = колко навътре в системата е необходима информацията. Архитект може да чете конкретен API contract; вътрешен developer може да има нужда от C4 overview. Не приписвай едно ниво строго на една роля.

| Ниво | Типични въпроси | Артефакт |
| --- | --- | --- |
| Система / архитектура | boundaries, dependency, data ownership, security/failure | C4, architecture overview, ADR |
| Модул / component | отговорност, вход/изход, lifecycle, how to extend | README, sequence/state diagram |
| API / class | contract, pre/postcondition, null, exceptions, concurrency | OpenAPI, JavaDoc, interface contract |
| Implementation | защо този конкретен алгоритъм/lock/branch | локален коментар, тест, линк към rationale |

| Аудитория | Нужда | Пример |
| --- | --- | --- |
| External developers / end users | употреба и стабилен contract | API quickstart, reference |
| Internal developers | debugging, change, setup, design constraints | onboarding, module map, tests |
| Architects | boundaries, trade-offs, NFR | C4, ADR, fitness functions |
| Product owners | business outcomes, invariants, acceptance | approved specification, examples |
| Operations / managers | recovery, ownership, risk/impact | runbook, deployment/decision summary |

Допълнение от Diátaxis, **не теза, приписана на лектора**: tutorial (учене), how-to (изпълнение на задача), reference (справка), explanation (разбиране). Избирай формат по нужда. Тези четири цели не са четири architecture levels.

## 3. Good — Docs as Code

Text source в Git, близо до кода, същият IDE и review process. Поведенческата промяна и документацията в един PR, version-aware docs, build/test gate, owner/review. Автоматично генерирани Javadoc/OpenAPI/HTML са полезни, но имат различен job от decision history и tutorial.

```mermaid
flowchart LR
    N[New developer] --> I[Start here: setup and module map]
    I --> S[Approved specification]
    I --> A[Architecture and ADR]
    I --> R[Runbook and verification]
    S --> C[Source]
    S --> T[Independent tests]
    C --> V[Generated reference and snippets]
    T --> V
```

Един **каноничен** източник за всяко твърдение; възможни няколко подходящи представяния. Не е задължително да има един UI за всичко. Javadoc остава близо до Java; stakeholder documentation може да е в друга система, но трябва owner/version/links и контрол за drift.

Wiki не е автоматично лоша: лекторът силно критикува личния си опит с Confluence, но това не доказва еднакъв резултат при всички организации или версии. Ако wiki е подходяща за business collaboration, пази authoritative technical contracts в version-controlled source и линкни към тях. Не пренасяй product/pricing/access-control твърдения без проверка.

## 4. Decision contract и изход

Проблем: reverse engineering и drift. Кога: екипни repositories, onboarding, evolving contracts и ops. Кога НЕ: не изисквай пълен C4 и документационен сайт за малък еднократен скрипт. Печелим discoverability и reviewability; губим време за upkeep, tooling и ownership. По-просто: start-here README, договор, 1–2 значими ADR и тестове.

Упражнение: за [export case](SPECIFICATION.md) създай onboarding план: първо overview, после contract, после код/тест и how-to. Нека друг инженер изпълни setup без устна помощ и опише missing assumptions. Измервай време до успешен build, брой уточнения и неактуални инструкции, не брой страници. Връщаме се към новия колега: получава път, а не купчина линкове.

## Оригинални източници

- [Christian Heitzmann — Devoxx 2026](https://www.youtube.com/watch?v=A8TBUalnfdc), предоставен SRT; [Markup Languages](https://www.simplexacode.ch/en/blog/2024/03/markup-languages-in-software-documentation/).
- [Agile Manifesto](https://agilemanifesto.org/), [C4 Model](https://c4model.com/), [Diátaxis](https://diataxis.fr/start-here/), [GitLab style guide](https://docs.gitlab.com/development/documentation/styleguide/).
