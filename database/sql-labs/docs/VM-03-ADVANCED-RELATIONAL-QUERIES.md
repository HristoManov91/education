# VM-03 · Advanced relational queries — LATERAL и relational division (P1)

## Production case
За всяка камера трябва да върнем последните две преминавания, включително камери без записи. Друг филтър търси превозни средства с всички изисквани тагове. Naive: глобален LIMIT 2 след JOIN или DISTINCT с WHERE tag IN (...). Първият ограничава целия result set, вторият означава поне един matching tag, не всички.

## LATERAL и top-N per parent

```sql
SELECT p.id, e.id
FROM parents p
LEFT JOIN LATERAL (
    SELECT id, occurred FROM events
    WHERE parent_id=p.id
    ORDER BY occurred DESC, id DESC
    LIMIT 2
) e ON true
ORDER BY p.id, e.occurred DESC, e.id DESC;
```

LATERAL subquery може да реферира предходен FROM item. LEFT JOIN запазва parent без matches, CROSS/INNER JOIN го пропуска. ORDER BY вътре избира кои два реда, отвън гарантира result order. Tie-breaker id е задължителен за stable top-N. Composite index (parent_id, occurred DESC, id DESC) е кандидат за ефективен ограничен seek за всеки parent. Planner може да избере друг execution strategy; не приемай, че LATERAL задължително изпълнява физически отделен subquery за всеки ред.

Алтернатива: ROW_NUMBER() OVER (PARTITION BY parent_id ORDER BY occurred DESC,id DESC), филтриране rn<=2 в JOIN condition. При много parents/голям дял от events window подходът може да е по-подходящ. При малко родители и селективен индекс LATERAL позволява bounded retrieval. При 1:many JOIN без bound рискуваме голям result set. Oracle 19c поддържа LATERAL/CROSS APPLY/OUTER APPLY с ограничения; SQL Server използва APPLY. Тук не тестваме тези диалекти.

## Relational division — какво означава „всички“?

```sql
SELECT p.id FROM parents p
WHERE NOT EXISTS (
    SELECT 1 FROM (VALUES ('A'),('B')) required(tag)
    WHERE NOT EXISTS (
        SELECT 1 FROM tags t WHERE t.parent_id=p.id AND t.tag=required.tag
    )
);
```

Формулираме „няма изискване, за което липсва match“. Това позволява допълнителен C. Ако бизнесът иска само allowed values, отделно проверяваме NOT EXISTS на забранен child. Тогава parent без children удовлетворява условието (vacuous truth); ако трябва поне един child, добавяме EXISTS. При exact-set matching комбинираме двете проверки. Null policy: тук tag NOT NULL (PK); при nullable tag използвай explicit IS NULL / IS DISTINCT FROM според contract, иначе NOT IN и UNKNOWN могат да скрият нарушение.

| Подход | Проблем / кога | Кога НЕ | Печалба / цена | Алтернатива |
| --- | --- | --- | --- | --- |
| LATERAL | bounded top-N per selected parent, correlated computation | голяма част от всички children | читаем query, потенциално ограничен seek; dialect/plan complexity | window function |
| Double NOT EXISTS | всички required values, set containment | само един match | explicit semantics, няма duplicated parent; nested query/index design | GROUP BY/HAVING COUNT(DISTINCT tag) при deduplicated requirements |
| NOT EXISTS forbidden | no disallowed child | когато всъщност търсим всички required | ясно universal condition; empty-set и NULL policy | explicit aggregate or exact-set conjunction |

## Доказателство
[PostgresAdvancedSqlIT](../src/test/java/bg/hristomanov/education/sql/PostgresAdvancedSqlIT.java): lateralTopNPreservesParentsAndUsesStableTieBreaker сравнява window и LATERAL, показва missing parent при INNER, проверява tie. allRequiredTagsIsNotTheSameAsEveryChildBeingAllowed доказва at least one, all required, only allowed, exact set и empty parent. Няма benchmark за latency; измервай реален план и IO според workload.

Изход: напиши top-1 за parent без children и обясни разликата между required set и allowed set. [VM-03](VM-03-CTE-WINDOWS.md), [VM-13](../../../persistence/hibernate-performance/docs/VM-13-DTO-PAGINATION.md).

Източници: [Vlad — LATERAL (2020)](https://vladmihalcea.com/sql-lateral-join/), [parent rows and filtering (2018)](https://vladmihalcea.com/sql-query-parent-rows-all-children-match-filtering-criteria/), [PostgreSQL 17 table expressions](https://www.postgresql.org/docs/17/queries-table-expressions.html). Нашата exact-set/empty-set fixture е самостоятелна адаптация.

## Oracle 19c — сравнение на диалектите

Oracle 19c: `OUTER APPLY (SELECT ... ORDER BY ... FETCH FIRST 2 ROWS ONLY)` запазва parent без matches; `CROSS APPLY` го пропуска. Двата диалекта поддържат двойно NOT EXISTS, но Oracle 19c няма PostgreSQL FROM (VALUES ...) syntax; използвай SELECT 'A' FROM dual UNION ALL SELECT 'B' FROM dual. Празен VARCHAR2 string се третира като NULL. Виж пълния пример в сравнението.

[Подробно PostgreSQL 17 ↔ Oracle 19c сравнение, Oracle SQL и проверими ръчни сценарии](VM-20-ADVANCED-POSTGRESQL-ORACLE.md#relational). **Oracle validation: manual-only**; PostgreSQL tests не доказват Oracle behavior.

## Chained correlated blocks and report grain

[VM-01/03](VM-01-03-RELATIONAL-CARDINALITY.md) extends the existing top-N LATERAL and division material with scalar zero/one/many rows, chained LATERAL versus CROSS APPLY, scalar aggregate versus grouped empty result, independent preaggregations and scope errors. PG17 runtime tests; Oracle19c manual-only.
