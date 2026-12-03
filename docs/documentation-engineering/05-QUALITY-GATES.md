# P1 · DOC-05 — Documentation quality gates: link regressions и snippet drift

> Наше engineering допълнение към Docs as Code и автоматично включване на source от [лекцията](https://www.youtube.com/watch?v=A8TBUalnfdc), ~16–29 min. Python 3 stdlib, Git; без нов Maven dependency и без remote HTTP сканиране.

## Вход

Обновяваме source, местим клас или преименуваме README. В друг неизменен урок остава broken relative link. Markdown example вече не съвпада с кода. Зеленият Maven build не доказва, че материалът може да се използва. Но въвеждане на blanket strict gate върху стотици legacy docs може да спре всеки PR за несвързана стара грешка.

## Bad → good

- Bad: проверяваме само файловете, които са променени. Изтриването на target чупи неизменен README.
- Bad: ignore на всички link errors или "green" при липсващ scanner/report.
- Good: сканираме tracked Markdown в current checkout и baseline worktree. Блокираме **нови** missing relative link targets (source document + normalized target); старите се отчитат като debt. Всеки opted-in snippet трябва да е валиден независимо от baseline. Не твърдим, че всички стари docs са чисти.

[doc_gate.py](quality/doc_gate.py) проверява относителни inline Markdown file/directory links, URL-encoded path и target containment, case-sensitive tracked path; file portion при #fragment. Пропуска fenced code и simple inline-code examples. Това е ограничен parser subset, не CommonMark parser. Не валидира remote URL availability, fragment existence, reference-style links, complex HTML, escaped/nested link syntax. При нужда избери mature linter/renderer. External official sources се review-ват ръчно/version-aware.

## Opt-in exact snippet contract

Сложи Asciidoctor-style // tag::name[] и // end::name[] в Java source; Markdown marker непосредствено пред java fence. Пътят е relative към документа. Пример за **синтаксиса** (не активен marker):

````markdown
<!-- education-snippet: path/to/Example.java#name -->
```java
return 42;
```
````

Реалният пример е в [DOC-02](02-SPECIFICATION-FIRST.md). Gate сравнява source tag body с показания Java block, позволява общо indentation, outer blank lines и trailing whitespace. Невалиден/липсващ/дублиран tag, untracked source, nested tag, malformed marker или unclosed fence блокира. Source edits се проверяват и когато Markdown не е променен. Не маркирай pseudo-code/съкратени илюстрации като exact snippet; ясно ги обозначи.

## README → код → proof

- [16 offline unit tests](quality/test_doc_gate.py): allowed links, missing/case mismatch, encoded spaces, baseline regression, deletion, fence and inline code, source-only edit, stale/malformed/unclosed marker, duplicate tags.
- [Baseline script](quality/check-against-base.sh): Git worktree в temp директория, пълно tracked сканиране на двете версии, cleanup.
- [CI workflow](../../.github/workflows/documentation-quality.yml): unit tests, gate, Java proof и isolated Antora build. Read-only token и без publishing.

```bash
python3 -m unittest discover -s docs/documentation-engineering/quality -p 'test_*.py' -v
bash docs/documentation-engineering/quality/check-against-base.sh origin/main
# По желание strict inventory: всички текущи missing targets са failure.
python3 docs/documentation-engineering/quality/doc_gate.py --require-snippet
```

Локално git add на новите файлове, защото gate проверява tracked index paths; baseline ref трябва да е fetch-нат. За explicit review на base vs head в CI използваме точния PR base SHA. Gate не проверява дали Markdown е удобен, Bulgarian text е ясен или спецификацията е одобрена. Това остава [review checklist](../DOCUMENTATION-REVIEW-CHECKLIST.md). Няма автоматично rewriting на docs/source/test за да стане зелено.

### При прекъсване на CI

Липсващ CI run не е успешен run. Зеленият Merge бутон може да означава само липса на merge conflicts, ако проверките не са задължителни по branch protection. След инцидент провери [официалния статус на GitHub](https://www.githubstatus.com/), точния PR head commit и действителните резултати от очакваните jobs. Ако triggering event е пропуснат и няма run за повторно изпълнение, задействай нов PR synchronize event чрез reviewed commit в същия branch. Не създавай дублиращ PR и не заобикаляй quality gate. Мърджвай само при потвърдено успешно изпълнение на приложимите проверки върху актуалния commit.

## Decision contract

Кога: evolving repository, linked modules, exact snippets, CI. Кога НЕ: не добавяй custom parser, ако existing mature linter покрива contract с приемлива цена. Gain: deterministically catch механични regressions; cost: parser maintenance, false positives/negatives и CI time. По-просто: explicit links и review; след това opt-in gate. Proof: positive and adversarial unit cases, repository compare и actual site output. Изход: moved source/changed snippet не минава незабелязано, а стар unrelated debt не блокира нов PR.

## Оригинални източници
- [Christian Heitzmann — Devoxx 2026](https://www.youtube.com/watch?v=A8TBUalnfdc), предоставен SRT.
- [CommonMark](https://spec.commonmark.org/0.31.2/), [GFM](https://github.github.com/gfm/), [AsciiDoc tagged includes](https://docs.asciidoctor.org/asciidoc/latest/directives/include-tagged-regions/), [git worktree](https://git-scm.com/docs/git-worktree), [GitHub Actions secure use](https://docs.github.com/en/actions/reference/security/secure-use).
