# VM-10 — Entity identity, shared primary key and association entities (P1)

> [Основен VM-10](../../repository-unit-of-work/VM-10-MAPPINGS-CASCADE-ORPHAN.md) · [DB индекс](../../../database/README.md) · Java 25, Hibernate 7.4. Авторски учебни примери, не копие на оригиналните статии. [MappingExamples](../src/main/java/bg/hristomanov/education/ormaudit/MappingExamples.java), [test contract](../src/test/java/bg/hristomanov/education/hperf/MappingAuditContract.java). H2 + PG17 тестове са написани; runtime evidence след CI. Oracle 19c: manual-only.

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
