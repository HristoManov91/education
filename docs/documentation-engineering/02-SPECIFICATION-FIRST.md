# P1 · DOC-02 — Specification-first: expected, implemented and verified behavior

> [Лекция](https://www.youtube.com/watch?v=A8TBUalnfdc), ~45–47 min. Java 25 standalone lab, без Maven или Spring dependencies. Изборът на export policy е наше допълнение. Няма DB-specific behavior.

## 1. Реален казус

Прагът за синхронен export е договорен като включителен. Разработчик или coding agent пише строго по-малко вместо по-малко-или-равно. Ако „кодът е истината“, при 1000 реда новият тест може да очаква ASYNCHRONOUS и да приеме дефекта. Ако contract е източникът на нормативното поведение, тестът трябва да отхвърли този резултат.

| Артефакт | За какво е authoritative | За какво НЕ е |
| --- | --- | --- |
| Одобрена спецификация | expected behavior, invariants, examples, acceptance | доказателство за actual implementation |
| Source code | реализирана логика | автоматично правилна бизнес политика |
| Tests + logs | проверени cases и observed evidence | пълно покритие на всички inputs и версии |
| ADR | context, chosen and rejected alternatives | заместител на acceptance criteria |
| Git history | промени във времето | автоматично текущо изискване |

Авторът предлага specification да е Single Source of Truth (единствен нормативен източник). Наша прецизация: различни видове истина, ясна authority. Реалният production дефект се установява от код/observations, не от документ сам по себе си. При конфликт между одобрени бизнес правила и регулация е нужен domain/legal owner, не AI догадка.

## 2. Bad → good

Bad: „създай expected от SYNC_LIMIT“ или assert actual == actual. Такъв тест може да се адаптира при грешна промяна. Good: [canonical EXP-01–03](antora-lab/content/modules/ROOT/partials/export-contract.adoc) и [independent oracle](antora-lab/src/test/java/ExportPolicyProof.java), чиито expected values не са прочетени от production константите.

[ExportPolicy.java](antora-lab/content/modules/ROOT/examples/ExportPolicy.java) е реалният код; фрагментът долу е маркиран за автоматична drift проверка.

<!-- education-snippet: antora-lab/content/modules/ROOT/examples/ExportPolicy.java#export-route -->
```java
public static Route route(long rows) {
    if (rows <= 0 || rows > MAX_ROWS) {
        return Route.REJECT;
    }
    // Границата 1000 е включителна според бизнес договора.
    return rows <= SYNC_LIMIT ? Route.SYNCHRONOUS : Route.ASYNCHRONOUS;
}
```

[Спецификация](SPECIFICATION.md) → code → 11 boundary cases → [mutation proof](antora-lab/verify-policy.sh). Java test oracle използва explicit types и хвърля AssertionError (не JVM assert, който може да е изключен). Negative control компилира променен файл в temp директория: rows < SYNC_LIMIT вместо rows <= SYNC_LIMIT. Тестът трябва да се счупи конкретно при EXP-01, rows=1000, не при compilation error.

```bash
bash docs/documentation-engineering/antora-lab/verify-policy.sh
```

Expected (не измерен production резултат): 11 passed cases; negative variant fails specifically at 1000. CI [workflow](../../.github/workflows/documentation-quality.yml) изисква successful proof script.

## 3. Workflow при промяна

1. Определи scope и owner; запиши business rule, edge cases, error behavior, non-goals и acceptance examples.
2. Запиши traceability ID от contract към tests; при промяна първо review на очакването.
3. Напиши implementation и independent tests. Пази съществуващите negative controls.
4. Ако тест се провали, диагностицирай дали contract, код, тест или среда са грешни; не променяй трите едновременно „за зелен CI“ без решение.
5. Обнови използването, diagram, release/migration notes и показаните snippets в същия PR.

При legacy без specification: observations са факти за current behavior, не automatically desired behavior. Потвърди с domain owner, запиши unknown/assumption и създай characterization tests за запазване на поведението, после independent business tests за одобрените промени. [AI archaeology](../../ai/decision-engineering/04-AI-ARCHAEOLOGY.md).

## 4. Decision contract

Кога: бизнес/интеграционни правила, auth, financial boundaries, migrations, AI changes. Кога НЕ: за trivially internal refactoring е достатъчен existing contract + parity, не нова formal specification за всеки private method. Печалба: предотвратяваме self-confirming tests; цена: domain review и upkeep. По-просто: кратка decision table и boundary examples; formal methods само при оправдан риск. Proof: real compile/run и mutation. Ограничение: finite samples, не model checking или доказана performance. Изход: 1000 остава SYNCHRONOUS, защото това е договорът, не защото текущият код така е написал.

## Оригинални източници
- [Christian Heitzmann — оригинално видео](https://www.youtube.com/watch?v=A8TBUalnfdc), SRT 45–47 min.
- [JDK 25 Java language specification](https://docs.oracle.com/javase/specs/jls/se25/html/), [Java 25 javac](https://docs.oracle.com/en/java/javase/25/docs/specs/man/javac.html).
- [Existing AI decision engineering](../../ai/decision-engineering/README.md).

## Spec-driven delivery extension

[SDD-01–12](../../ai/agentic-development/spec-driven-development/README.md) — durable requirements/UC, executable traceability, actual API/PG and jOOQ generated schema, Hibernate parity, independent acceptance and brownfield governance. Existing material remains canonical for its own contracts. No automatic acceptance or live models.
