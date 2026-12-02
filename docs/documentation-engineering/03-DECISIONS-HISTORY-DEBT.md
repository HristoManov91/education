# P1 · DOC-03 — Document the invisible: decisions, history, technical debt

> [Лекция](https://www.youtube.com/watch?v=A8TBUalnfdc), ~07–09, 42–45 min; workshop и documentation practices. Не дублираме [C4/ADR lesson](../../system-design/06-C4-ADR-REVIEWS.md).

## Вход

Export service има праг и два маршрута. След шест месеца инженерът се пита защо не правим всичко async, защо точно 1000 и как се връща системата при повреда. Кодът може да покаже сравнение, не отговорите. Нужни са context, rejected designs, history, how to extend, known debt и warnings.

| Не се вижда от syntax | Къде да го запишем | Пример за нашия казус |
| --- | --- | --- |
| Причина / constraint | ADR / decision contract | малки заявки interactive, големи bounded; праговете са fixture, не load-test proof |
| Отхвърлени алтернативи | ADR options | all-sync, all-async; сравни latency/queue/UX |
| История / заместващи решения | Git и linked ADRs | старият ADR става superseded, не rewrite на историята |
| Ограничение / риск | README и relevant JavaDoc | route selection не прави execution, auth, DB, idempotency |
| Technical debt (технически дълг) | actionable issue/known limitations | липсва реален load test, owner и revisit trigger |
| Как се разширява | how-to + tests | approve threshold change, update contract, implementation, boundary oracle, snippets |
| Възстановяване | runbook / validated setup | prerequisites, mandatory vs optional steps, expected output, recovery |

## Bad → good

Bad: коментар „ако rows <= 1000 върни sync“, giant diagram на всеки private method, или PR body като единствена причина. Good: [ADR template](../../system-design/06-C4-ADR-REVIEWS.md), [canonical contract](SPECIFICATION.md), конкретен тест, кратък link от кода/README. Git history служи за доказателство за historical change, не за навигационен заместител на актуалното решение.

Примерна decision note за export routing (учебна, не accepted production ADR):

- Status: example/proposed; context: interactive latency, controlled resource budget; business owner to approve.
- Alternatives: sync-only, async-only, threshold-based, simpler max-limit.
- Decision: праг от fixture; assumptions: rows known, deterministic routing, няма cost measurements.
- Consequences: две execution paths, recovery complexity, stale count risk if deployed; test boundary semantics.
- Revisit: измерено p95/CPU/queue saturation, промяна в SLA, ownership.
- Debt entry: "Prove threshold with representative load and actual execution architecture"; owner = export service maintainer in a real project, status = not implemented in teaching lab; evidence = no performance test. Не създаваме фалшив production issue.

## Reproducible setup: как и защо

| Step | Mandatory? | Защо | Как проверяваме |
| --- | --- | --- | --- |
| JDK 25 | Да за proof script | compiler target и CI baseline | java/javac version, successful compile |
| Git + Python 3 | Да за gate | baseline и exact link/snippet comparison | unit tests и gate exit |
| Node/npm | Само за DOC-04 | Antora generator | actual HTML verification |
| Docker, Oracle | Не за този lab | няма runtime DB | не инсталираме ненужни компоненти |

Упражнение: [verify-policy.sh](antora-lab/verify-policy.sh) изпълни от clean checkout; отбележи version/permissions/expected output и какво става при липсващ prerequisite. За incident runbook посочи symptom, diagnostic evidence, remediation, rollback, escalation/owner. Не записвай реални passwords, токени или чувствителни данни в docs.

## Decision contract

Кога: non-obvious constraints, дорог/рисков architecture choice, setup с operational consequences. Кога НЕ: obvious getter/setter, всяка механична промяна на име. Gain: запазен reasoning и по-малко повторени решения; cost: писане, stale decisions, review. Simpler: decision note в module README; отделен ADR при значимо cross-module/необратимо решение. Proof: traceable links и reviewer може да възпроизведе setup/обясни alternative. Изход: следващият инженер разбира защо, не само как; няма измислени исторически събития.

## Оригинални източници
- [Christian Heitzmann — Devoxx 2026](https://www.youtube.com/watch?v=A8TBUalnfdc), SRT.
- [GDS architecture decisions](https://gds-way.digital.cabinet-office.gov.uk/standards/architecture-decisions.html), [C4](https://c4model.com/), [Javadoc with Style](https://www.simplexacode.ch/en/blog/2023/05/javadoc-with-style/).
