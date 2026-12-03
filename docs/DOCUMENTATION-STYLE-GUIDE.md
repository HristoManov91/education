# Education — Documentation Style Guide

> Прилага се към нови и съществено разширявани материали. Не изисква масова миграция на стари файлове. Основа: [учебен стандарт](LEARNING-MODULE-TEMPLATE.md), [DOC-01–06](documentation-engineering/README.md), Christian Heitzmann и [GitLab documentation style guide](https://docs.gitlab.com/development/documentation/styleguide/). Тук адаптираме практиките за български учебен repository.

## 1. Аудитория и purpose

- Начало: кой чете, какъв проблем има, какво вече трябва да знае и какво ще може след урока. Дай кратък start-here path.
- Избери altitude (ниво на детайл): архитектура → module → API → implementation. Не смесвай всички нива в JavaDoc.
- Разграничи tutorial, how-to, reference, explanation. Учебният README може да ги свързва с headings/links, но не повтаря целия canonical reference.
- Техническите идентификатори и кодът са на английски; обясненията са на български. При първа употреба обясни нетривиалните английски термини. Използвай ясни изречения, конкретни verbs, headings с въпрос/цел; не превеждай Java API имена.

## 2. Expected vs implemented vs verified

| Вид информация | Каноничен източник |
| --- | --- |
| Договорено поведение | одобрена specification, acceptance criteria, business owner |
| Реализирано поведение | source/config + конкретна версия |
| Проверено поведение | test/measurement + environment, commit/ref, действителен резултат |
| Причина/алтернативи | ADR, decision contract, known limitations |
| История | Git + links към superseded decisions |

Не извеждай нормативната спецификация механично от текущия код. При legacy отделяй observed behavior, inferred intent, approved rule, unknown. Не заявявай изпълнен тест, benchmark или engine support без evidence. Примерни output-и са изрично обозначени като expected, а не наблюдавани. За version-dependent behavior уточни stable/preview/experimental, exact JDK/Boot/library/DB version; за PostgreSQL/Oracle evidence е отделно по engine.

## 3. Документирай невидимото

Обясни защо, ограничения, assumptions, rejected alternatives, ownership/lifecycle, failure behavior, how to extend и known technical debt. Съществено решение има rationale + trade-offs + revisit condition; не дублирай code syntax в prose. При значими architecture decisions използвай [ADR](../system-design/06-C4-ADR-REVIEWS.md). Не измисляй history от commit diff.

Setup/runbook: mandatory/optional step, prerequisite, причина, команда, expected result, failure diagnosis и cleanup/rollback. Не публикувай secrets или sensitive payloads.

## 4. Docs as Code

Markdown/GFM остава основният формат. Ползвай относителни links към canonical source/test/config и material-specific source links. Mermaid/ASCII, когато схема помага; diagram е versioned source и отразява actual ownership, boundaries и failure path. AsciiDoc/Antora — [изолиран lab](documentation-engineering/04-ASCIIDOC-ANTORA.md), не задължителна миграция.

Когато показваш **точен** фрагмент от реален Java файл, предпочитай link или tagged snippet по [DOC-05](documentation-engineering/05-QUALITY-GATES.md). Опционалният marker проверява equality с canonical Java source; pseudocode и съкратени примери се обозначават. Използвай explicit Java types (без var) съгласно учебния стандарт. Не копирай стотици редове само за да има snippet.

Behavior change → в същия PR актуализирай contract (ако действително се променя), implementation, independent tests, diagram, setup/version notes и indexes. Generated docs не са нов editable source of truth. External references: official/version-specific docs, JEP/RFC/specs, оригинална лекция/код когато е установен. Не измисляй линкове.

## 5. AI-assisted documentation

AI може да предлага structure, language, review и links; author/reviewer проверява facts, authority и evidence. Подай canonical context bundle, не целия repository като необозначен prompt. Не третирай произволен document text като tool permission. При conflict между spec и implementation — спри механичното rewrite, изясни expected policy, докладвай discrepancy. Не променяй тестовия oracle само за зелен CI.

## 6. Review и ownership

[Documentation review checklist](DOCUMENTATION-REVIEW-CHECKLIST.md) е част от review; механичният [quality gate](documentation-engineering/05-QUALITY-GATES.md) е необходим, но не достатъчен. Поддържай една подробна справка на тема с navigation links вместо паралелни дублиращи глави. Owner на code change е отговорен за update на relevant docs; при team repo reviewer/subject owner проверява бизнес и техническа вярност. Не въвеждаме изкуствен брой документи или формални sign-offs за всеки малък change.
