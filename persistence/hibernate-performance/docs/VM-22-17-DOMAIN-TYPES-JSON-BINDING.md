# VM-22/17 — JSON collections, SQL ARRAY, stable enum codes и native binding

> [VM-22 основи](VM-22-ADVANCED-TYPES.md) · [Temporal/domain types](VM-22-TEMPORAL-AND-DOMAIN-TYPES.md) · [VM-17](VM-17-ADVANCED-HQL-JPQL.md) · [Advanced JSON SQL](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md). Java 25, Hibernate ORM 7.4 / Jakarta Persistence 3.2, PostgreSQL 17. Oracle 19c manual-only. [7 реални PG integration contracts](../src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java); всичките 7 метода преминаха CI в [PR #158](https://github.com/HristoManov91/education/pull/158).

## 1. Production проблем: Java collection не определя SQL типа

При обработка на рискови декларации имаме атрибути с променлива структура, поредица от стъпки, списък с етикети и измервания. Java List може да означава JSON array, SQL ARRAY или отделна релационна таблица. Еднаквият Java API не означава еднаква SQL семантика, възможности за индекс или транзакционна гранулярност.

| Избор | Добър за | Компромис |
| --- | --- | --- |
| JSON object / JSON array | metadata, документ с версионирана схема | SQL типове, сериализация, validation, цялостно обновяване на поле |
| SQL ARRAY | ограничена еднородна поредица, native SQL membership | dialect/driver, ограничени релационни constraints |
| @ElementCollection | отделни стойности с collection table | join и разход за update според mapping |
| Дъщерна entity | FK, собствен lifecycle, атрибутни constraints | допълнителен modeling и queries |
| Обикновена колона | често филтрирано стабилно бизнес поле | миграция при промяна на схемата |

Не използвай JSON/ARRAY за скриване на чужди ключове или за избягване на нормализация. Определи максимален размер и policy за липсващи/дублиращи се елементи. Не разчитай на Java validation за други writers.

## 2. Built-in Hibernate 7.4 срещу стари custom types

Историческите публикации за JSON collections и PostgreSQL arrays показват Hypersistence Utils. Това е полезен вариант при специфични типове и версии, но за basic ARRAY и JSON текущият Hibernate има вградени mappings. Не пренасяме старите @TypeDef или зависимост за Hibernate 5 в новия проект.

```java
@JdbcTypeCode(SqlTypes.JSON)
Map<String, String> attributes;

@JdbcTypeCode(SqlTypes.JSON)
List<String> steps;

@JdbcTypeCode(SqlTypes.ARRAY)
@Column(columnDefinition = "varchar(64)[]") // само PG fixture
List<String> labels;

@JdbcTypeCode(SqlTypes.ARRAY)
@Column(columnDefinition = "integer[]")
Integer[] readings;
```

В теста PG физическият тип на първите две колони трябва да е jsonb, а на вторите — character varying[] и integer[]. Без @ElementCollection basic array/collection може да получи dialect-specific fallback; не предполагай, че всяка база има същия тип. Не приемай columnDefinition за portable annotation. Отделяй DDL миграциите от ORM mappings; create-drop е само за тестовия fixture.

## 3. Mutability, dirty checking и version

Bad: mutable JSON с неясна equality semantics; вярваме, че всяка промяна на вложен обект ще се открие или че flush винаги изпраща само променените JSON paths.

Good: определяме value semantics, snapshot/deep-copy contract, версия и тест за no-op. При Map<String,String> и List<String> тестът променя managed стойностите на място, flush проверява SQL с @DynamicUpdate и version, после нова session чете резултата. Втори тест заменя колекциите с равни по съдържание стойности и очаква липса на UPDATE и version increment. Трети тест проверява in-place промени на basic ARRAY и NULL срещу празен масив.

Не обобщавай този резултат за произволни POJO, custom serializer, nested mutable elements, bytecode enhancement или всеки UserType. При mutable class са нужни смислени equals/hashCode и правилен MutabilityPlan; immutable replacement остава по-лесен за reasoning. Внимавай с defensive copy на входа/изхода. @DynamicUpdate може да изключи непроменени колони, но промяната на JSON поле не гарантира SQL jsonb_set или евтина физическа patch операция. Различни SQL shapes могат да намалят statement reuse. За native patch и refresh/version виж съществуващата [JSON глава](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md).

## 4. Stable enum codes: JPA 3.2

```java
enum Decision {
    PENDING_REVIEW("P"), ACCEPTED("A"), REJECTED("R");
    @EnumeratedValue final String code;
    Decision(String code) { this.code = code; }
}
// entity:
@Enumerated(EnumType.STRING)
@Column(length = 1, nullable = false)
Decision decision;
```

@EnumeratedValue е стандартен JPA 3.2 API. Полето трябва да е final и стойностите уникални, ненулеви и съвместими с EnumType (String за STRING; byte/short/int за ORDINAL). Не комбинирай converter и @Enumerated за едно поле. Обикновен STRING без това поле съхранява Java името; ORDINAL без него — позицията. Тестът проверява физическо "A", round-trip и HQL predicate, не само annotation.

Не сменяй автоматично стария mapping върху production schema. Добави allowed-code constraints през migration, разшири schema/readers преди нови writers, мигрирай старите стойности и едва тогава премахни старите. PG named enum има собствен SQL type и ordering/migration semantics; @JdbcTypeCode(SqlTypes.NAMED_ENUM) е отделен Hibernate вариант, не е проверен в този fixture. Oracle 19c обичайно използва VARCHAR2/NUMBER + CHECK. Историческата статия за custom enum code остана HTTP429; този раздел е основан на официалния JPA contract, не твърди нов прочит на нея.

## 5. Native SQL parameter typing: Hibernate mapping ≠ SQL operator type

Bad (детерминистичен negative control):

```sql
select id from vm116_type_contract
where attributes @> cast(:probe as varchar)
```

PG няма jsonb @> varchar оператор (SQLSTATE 42883). Това показва проблема независимо от настройката pgJDBC stringtype. Просто да използваме setParameter с String не е достатъчно, когато SQL очаква друг тип. Native query не наследява автоматично mapping-а на entity полето като HQL path parameter.

Good за вече сериализиран JSON string:

```java
var q = session.createNativeQuery("""
    select id from vm116_type_contract
    where attributes @> cast(:probe as jsonb)
    """, Long.class);
q.setParameter("probe", serializedJson, String.class);
```

Bind-ваме данните, не сглобяваме SQL. CAST е статична част от заявката; в теста апостроф в стойността и nonmatch case проверяват коректност. Невалиден JSON води до 22P02 и rollback, включително на предходен flushed UPDATE. При реално приложение serialize/validate с конфигурирания mapper, ограничи размера и не продължавай в aborted transaction. Параметризирането предотвратява интерпретирането на данните като SQL синтаксис, не замества authorization, JSON validation или ограниченията за размер. Не логвай sensitive payloads.

Алтернативи: JPA/HQL с attribute context за supported predicates; explicit Hibernate Type overload, когато действително разполагаш с подходящ mapped type; pgJDBC PGobject с jsonb чрез doWork за vendor-specific JDBC. Не копирай стари UserType/BasicType примери без version check. CAST на параметъра оставя колоната достъпна за подходящ индекс (реален plan се проверява отделно). CAST на самата колона към text променя semantics и може да загуби index applicability. Тук не измерваме plan/latency и не демонстрираме typed POJO bind с custom Type. Оригиналната статия за setParameter остава rate-limited; API и SQL контрапримерът са независимо проверени по официални източници.

## 6. PostgreSQL 17 ↔ Oracle 19c

| Contract | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| JSON storage | JSONB, JSON | VARCHAR2/CLOB/BLOB + IS JSON; размер и LOB избор |
| JSON predicate | @>, ->>, JSON path; GIN при подходящ workload | JSON_EXISTS/JSON_VALUE/JSON_TABLE; подходящ SQL/JSON index |
| Binding | String + CAST AS jsonb или vendor typed bind | JDBC string/LOB според DDL; SQL/JSON PASSING за values |
| Homogeneous collection | variable-length ARRAY, array operators, JDBC createArrayOf | named VARRAY/nested table, TABLE(), OracleConnection.createOracleArray |
| Ordering/duplicates | array пази позиция и дубликати; SQL membership не е equality | VARRAY пази order, nested table няма гарантиран ред при SQL retrieval |
| Null | SQL NULL vs empty array vs JSON null | NULL collection vs constructed empty collection; empty VARCHAR2 е NULL |
| Stable code | varchar/check, отделно named enum | VARCHAR2/NUMBER/check; миграция и NLS |
| Time | timestamptz instant/offset contract | TIMESTAMP WITH TIME ZONE / LOCAL TIME ZONE и JDBC representation |

[Oracle19c manual exercises](../VM-22-ORACLE-DOMAIN-BINDING-EXERCISES.md) — не е PG JSONB syntax translation. Изборът на SQL type е част от migration/driver contract. За time zones и DST вече има [отделна глава](VM-22-TEMPORAL-AND-DOMAIN-TYPES.md); не дублираме съществуващите тестове.

## 7. Evidence, trade-offs и граници

[7 PG17 tests](../src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) · [CI report guard](../../../.github/workflows/vlad-hibernate-performance.yml) · [Exercises](../EXERCISES-DOMAIN-TYPE-BINDING.md) · [NotebookLM](../NOTEBOOKLM-DOMAIN-TYPE-BINDING.md).

- Реална физическа SQL типизация и ORM round-trip, in-place JSON/array mutation, no-op update, stable enum bind, negative/positive native binding и rollback.
- Няма нова dependency, production entity, Hypersistence Utils runtime или Oracle execution. Mutable JSON тестът е за конкретните basic value types и версия; не е универсална гаранция.
- Остават UserType, native named enums, inet/range, money, specialized/ multidimensional arrays, encryption/polymorphic serialization и останалите Hibernate публикации за следващ преглед. Не ги отбелязваме като покрити по заглавие.

Run: `mvn -pl persistence/hibernate-performance -Ppostgres-integration -Dit.test=PostgresDomainTypeContractIT verify` (Docker required).

## Оригинални и официални източници

- [Vlad: Enum mapping (2017)](https://vladmihalcea.com/the-best-way-to-map-an-enum-type-with-jpa-and-hibernate/) — inspected sections, current JPA contract added separately.
- [Vlad: JSON collection (2017)](https://vladmihalcea.com/how-to-map-json-collections-using-jpa-and-hibernate/) и [JSON Map (2020)](https://vladmihalcea.com/java-map-json-jpa-hibernate/) — inspected public sections, native Hibernate instead of historical third-party types.
- [Vlad: ARRAY/List (2020)](https://vladmihalcea.com/postgresql-array-java-list/) и [Java/SQL arrays (2017)](https://vladmihalcea.com/how-to-map-java-and-sql-arrays-with-jpa-and-hibernate/) — inspected public sections; current built-in mapping differs from historical advice.
- [Vlad: native parameter guide](https://vladmihalcea.com/jpa-query-setparameter-hibernate/) и [custom enum codes](https://vladmihalcea.com/java-enum-custom-values/) — partial source, HTTP429.
- [Jakarta Persistence 3.2 EnumeratedValue](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/EnumeratedValue.html), [Hibernate 7.4 user guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/), [NativeQuery API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/query/NativeQuery.html).
- [PostgreSQL 17 arrays](https://www.postgresql.org/docs/17/arrays.html), [JSON types](https://www.postgresql.org/docs/17/datatype-json.html), [JSON functions/operators](https://www.postgresql.org/docs/17/functions-json.html).
- [Oracle 19c JSON storage](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/overview-of-storage-and-management-of-JSON-data.html), [Oracle JDBC collections](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/Oracle-collections.html).

## Продължение — custom и native types

[VM-22 Custom UserType/INET/RANGE/INTERVAL](VM-22-CUSTOM-AND-NATIVE-DOMAIN-TYPES.md) — отделни Java value/snapshot и JDBC binding contracts, PostgreSQL runtime и Oracle manual-only.
