# VM-10 — Entity identity, shared primary key and association entities (P1)

> [Основен VM-10](../../repository-unit-of-work/VM-10-MAPPINGS-CASCADE-ORPHAN.md) · [DB индекс](../../../database/README.md) · Java 25, Hibernate 7.4. Авторски учебни примери, не копие на оригиналните статии. [MappingExamples](../src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java), [test contract](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java). Основните H2/PG17 contracts са мърджнати; AG2a добави три shared метода, преминали CI в #162. Oracle 19c: manual-only.

## 1. Production case — identity се променя след persist

Приложението събира нови tickets в HashSet, после Hibernate присвоява ID. Ако hashCode зависи от ID, обектът може вече да е в грешния bucket. При merge, detached entities и proxy същият ред може да има различни Java instances. Referential equality не е persistence identity.

Naive (generated id):
```java
@Override public int hashCode() { return Objects.hash(id); }
```
Дори equals с проверка на non-null ID не поправя променен hash след insert. Две transient entities с null ID не трябва автоматично да са равни.

В нашия non-inheritance Ticket:
```java
@Override public boolean equals(Object other) {
    if (this == other) return true;
    return other instanceof Ticket ticket
            && getId() != null && getId().equals(ticket.getId());
}
@Override public int hashCode() { return Ticket.class.hashCode(); }
```
Стабилен hash, reflexive equality, different transient instances distinct, persisted ID identifies row. Getter access позволява Hibernate proxy да работи с identifier; тестът използва proxy в отворена session. Не обещаваме, че всяко equals/hashCode извикване върху uninitialized detached proxy е безопасно. Inheritance изисква отделна equality policy (не копирай instanceof при различни entity subtypes с overlapping identifiers). Не включвай lazy collections, mutable labels или associations в equals/hashCode/toString; могат да предизвикат loading, recursion и нестабилност.

| Подход | Кога | Кога НЕ / trade-off |
| --- | --- | --- |
| Immutable natural key | действително stable unique key, assigned at construction | mutable/nullable business value; DB normalization/collation must match domain |
| Generated ID + stable class hash | small bounded entity sets, one entity type | hash collisions for large sets; prefer ID/DTO collection |
| Assigned ID/UUID | identity needed before persist | generation/storage/index cost; enforce DB uniqueness |
| Object identity only | strictly single persistence context, no cross-session comparison | detached/merge/collections crossing contexts |

[Equality test](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) generatedIdDoesNotBreakHashCollectionAndDetachedEquality checks two transient entities, HashSet before/after persistence, proxy symmetry and detached instance. HashSet iteration cost is not benchmarked.

## 2. One-to-one with shared primary key — @MapsId

Account can have at most one optional settings row. Naive separate settings ID + FK without UNIQUE allows duplicate settings. Bidirectional optional one-to-one on parent may require fetching whether a child exists; LAZY annotation alone isn't a guarantee.

```mermaid
erDiagram
  ACCOUNT ||--o| ACCOUNT_SETTINGS : "shared PK / FK"
  ACCOUNT {
    bigint id PK
  }
  ACCOUNT_SETTINGS {
    bigint account_id PK, FK
    string language
  }
```

```java
@Id @Column(name = "account_id")
private Long id;
@MapsId
@OneToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "account_id", nullable = false)
private Account account;
```

Child obtains identity from parent association, not a second generator. Parent can exist without child; child cannot exist without parent. No parent-side mapped field is needed: find(AccountSettings.class, accountId) returns child or null. Use when child identity/lifecycle is intrinsically tied to parent. Don't use if child needs independent identity, can move between parents, or one-to-many is possible. Alternative separate ID + NOT NULL UNIQUE FK (extra index, independent identity) or same table when data/lifecycle/access align. A one-to-one annotation cannot replace DB PK/FK/unique constraints.

[MapsId test](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) mapsIdSharesPrimaryKeyAndForeignKeyAndAllowsAbsentOptionalChild proves shared ID, absent child and duplicate child rejection. Does not benchmark N+1 or guarantee laziness on all mappings/providers.

## 3. Many-to-many with payload — association entity

Team membership has role; mapping only @ManyToMany loses role lifecycle and makes row-level modification unclear. Map Membership as entity with composite key (team_id, member_id), two @ManyToOne, @EmbeddedId and @MapsId for each key component. PK prevents duplicate pair; link deletion must not delete either team or member.

```mermaid
erDiagram
  TEAM ||--o{ MEMBERSHIP : has
  MEMBER ||--o{ MEMBERSHIP : joins
  MEMBERSHIP {
    bigint team_id PK, FK
    bigint member_id PK, FK
    string role_name
  }
```

Use a value-based serializable embeddable key, stable parent IDs before creating link, explicit role update and no CascadeType.REMOVE to shared parents. For repeated membership history use a separate event/history entity or surrogate ID with appropriate uniqueness, not overwrite previous participation. Alternative pure many-to-many for genuinely payload-free relationship; link entity costs extra model/query complexity but permits validation, audit and targeted updates. Choose indexes for both traversal directions if required; composite PK (team_id,member_id) does not generally replace a leading member_id index.

[Association test](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java) associationEntityHasStableCompositeKeyPayloadAndUniquePair proves payload update, duplicate rejection and parent survival after deleting link.

## 4. PostgreSQL 17 ↔ Oracle 19c

The JPA identity and @MapsId principles are engine-independent. Physical DDL, ID generation and text equality are not. PG bigint / Oracle NUMBER(19) are typical Long mappings; Oracle DATE contains time, Oracle empty string is NULL, collation/CHAR padding and case handling can alter a natural key. Define nonblank key normalization deliberately and use matching DB constraints. PK/FK behavior is shared; PG violation 23505/23503 and Oracle ORA-00001/02291/02292 require engine-aware classification, rollback the unit. Oracle DDL implicitly commits; separate test DDL from business transactions.

Manual Oracle shared-PK/composite-PK example: [vm116-orm-mappings.sql](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql). [Types and uniqueness](../../../database/sql-labs/docs/VM-20-SQL-TYPES-CONSTRAINTS.md#constraints) · [transaction errors](../../../database/transaction-labs/POSTGRESQL-ORACLE-TRANSACTIONS.md#failure). No Oracle ORM or SQL execution claimed.

## Original sources
- [Vlad — entity equality with generated ID](https://vladmihalcea.com/how-to-implement-equals-and-hashcode-using-the-jpa-entity-identifier/).
- [Vlad — one-to-one and @MapsId](https://vladmihalcea.com/the-best-way-to-map-a-onetoone-relationship-with-jpa-and-hibernate/).
- [Vlad — association with extra columns](https://vladmihalcea.com/the-best-way-to-map-a-many-to-many-association-with-extra-columns-when-using-jpa-and-hibernate/).
- [Hibernate 7.4 guide: entities, identifiers, associations](https://docs.hibernate.org/orm/7.4/userguide/html_single/). The equality article's old Session.update example is not copied into Hibernate 7 code.
- [Oracle 19c constraints](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/constraint.html), [PostgreSQL 17 constraints](https://www.postgresql.org/docs/17/ddl-constraints.html).

## Relational one-to-one is a DB invariant, not an annotation

[Advanced modeling and integrity](../../../database/sql-labs/docs/VM-02-ADVANCED-MODELING-INTEGRITY.md) contrasts plain FK, unique FK and shared PK; proves reverse optionality remains, compares split-table lifecycle/version trade-offs, composite FK matching, ownership and actual PG17 constraints. Oracle19c manual-only. Existing @MapsId mapping tests remain separate.

## Practical deletion and synchronization decisions

[Association lifecycle](VM-10-ASSOCIATION-DELETE-LIFECYCLE.md) adds reference-only insertion versus initialized inverse collection, orphan removal, unidirectional aggregate bulk cleanup and a scoped Hibernate event listener. Compare ORM and actual database cascade; Oracle19c is manual-only.


## 5. Асоциация към бизнес ключ и изчисляема асоциация

### A. Уникален бизнес ключ вместо PK

В legacy registry препратките са записани по неизменяем външен код, не по вътрешния numeric PK. Не дублираме търсене на родителя в Java за всяко четене.

~~~java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "registry_code", referencedColumnName = "business_code", nullable = false)
private RegistryItem item;
~~~

[RegistryItem / RegistryReference](../src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java) имат отделен PK и уникален, non-null business_code. Това е candidate key (кандидат-ключ), не втори entity identifier в Persistence Context. PK остава идентичността на Hibernate. FK към business_code пази direct SQL writers от липсващ родител; UNIQUE пази join cardinality. @Column(updatable=false) само спира ORM update на колоната, не гарантира DB immutability. Не допускай преименуване на код без migration/reference updates; индексирай FK според достъпа. Constructor приема [A-Z0-9-]{1,24}; Java validation не е DB constraint за всеки writer. Подбери collation/normalization, която съвпада с Java equality. Tenant-local codes изискват scoped composite key, не глобална уникалност по предположение.

Equals/hashCode използват единствено стабилния код, не mutable description или lazy association. Това допълва наличния generated-ID test, а не го заменя. Getter на natural key може да инициализира proxy; няма обещание за сравнение на detached uninitialized proxy без SQL. Не използвай arbitrary mutable бизнес полета или Lombok-generated equality върху целия graph. toString включва само безопасно налични идентифициращи стойности, не collections, lazy fields или sensitive payloads.

**Version applicability:** @JoinColumn е JPA API, но [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2.html) изрично прави support за non-PK target optional. Историческият пример от 2017 г. използва Serializable entity; не го обявяваме за универсално изискване на JPA. Нашият mapping е насочен към Hibernate 7.4 / JDK25, H2 и PostgreSQL17 (CI pending). Portable fallback: физически FK към PK, business code UNIQUE за външни lookup-и и explicit resolution на write boundary.

### B. @JoinFormula: последният event без persisted latest_event_id

За история от събития трябва да намерим последното за конкретния header. Обикновена FK асоциация не изчислява коя row е най-нова. @JoinFormula свързва entity към резултат от native SQL expression. В [CaseHeader / CaseEvent](../src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java) поредността е event_seq DESC, event_key DESC; уникалният key е tie-breaker, не доказателство за commit chronology. Два events с еднакъв sequence имат точно един победител. Parent без events получава null. Formula е read-side association, не FK constraint и не автоматично обновяван Java reference.

~~~java
@ManyToOne(fetch = FetchType.LAZY)
@JoinFormula("(select e.event_key from audit_case_event e "
        + "where e.header_fk = header_key order by e.event_seq desc, e.event_key desc limit 1)")
@DialectOverride.JoinFormula(dialect = OracleDialect.class,
        override = @JoinFormula("(select e.event_key from audit_case_event e "
                + "where e.header_fk = header_key order by e.event_seq desc, e.event_key desc fetch first 1 row only)"))
private CaseEvent latestEvent;
~~~

~~~mermaid
flowchart LR
  H["Header (header_key)"] --> F["SQL formula: filter by header, sort sequence/key, top 1"]
  F --> E["Latest event or null"]
  W["Persist new event + flush"] --> DB["Event table"]
  DB --> R["Clear + reload header"]
  R --> F
~~~

Съществуващият managed header може да запази старото association value след flush. Новият тест проверява clear + reload в същата транзакция и след commit. Не обещаваме автоматичен refresh, L2 cache invalidation или live reference. Не прави business locking/authorization върху stale computed field. Explicit top-1 query/DTO е по-прост при рядък read; за много parents използвай window function, lateral join или друг set-based read, когато измерването го оправдава. Formula може да участва в SQL за load дори когато target entity е LAZY; провери generated SQL, execution plan и подходящ composite index (header_fk,event_seq,event_key). Няма latency/plan benchmark.

| Версия / технология | Поведение |
| --- | --- |
| JPA 3.2 | Non-PK JoinColumn support е optional; JoinFormula не е JPA API |
| Historical source (2017) | JoinFormula с LIMIT; добавяме уникален tie-breaker |
| Hibernate 6.0+ | DialectOverride.JoinFormula от 6.0; incubating dialect override API |
| Hibernate 7.4 / Boot 4.1.1 BOM / JDK25 | Текуща fixture, shared H2 и PG17; трите допълнителни метода очакват CI |
| PostgreSQL17 / H2 | LIMIT 1; PG17 поддържа и FETCH FIRST; H2 не доказва PG behavior |
| Oracle19c | FETCH FIRST 1 ROW ONLY; override и equivalent SQL са manual-only, не Oracle ORM runtime |

[Hibernate JoinFormula 7.4](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/JoinFormula.html) · [DialectOverride.JoinFormula — since 6.0](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/annotations/DialectOverride.JoinFormula.html) · [PG17 SELECT](https://www.postgresql.org/docs/17/sql-select.html) · [Oracle19c SELECT](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/SELECT.html). Oracle 19c има същия FK към UNIQUE contract, но VARCHAR2/empty-string semantics и errors се различават; [existing manual SQL](../../../database/sql-labs/sql/oracle/vm116-orm-mappings.sql) е разширен с candidate key и deterministic top-1.

Три нови shared test methods в [съществуващата MappingAuditContract](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java): stable business-key equality + generated join/physical FK value + UNIQUE/FK rejection; formula tie-break and missing child; stale association after flush + reload. AG2a премина CI в #162; guard тогава беше 11 H2 / 11 PG tests, no new dependency, no Oracle runtime.

Оригинални източници: [business-key equality (2013)](https://vladmihalcea.com/hibernate-facts-equals-and-hashcode/), [equals/hashCode/toString (2016)](https://vladmihalcea.com/the-best-way-to-implement-equals-hashcode-and-tostring-with-jpa-and-hibernate/), [non-PK ManyToOne (2017)](https://vladmihalcea.com/how-to-map-a-manytoone-association-using-a-non-primary-key-column/), [latest child (2017)](https://vladmihalcea.com/how-to-map-the-latest-child-of-a-parent-entity-using-hibernate-joinformula/), [computed relationship (2017)](https://vladmihalcea.com/how-to-map-a-jpa-manytoone-relationship-to-a-sql-query-using-the-hibernate-joinformula-annotation/). Selected sections reviewed (non-PK via indexed article content; direct fetch 429). The previous-month article supplies the computed-association concept, not a separately tested calendar fixture. Custom JOIN ON and immutable-entity articles returned HTTP429; remain partial.

## 6. Association source decisions — без дублирани уроци

- [Shared PK naming (2019)](https://vladmihalcea.com/change-one-to-one-primary-key-column-jpa-hibernate/): existing @MapsId/@JoinColumn example already proves explicit column naming.
- [Optional one-to-one (2024)](https://vladmihalcea.com/best-way-onetoone-optional/): parent-side LAZY may need existence check. optional=false is correct only when child existence is a real invariant. Existing child-side mapping avoids parent inverse lookup; not a new benchmark of the historical 101 selects or a guarantee for every Hibernate version/enhancement mode.
- [OneToMany (2017)](https://vladmihalcea.com/the-best-way-to-map-a-onetomany-association-with-jpa-and-hibernate/) and [bidirectional synchronization (2018)](https://vladmihalcea.com/jpa-hibernate-synchronize-bidirectional-entity-associations/): reuse [association lifecycle](VM-10-ASSOCIATION-DELETE-LIFECYCLE.md); owning FK side and in-memory graph consistency differ.
- [List vs Set (2024)](https://vladmihalcea.com/set-bidirectional-onetomany/): List is often preferable for bounded child collections with constant-hash generated IDs, but not a universal rule; Set may express domain uniqueness, DB UNIQUE remains necessary. List alone gives no deterministic SQL ordering, distinguish @OrderBy and @OrderColumn. Changing bags to sets does not remove Cartesian multiplication; see [multiple collection fetch](VM-12-MULTIPLE-COLLECTION-FETCH.md). Do not reproduce author's timings.
- [ManyToMany (2017)](https://vladmihalcea.com/the-best-way-to-use-the-manytomany-annotation-with-jpa-and-hibernate/): no REMOVE cascade to shared targets; payload/link lifecycle already uses Membership. For a pure join table inspect actual delete/insert shape; do not generalize historical bag behavior to all current list/set/order mappings.
- [Unidirectional collections (2015)](https://vladmihalcea.com/how-to-optimize-unidirectional-collections-with-jpa-and-hibernate/): @ElementCollection bag changes may rewrite multiple rows; @OrderColumn persists position but front insert/delete can shift positions; exact DML varies by provider and mapping. Keep as historical decision note, no separate collection suite in this pass.

[Fluent entity building (2016)](https://vladmihalcea.com/fluent-api-entity-building-with-jpa-and-hibernate/): field access позволява domain methods и fluent construction, но при JPA property access спазвай JavaBeans contract. Не превръщай всички setters във fluent без проверка на tools/provider. Съществуващите association helpers пазят owning side; fluent API е стил, не нов ORM invariant. Не добавяме отделна builder лаборатория.

## AJ3 — many-to-one source reconciliation

[ManyToOne JPA and Hibernate association best practices](https://vladmihalcea.com/manytoone-jpa-hibernate/) е директно повторно проверен. FK е физическият ownership contract, а fetch plan е решение за конкретната операция. Изрично LAZY при to-one там, където не се изисква eager loading; използвай reference само когато не е необходимо да прочетеш parent state или да докажеш business permission. Несъществуващ FK може да се прояви при flush/commit. Съществуващият [VM-10 association lifecycle](VM-10-ASSOCIATION-DELETE-LIFECYCLE.md) и [VM-12 N+1](VM-12-FETCH-NPLUS1.md) вече доказват reference insert, sync helpers и query policy; не добавяме втори идентичен пример. JPA 3.2/Hibernate 7.4, PG17/Oracle19c FK/constraint/driver semantics по съществуващите сравнения; Oracle manual-only.
