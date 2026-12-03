# DD-04 · Always Valid Domain Model, atomicity и persistence

Аудитория: Java backend developer. Java 25, PostgreSQL 17 IT, Oracle 19c manual. Източник: [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU), 21–29 min. Нашите numeric/DB contracts са допълнение.

## Вход
Selected flags върху всички fares позволяват две избрани тарифи за една посока. Две setter операции създават временно невалидно състояние. Искаме изборът да принадлежи на Selection.

Bad: mutable flags и отделни deselect/select. Good: immutable map Direction → Fare, private constructor и replace operation. Draft е валиден Selection, но не валиден Booking. [Спецификация](SPECIFICATION.md) определя цената, completeness и overflow. Total overflow се отхвърля при изчисляване и booking creation; не твърдим, че всеки draft може да бъде ценообразуван.

[Canonical Java source](src/main/java/bg/hristomanov/education/designdebt/CruiseModels.java):

<!-- education-snippet: src/main/java/bg/hristomanov/education/designdebt/CruiseModels.java#selection-replace -->
```java
public Selection select(Fare fare) {
    Objects.requireNonNull(fare);
    Map<Direction, Fare> next = new EnumMap<>(Direction.class);
    next.putAll(fares);
    next.put(fare.direction(), fare);
    return new Selection(next);
}
```

Map.copyOf пази snapshot, Fare е immutable record, цена е EUR cents long; Math.addExact предотвратява silent overflow. [JUnit proof](src/test/java/bg/hristomanov/education/designdebt/CruiseModelsTest.java) проверява replacement, old snapshot, unmodifiable map, incomplete booking, total, overflow.

## Три различни вида гаранции
| Ниво | Гаранция | Ограничение |
| --- | --- | --- |
| Domain operation | Един валиден резултат без междинен mutable state | Два callers могат да създадат различни snapshots |
| Thread safety | Immutable state не се променя | Не решава lost update при publication |
| Database transaction | Constraints + version predicate + commit | Не гарантира бизнес правило при bypass/друг writer |

## PostgreSQL 17 ↔ Oracle 19c
| Принцип | PG17 | Oracle19c |
| --- | --- | --- |
| Един избор за посока | composite PK(selection_id,direction) | същият PK |
| Non-null и price | NOT NULL, CHECK, bigint | NOT NULL, CHECK, NUMBER(19,0) + long range |
| Blank fare ID | trim + length check | empty string е NULL; TRIM(fare_id) IS NOT NULL |
| Replace | UPDATE един ред, rollback | UPDATE един ред, rollback |
| Concurrent booking | conditional UPDATE status/version, read committed | същият подход, row lock и re-evaluation; провери manual |
| DDL | много DDL са transactional | implicit commit |

[PG17 proof](../../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresDesignDebtIT.java) — duplicate key, invalid input, rollback, concurrent transitions, stale version. [Oracle manual](../../../../database/sql-labs/sql/oracle/dd-design-debt.sql) — disposable schema, две sessions. SQLSTATE 23505/23502/23514 vs ORA-00001/01400/02290. CHECK не заменя NOT NULL. DB whitespace rules са ограничени до SQL trim, не идентични с Java isBlank. Реалната complete-selection гаранция (две rows) изисква отделен aggregate/transactional contract, не само PK. Няма JPA mapping или cross-row completeness constraint в този lab. Виж [transaction labs](../../../../database/transaction-labs/README.md).

## Decision contract
Кога: структурни invariants и domain operations, concurrent writers. Кога НЕ: не превръщай всеки read DTO в aggregate; validate at correct boundary. Gain: по-малко invalid states; cost: copies, constraints и retry/conflict handling. По-просто: unique key и един authoritative write. Proof: Java assertions + actual PG17 integration; Oracle manual-only. Изход: една тарифа за посока, а конкурентно завършване има максимум един winner.

## Източници
- [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU); [Java 25 Map](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/Map.html), [Math](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/Math.html).
- [PG17 constraints](https://www.postgresql.org/docs/17/ddl-constraints.html), [isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [Oracle constraints](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/constraint.html), [Oracle concurrency](https://docs.oracle.com/en/database/oracle/oracle-database/19/cncpt/data-concurrency-and-consistency.html).
