# VM-22 — Custom UserType, INET, RANGE и INTERVAL

> [VM-22 основи](VM-22-ADVANCED-TYPES.md) · [Temporal semantics](VM-22-TEMPORAL-AND-DOMAIN-TYPES.md) · [JSON/ARRAY/native binding](VM-22-17-DOMAIN-TYPES-JSON-BINDING.md). Java 25, Hibernate ORM 7.4, PostgreSQL 17. [7 integration contracts](../src/test/java/bg/hristomanov/education/typecontracts/PostgresNativeDomainTypesIT.java). Всички 7 метода преминаха CI в [PR #159](https://github.com/HristoManov91/education/pull/159). Oracle 19c manual-only.

## 1. Как да изберем mapping

Production казус: правила за достъп и risk assessment съдържат набор от flags, допустим интервал от цели числа, IP на наблюдавания хост и продължителност на обработката. Тези стойности имат различни equality, mutability, SQL и JDBC contracts.

| Подход | Кога | Граница |
| --- | --- | --- |
| Built-in mapping / @JdbcTypeCode | ORM и dialect вече поддържат нужния тип | Провери bind/extract, DDL, precision и provider version |
| AttributeConverter | Домейн стойност ↔ стандартна relational стойност | Не определя самостоятелно native JDBC binding, mutable snapshot или operator semantics |
| @Embeddable | Стойността естествено се състои от няколко колони | Нужни са constraints и преценка за nullability |
| @Type(UserType.class) | Специален value/snapshot/JDBC contract | Provider-specific код; equality, copy, cache representation и migration стават наша отговорност |
| JavaType + JdbcType | Reusable разделяне на Java semantics от JDBC mechanics | По-сложна регистрация, version coupling; не е нужно за всеки тип |

JavaType описва Java equality, mutability, wrap/unwrap и препоръчителен JDBC type. JdbcType описва binder/extractor и SQL/JDBC type code. Dialect участва в DDL и SQL rendering. UserType е отделен extension contract; @Type е explicit per-attribute mapping и не регистрира автоматично глобална стратегия. Не смесвай annotations за несъвместими подходи. Избягвай историческите @TypeDef и sqlTypes() примери. Hibernate 7.4 използва generics и WrapperOptions в nullSafeGet/nullSafeSet; старите overloads със session са deprecated for removal.

## 2. Mutable UserType: dirty checking не е сравнение на identity

Bad: връщаме същия mutable BitSet като snapshot и после го модифицираме. Старото и новото състояние вече сочат един и същ обект; dirty check може да пропусне UPDATE. Не е достатъчно да имплементираме JDBC serialize/deserialize.

Good: explicit max 128 flags, канонична версия на encoding, value equality, independent snapshots и cache representation:

```java
@Override public boolean isMutable() { return true; }
@Override public BitSet deepCopy(BitSet value) {
    return value == null ? null : (BitSet) value.clone();
}
@Override public Serializable disassemble(BitSet value) {
    return encode(value);
}
@Override public BitSet assemble(Serializable cached, Object owner) {
    return decode((String) cached);
}
@Override public BitSet replace(BitSet detached, BitSet managed, Object owner) {
    return deepCopy(detached);
}
```

[FlagsType fixture](../src/test/java/bg/hristomanov/education/typecontracts/PostgresNativeDomainTypesIT.java) използва префикс b: и каноничен hex върху BitSet byte representation. b: означава empty set, NULL означава липса. Префиксът избягва Oracle empty VARCHAR2 = NULL. Това е учебен encoding, не универсален формат или схема за security flags; устойчиво versioning на flag positions, size и external writer validation са отделни изисквания. Decode отхвърля неканонични данни, но примерната таблица не налага пълния encoding contract на всеки SQL writer.

Тестове: copy/disassemble/assemble/replace без alias; реална managed in-place промяна с dynamic UPDATE и version; равна по съдържание подмяна без UPDATE; empty срещу NULL. L2 cache е изключен: директна проверка на сериализираното представяне не е runtime L2 cache test. Merge replacement е проверен директно на UserType, не чрез конкурентен detached entity workflow. Не обобщавай за bytecode-enhanced entity или произволни mutable values.

## 3. PostgreSQL int4range: тип и домейн ограничения

Bad: сравняваме serialized range strings или интервали с произволно inclusive BETWEEN. Съседни диапазони могат да изглеждат като overlap; canonical output може да се различава от input.

Good: домейнът е ограничен до finite nonempty [lower, upper) върху int. IntBand record валидира lower < upper. Hibernate UserType<IntBand> използва Types.OTHER, pgJDBC PGobject с type int4range и columnDefinition int4range. Bind type идва от JDBC object, не само от Java String. Read приема canonical finite half-open representation. PG canonicalizes discrete ranges, напр. (9,19] става [10,20). Директен JDBC тест проверява typed range parameters, containment и overlap.

```sql
SELECT allowed_band @> 10, allowed_band @> 20,
       allowed_band && CAST('[19,21)' AS int4range),
       allowed_band && CAST('[20,30)' AS int4range)
FROM vm116_native_types WHERE id=4;
-- true, false, true, false
```

CHECK отхвърля empty/unbounded range (NULL е разрешен). Това е умишлено по-тесен домейн от PostgreSQL range type; infinity, empty range и multirange не се представят от IntBand. Не пренасяй integer canonicalization върху continuous numeric/timestamp ranges. GiST и exclusion constraint могат да защитят overlap invariant; тук няма index/plan/benchmark или concurrent exclusion proof. За правила с две крайни стойности Oracle variant използва lower/upper колони и strict inequalities, не PostgreSQL operators. Статията за RANGE върна HTTP429; този раздел е независимо основан на официална PG17 документация.

## 4. INET: адрес срещу мрежа

В Hibernate 7.4 има InetAddress JavaType и SqlTypes.INET. Историческата статия от 2018 г. описва custom type; за host-only use case предпочитаме built-in mapping.

```java
@JdbcTypeCode(SqlTypes.INET)
@Column(columnDefinition = "inet")
InetAddress host;
```

InetAddress не носи netmask. PG inet може да съхранява host с prefix, cidr описва network. DB CHECK в лабораторията допуска само /32 IPv4 или /128 IPv6 (и NULL); директен writer не може да запише /24 в host-only поле. IPv4 и IPv6 са създадени от literal bytes, без DNS resolution. Native predicate с bound string и CAST AS inet проверява subnet membership. Не прави authorize/deny само по IP без trusted proxy contract; въведен hostname и DNS lookup не са еквивалентни на literal IP. За prefix-preserving mapping създай отделен value object (address family + bytes + prefix) и тестове; тази лаборатория не го реализира. Oracle 19c няма директния PG inet/cidr operator contract; RAW плюс family/prefix или нормализиран text с валидирана SQL/app логика.

## 5. Duration срещу календарен INTERVAL

```java
@JdbcTypeCode(SqlTypes.INTERVAL_SECOND)
@Column(columnDefinition = "interval second(6)")
Duration elapsed;
```

Duration е fixed elapsed time. PG interval може да съдържа отделни month/day/time компоненти, които при календарна аритметика не са универсално fixed seconds. Не преобразувай произволен интервал от месеци или DST days в Duration без бизнес решение. Тестовете използват fixed-second стойности в microsecond precision (12.345678 s и 0.125 s), физически SQL interval и round-trip; не доказват всички диапазони, отрицателни стойности, month conversion или arbitrary nanosecond precision. PG precision е до 6 fractional digits. Oracle INTERVAL DAY TO SECOND и YEAR TO MONTH са различни типове; leading/fractional precision се определят явно. За portable fixed elapsed contract може да е по-подходящо NUMBER/BIGINT microseconds с ясно зададена rounding/overflow policy. Не използвай floating-point за exact duration storage.

## 6. PostgreSQL 17 ↔ Oracle 19c

| Contract | PostgreSQL 17 | Oracle 19c |
| --- | --- | --- |
| Mutable value | VARCHAR + explicit UserType | VARCHAR2 + nonempty representation, същият Java copy contract; Oracle runtime не е проверен |
| Discrete range | int4range; @>, && | NUMBER endpoints + CHECK и half-open SQL predicates |
| IP host/network | inet/cidr, family, masklen, containment | RAW(16) + family/prefix; приложение/SQL с explicit validation |
| Fixed duration | interval second(p), p≤6 | INTERVAL DAY TO SECOND, fractional precision до 9; или NUMBER microseconds |
| Calendar duration | interval months/days/time | INTERVAL YEAR TO MONTH, отделно DAY TO SECOND |
| Cross-row overlap | exclusion constraint при подходящ schema | explicit concurrency/locking protocol; CHECK на ред не решава race |

[Oracle19c manual](../VM-22-ORACLE-NATIVE-DOMAIN-EXERCISES.md). За календарни граници и timezone виж [temporal module](VM-22-TEMPORAL-AND-DOMAIN-TYPES.md).

## 7. Проверка и източници

[7 PG17 tests](../src/test/java/bg/hristomanov/education/typecontracts/PostgresNativeDomainTypesIT.java) · [CI report guard](../../../.github/workflows/vlad-hibernate-performance.yml) · [Exercises](../EXERCISES-NATIVE-DOMAIN-TYPES.md) · [NotebookLM](../NOTEBOOKLM-NATIVE-DOMAIN-TYPES.md).

`mvn -pl persistence/hibernate-performance -Ppostgres-integration -Dit.test=PostgresNativeDomainTypesIT verify` (Docker required).

Не добавяме Hypersistence Utils dependency, production entity, global type registry, Oracle driver, runtime Oracle или performance claims. Native named enum, multi-dimensional arrays, money и оставащите temporal/JSON sources са отделен backlog.

- [Vlad: custom UserType, 2016](https://vladmihalcea.com/how-to-implement-a-custom-basic-type-using-hibernate-usertype/) — исторически resilient Character mapping; не копираме silent truncation и стария API. Взимаме extension concept, current mutable example е самостоятелен.
- [Vlad: PostgreSQL inet, 2018](https://vladmihalcea.com/postgresql-inet-type-hibernate/) — host/prefix и custom type concept, current built-in host-only variant.
- [Vlad: PostgreSQL interval/Duration, 2019](https://vladmihalcea.com/map-postgresql-interval-java-duration-hibernate/) — historical custom interval and YearMonth mapping; current built-in fixed-second contract.
- [Vlad: RANGE mapping](https://vladmihalcea.com/map-postgresql-range-column-type-jpa-hibernate/) — partial source, HTTP429.
- [Hibernate 7.4 UserType](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/usertype/UserType.html) · [JavaType](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/type/descriptor/java/JavaType.html) · [JdbcType](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/type/descriptor/jdbc/JdbcType.html) · [SqlTypes](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/type/SqlTypes.html) · [InetAddressJavaType](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/type/descriptor/java/InetAddressJavaType.html).
- [PG17 range](https://www.postgresql.org/docs/17/rangetypes.html), [network types](https://www.postgresql.org/docs/17/datatype-net-types.html), [network functions](https://www.postgresql.org/docs/17/functions-net.html), [date/time and interval](https://www.postgresql.org/docs/17/datatype-datetime.html).
- [Oracle 19c SQL Data Types](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Data-Types.html).

## AJ4 source access resolved

[Original range mapping article (2019-01-23)](https://vladmihalcea.com/map-postgresql-range-column-type-jpa-hibernate/) is now directly accessible. Its Hypersistence Utils Range and custom type approach is an alternative to our deliberately narrow IntBand/PGobject contract. Existing PG17 test covers bounded discrete intervals only; empty/unbounded, continuous and multirange semantics are not interchangeable. For Oracle19c use explicit endpoints and coordinated cross-row overlap protection where needed; no portable PG range type and no Oracle runtime. Earlier HTTP429 note is historical; no new dependency or test.
