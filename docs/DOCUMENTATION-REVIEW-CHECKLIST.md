# Education — Documentation Review Checklist

> Приложи релевантните проверки за нов или разширен урок, configuration/behavior change или source migration. Не заменя [учебния шаблон](LEARNING-MODULE-TEMPLATE.md), [style guide](DOCUMENTATION-STYLE-GUIDE.md), code review или CI. Отбелязвай not applicable с причина, когато е важно.

## A. Читател, структура, знания

- [ ] Ясен ли е audience, altitude, входният проблем и learning outcome? Има ли start-here път?
- [ ] Документът обяснява ли why, context, rejected alternatives, constraints, trade-offs, failure и how to extend, а не просто преразказ на source?
- [ ] При значим избор има ли decision contract/ADR, статус, последствия и revisit? Известните debt/limitations ясно ли са записани?
- [ ] Българският текст е четим; термините са обяснени; examples са explicit typed Java; няма ненужна повторяемост?

## B. Authority и evidence

- [ ] Разделени ли са expected specification, actual implementation, verified test/measurement и unknown?
- [ ] Има ли конкретни positive/negative tests от независим acceptance oracle? Не са ли променени тестове само за да съвпаднат с дефект?
- [ ] Посочени ли са exact versions и preview/stable status? DB-dependent: PostgreSQL/Oracle сравнението, реалното evidence per engine и canonical DB index?
- [ ] Actual build/CI резултатите разграничени ли са от expected output, manual runbook, архитектурна бележка и непроверен експеримент?
- [ ] Авторските claims, наше допълнение и official sources разграничени ли са? Оригиналното видео/статия/код и specs са свързани, без неподкрепени твърдения?

## C. Изпълнимост и discoverability

- [ ] Setup prerequisites, mandatory/optional стъпки, причини, команды, expected result и cleanup са ясни; няма credentials?
- [ ] От README се стига директно до съответния source, config, tests, HTTP/SQL examples и canonical comparison?
- [ ] Диаграмата и version notes съответстват на текущия код и спецификацията?
- [ ] При точен snippet: използван ли е canonical include или opt-in marker; drift проверката минала ли е? Псевдокодът означен ли е?
- [ ] Няма нови broken relative file links. External URLs, fragments и сложен Markdown са review-нати ръчно, когато gate не ги покрива.
- [ ] Behavior change включва docs update в същия PR, или има обосновано „docs not affected“?
- [ ] Стари несвързани link issues не са замаскирани като нов success; [DOC-05](documentation-engineering/05-QUALITY-GATES.md) описва baseline.

## D. Обучителни тестове и интерактивност

- [ ] Приложен е [стандартът за обучителни тестове и интерактивни демонстрации](EDUCATIONAL-TESTS-AND-VISUALIZATIONS.md): rationale на български, реални concise observations при полезност, запазени assertions/coverage/negative cases.
- [ ] Ясно ли са разделени logical counters, expected/simulated и measured runtime? Output не влияе на синхронизация/тестова семантика и не съдържа secrets.
- [ ] Оценена ли е учебната полза от HTML? Ако има HTML: local file://, actual controls/reset, boundary/invalid cases, deterministic fixtures/parity, desktop/mobile и keyboard; README links към source/test и assumptions.
- [ ] Докладвани ли са действителните проверки и ограничения без fake PASS? Няма нова platform dependency или production промени извън одобрения scope.

## E. AI changes

- [ ] Агентът има canonical spec, ADR, relevant paths, allowed scope, test contract и version evidence?
- [ ] Unsupported assumption е обозначено и потвърдено от owner; AI не е източник на business authority?
- [ ] Няма измислени CI резултати, source/history, неоторизирани secrets/tool instructions или скрита промяна на expected behavior?

## PR review summary (пример)

- Contract changed: yes/no; approved rule IDs or reason.
- Documentation affected: paths/none + reason.
- Evidence: commands/tests actually executed and result; untested/manual items.
- Decisions, risks and follow-ups: explicit.

[DOC-01–06 учебна програма](documentation-engineering/README.md) · [CI workflow](../.github/workflows/documentation-quality.yml).
