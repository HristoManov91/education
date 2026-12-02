# VM-22/17 — JSON collections, SQL ARRAY, stable enum codes и native binding

> [VM-22 основи](VM-22-ADVANCED-TYPES.md) · [Temporal/domain types](VM-22-TEMPORAL-AND-DOMAIN-TYPES.md) · [VM-17](VM-17-ADVANCED-HQL-JPQL.md) · [Advanced JSON SQL](../../../database/sql-labs/docs/VM-22-23-ADVANCED-JSON.md). Java 25, Hibernate ORM 7.4 / Jakarta Persistence 3.2, PostgreSQL 17. Oracle 19c manual-only. [10 реални PG integration contracts](../src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java); седемте първоначални метода преминаха CI в #158, трите допълнителни в [#161](https://github.com/HristoManov91/education/pull/161).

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

Не сменяй автоматично стария mapping върху production schema. Добави allowed-code constraints през migration, разшири schema/readers преди нови writers, мигрирай старите стойности и едва тогава премахни старите. PG named enum има собствен SQL type и ordering/migration semantics; виж section 8 за новия explicit @JdbcTypeCode(SqlTypes.NAMED_ENUM) contract (passed #161). Oracle 19c обичайно използва VARCHAR2/NUMBER + CHECK. Историческата статия за custom enum code остана HTTP429; този раздел е основан на официалния JPA contract, не твърди нов прочит на нея.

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

[10 PG17 tests](../src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) · [CI report guard](../../../.github/workflows/vlad-hibernate-performance.yml) · [Exercises](../EXERCISES-DOMAIN-TYPE-BINDING.md) · [NotebookLM](../NOTEBOOKLM-DOMAIN-TYPE-BINDING.md).

- Реална физическа SQL типизация и ORM round-trip, in-place JSON/array mutation, no-op update, stable enum bind, negative/positive native binding и rollback.
- Няма нова dependency, production entity, Hypersistence Utils runtime или Oracle execution. Mutable JSON тестът е за конкретните basic value types и версия; не е универсална гаранция.
- UserType/inet/range и calendar/money вече са разгледани в свързаните глави; section 8 добавя само липсващите specialized contracts и source notes.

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

## 8. Specialized types — само липсващите contracts (AG1b3)

### Version applicability

| Проверена версия / източник | Поведение и препоръка |
| --- | --- |
| Hibernate 5 historical articles (2016–2021) | Custom JSON/array types, старите `@TypeDef` и string-based `@Type`; не копирай в 7.4 |
| Hibernate 6.0 | Built-in JSON и basic arrays са документирани; `hibernate.type.json_format_mapper` позволява избор на mapper |
| Hibernate 6.3 | `SqlTypes.NAMED_ENUM` е въведен; explicit named enum mapping, не просто STRING |
| Hibernate 6.5 | Global preference за native named enums (incubating, default false в 7.4); не променяме глобалната настройка |
| Hibernate 7.4 / Boot 4.1.1 BOM / JDK25 / PG17 | Текуща лаборатория; explicit `jackson3` JSON mapper и per-field named enum; трите нови метода преминаха CI в #161 |
| Jackson 2 vs 3 | Databind пакетите стават tools.jackson.*; jackson-annotations остава com.fasterxml.jackson.annotation. Jackson 3 builder API, не копирай старите mutable ObjectMapper/serializer примери |
| Oracle19c vs PG17 | JSON storage и collection types се различават; Oracle manual-only; не приписваме native JSON type от Oracle21c на 19c |

Версиите на Hibernate/Jackson/driver са тези от текущия BOM/module; не твърдим непроверен exact resolved patch или въвеждаща версия на Jackson3JsonFormatMapper. [Hibernate 6.0 guide](https://docs.hibernate.org/orm/6.0/userguide/html_single/) · [6.3 SqlTypes](https://docs.hibernate.org/orm/6.3/javadocs/org/hibernate/type/SqlTypes.html) · [7.4 MappingSettings](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/cfg/MappingSettings.html) · [Jackson 3 migration](https://github.com/FasterXML/jackson/blob/main/jackson3/MIGRATING_TO_JACKSON_3.md).

### Полиморфен JSON: schema discriminator вместо Java class name

Когато risk rule list съдържа ScoreRule и ChannelRule, конкретният Java тип трябва да се възстанови при read. Не включвай глобално default typing с произволни class names от записан JSON: това свързва DB схемата с refactor на Java packages и може да разшири опасно deserialization surface. Използвай stable logical names и explicit allowed subtypes:

```java
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
@JsonSubTypes({
    @JsonSubTypes.Type(value = ScoreRule.class, name = "score"),
    @JsonSubTypes.Type(value = ChannelRule.class, name = "channel")
})
public sealed interface Rule permits ScoreRule, ChannelRule {}
```

[Съществуващият contract](../src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) проверява immutable record wrapper с list, actual JSONB kind fields, round-trip и отказ на unknown kind при четене на иначе валиден JSON. Няма arbitrary class-name loading, default typing или доказателство за цялостна security policy. При schema evolution първо добави compatible readers, после writers; не променяй persisted kind при rename на class. Ограничения за размер/полета, домейн validation, unknown/missing kind policy и external writers остават нужни. Алтернатива: normalized child table или един versioned DTO с explicit validation. При Oracle19c JSON_EXISTS/JSON_TABLE може да чете kind, но IS JSON не доказва допустим subtype.

### PostgreSQL native ENUM и typed JDBC arrays

```java
@Enumerated(EnumType.STRING)
@JdbcTypeCode(SqlTypes.NAMED_ENUM)
Vm116ReviewStage stage;
```

За разлика от VARCHAR+CHECK, PostgreSQL enum е именуван SQL тип с отделна DB lifecycle/ordering. Тестът проверява pg_type.typtype=e, HQL bind, отхвърлен непознат label и JDBC `createArrayOf(actualTypeName, String[])` + ANY(?) с освобождаване на Array. Това е scalar ORM mapping + JDBC enum array **не** ORM enum-array mapping. Не предполагай, че native DB labels са stable business codes или ordering следва Java declaration (генерираният DDL може да подреди labels различно). При production управлявай CREATE TYPE/ALTER TYPE с migration; добавяне/rename/removal и commit boundary са отделни schema compatibility решения. Oracle19c: VARCHAR2/NUMBER + CHECK или lookup FK; няма PG named enum contract. Не променяй вече работещ stable code mapping само заради тип.

### Многомерни ARRAY: форма, граници и ограничения

В PG17 `integer[2][2]` в DDL не налага размер или брой измерения; редовете на многомерна стойност трябва да са rectangular (с еднаква дължина), lower bound може да не е 1. Java arrays започват от 0. Новият JDBC/SQL тест приема едномерен масив в така декларирана колона, проверява 2D value и invalid ragged literal, после изричен CHECK за 2x2 с 1-based bounds. Използваме `(predicate) IS TRUE`, защото UNKNOWN иначе преминава CHECK, например при empty array. Няма ORM multidimensional или custom EnumArrayType proof. За независими edits/FK, sparse/ragged data предпочитай normalized table; JSON ако структурата действително е документ. Oracle19c VARRAY има лимит, но не е PG multidimensional type; таблица (grid_id,row_no,col_no,value) с PK и range checks е преносима алтернатива.

### Прегледани, но без нови реализации

- [Encrypted JSON (2020-09-02)](https://vladmihalcea.com/encrypt-decrypt-json-jpa/): исторически lifecycle callbacks трансформират полета. Не копирай мутация на managed plaintext при flush/load: повторен flush, merge, cache, audit, logs и bypass от native/bulk writers могат да нарушат contract. При нужда избери explicit encryption boundary с authenticated encryption, управление/ротация на ключове и проверена библиотека. Encrypted values не запазват нормалните range/search predicates; plaintext metadata остава видимо. Oracle TDE/PG storage encryption е друг threat model. Няма нов crypto код или runtime claim.
- [ColumnTransformer (2017)](https://vladmihalcea.com/how-to-encrypt-and-decrypt-data-with-hibernate/): друга техника, не lifecycle mutation. Hibernate 7.4 [ColumnTransformer](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/ColumnTransformer.html) използва SQL read/write expressions; write има точно един JDBC placeholder, read няма. Ако read не обръща точно write, ORM state може да е несинхронизиран. Историческият PG pgcrypto/current_setting пример не е production key-management plan. Не поставяй ключове в mappings/config/logs; pool/session cleanup, rotation, access to plaintext, backups и threat model са отделни изисквания. Oracle DBMS_CRYPTO/TDE не са пряк portable заместител. Архитектурна бележка, без нов crypto код или runtime claim.
- [Custom ObjectMapper (2018-03-08)](https://vladmihalcea.com/hibernate-types-customize-jackson-objectmapper/): исторически Hypersistence-specific property; текущият Hibernate използва `hibernate.type.json_format_mapper` и [Jackson3JsonFormatMapper(JsonMapper)](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/type/format/jackson/Jackson3JsonFormatMapper.html). Не приемай, че web ObjectMapper/JsonMapper автоматично е persistence mapper. Версионирай format, precision и unknown-field policy; не закръгляй money в generic serializer. Няма нов global custom mapper runtime; explicit jackson3 selection е само в теста.
- [No Dialect mapping for JDBC type (2018-08-22)](https://vladmihalcea.com/hibernate-no-dialect-mapping-for-jdbc-type/): legacy native scalar extraction и Types.OTHER. JPQL attribute mapping е известен, native result не винаги е. В 7.4 проверявай dialect, result type, explicit scalar/result mapping, projection или native CAST AS text с explicit parse. Не регистрирай всеки OTHER като JSON (inet/range/enum също могат да са OTHER). Не копирай стар registerHibernateType/custom dialect API. Това е read-side note, различно от write-side parameter binding; няма нов scalar extraction test.
- [Multidimensional arrays (2020-01-14)](https://vladmihalcea.com/multidimensional-array-jpa-hibernate/): Hypersistence 2.9 historical example, извличаме shape semantics, не добавяме зависимост за всяка алтернатива.

[Polymorphic JSON (2021-10-28)](https://vladmihalcea.com/polymorphic-json-objects-hibernate/) · [PG17 enum](https://www.postgresql.org/docs/17/datatype-enum.html) · [PG17 arrays](https://www.postgresql.org/docs/17/arrays.html). Enum array, SQL Server JSON, custom serializer и HSQLDB array original URLs върнаха HTTP429 — остават partial; official current documentation е независимо доказателство, не прочит на оригинала. Oracle examples остават manual-only. Трите нови метода са в наличната suite; няма нова учебна глава или Maven dependency.

## AJ4 — binding, cloning and arrays

[Native parameter guide (2020)](https://vladmihalcea.com/jpa-query-setparameter-hibernate/) и [custom JSON serializer (2018)](https://vladmihalcea.com/how-to-customize-the-json-serializer-used-by-hibernate-types/) вече са директно достъпни. При native JSONB bind Java List/POJO сам по себе си не идентифицира SQL типа; използвай доказания typed bind или explicit text/CAST contract, не SQL string concatenation или общ Types.OTHER→JSON registry. Историческият Hypersistence Utils serializer SPI включва clone; clone/deep-copy semantics влияят върху dirty checking и не са същото като JSON HTTP formatting. Native Hibernate format mapper и JavaType/MutabilityPlan са отделни механизми; няма нов custom serializer runtime.

[PG enum ARRAY (2018)](https://vladmihalcea.com/map-postgresql-enum-array-jpa-entity-property-hibernate/) също е директно достъпен; използва version-specific Hypersistence Utils EnumArrayType. Scalar NAMED_ENUM и typed JDBC array test не доказват ORM enum-array mapping. Съхранявай еднозначно DB type/label, мигрирай SQL типа, валидирай unknown labels. SQL Server JSON и HSQLDB arrays остават partial; индексираното им съдържание е историческо vendor-specific (не доказва modern native types). Не добавяме драйвер или third-party тип само за дублиране; Oracle19c JSON storage и collection types остават отделни manual-only contracts. Вж. [AJ4 ledger](../../../docs/sources/vlad-mihalcea/FINAL-RECONCILIATION.md).

## Финална проверка — исторически SQL Server JSON и HSQLDB ARRAY

[SQL Server JSON (2019)](https://vladmihalcea.com/sql-server-json-hibernate/) показва text-based NVARCHAR, ISJSON constraint, JSON_VALUE за scalar, JSON_QUERY за document/array и explicit native result mapping. SQL Server типът се пише NVARCHAR, не NVARCHAR2 (Oracle). [Microsoft native json type](https://learn.microsoft.com/en-us/sql/t-sql/data-types/json-data-type) описва отделна binary storage възможност за SQL Server 2025/Azure; провери edition, release и JDBC/dialect compatibility, не пренасяй старото описание на NVARCHAR върху всички актуални SQL Server версии. PG17 jsonb и Oracle19c VARCHAR2/CLOB/BLOB + IS JSON имат собствени operator/type/DDL contracts. Тук няма SQL Server runtime или измерване.

[HSQLDB ARRAY (2018)](https://vladmihalcea.com/hibernate-hsqldb-array-type/) демонстрира legacy custom types, nullable arrays и bound equality. Не копирай старите @TypeDef или твърдението, че Hibernate няма native arrays, към Hibernate 7.4. Съществуващата PG17 лаборатория не доказва HSQLDB или Oracle collection support. Двата оригинала са проверени по индексираното им съдържание; директният достъп остава непотвърден. Не добавяме драйвер или duplicate suite.
