# P1 · SEC-02 — Defense in Depth, least privilege и lateral movement

> [Лекция](https://www.youtube.com/watch?v=Upd5ZqUn1qY), ~04–15 min; Redis, database permissions и граници между компоненти. Нашият lab проверява контролите с безвредни fixture данни, не възпроизвежда атаката. Java 25; PostgreSQL 17 реален IT; Oracle 19c manual; Redis 8.10.2 disposable Docker.

## Вход
API за документи има runtime DB потребител, migration job и Redis cache. Input validation намалява риска, но не поправя прекомерни DB grants и не изолира Redis. Всяка граница трябва да ограничава ефекта при грешка в друга. [Bind parameters и dynamic filtering](../../persistence/specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) вече имат отделен пример.

| Bad | Good | Какво доказваме |
| --- | --- | --- |
| App се свързва като schema owner | Migration/owner отделно, runtime login само с нужните DML | [PG17 IT](../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresLeastPrivilegeIT.java): реален login; 5 тестови метода |
| Всички кешове и команди са достъпни | Named Redis user, exact key pattern, command allowlist | [Redis proof](engineering-labs/redis-acl-proof.sh): read allowed, other key/write/admin denied, unchanged value |
| Flat network / произволен egress | Default deny, изрично allow на нужните service destinations | [Kubernetes](../../infrastructure/kubernetes/README.md): manual design и CNI dependency; не е network penetration test |
| Доверяваме се на gateway | Downstream проверява trusted identity и business ownership | [SEC-01](threat-modeling/FAIL-CLOSED-PERMISSIONS.md), [STRIDE](threat-modeling/README.md) |

## PostgreSQL 17 ↔ Oracle 19c
| Принцип | PostgreSQL | Oracle |
| --- | --- | --- |
| Собственик | NOLOGIN owner role + schema; runtime отделен LOGIN без membership | schema е свързана с user; owner/migration account и отделен runtime с CREATE SESSION |
| Достъп до schema/table | USAGE на schema и нужните object grants; table owner има implicit права | qualified owner.table, object grants; не предоставяй CREATE ANY/DROP ANY/ALTER ANY, broad roles или owner credentials |
| Бъдещи обекти | ALTER DEFAULT PRIVILEGES за **ролята, която създава** обекта; не за existing objects | explicit grants при migration за новите таблици; не компенсирай с ANY privileges |
| Sequences | при нужда USAGE на конкретна sequence; identity behavior проверявай по mapping | SELECT на конкретна sequence при отделно използване; провери identity/JPA semantics |
| Отказ | SQLSTATE 42501 | често ORA-01031 или ORA-00942; видимост/operation различни |
| DDL rollback | много DDL операции са транзакционни | DDL implicit commit; отделен disposable environment |

[Oracle 19c manual SQL](../../database/sql-labs/sql/oracle/sec02-least-privilege.sql). Не използваме H2 като доказателство за grants. Spring Boot/Flyway могат да ползват отделен datasource/user или отделен migration job; Hibernate runtime `ddl-auto=validate`/none не дава допълнителни DDL права. Прегледай effective grants (PUBLIC, inheritance, SECURITY DEFINER/definer-rights routines, views), не само конфигурацията. PG15+ fresh DB промени public schema default CREATE; upgraded DB може да запази старите права. RLS/VPD са допълнителен слой, виж [VM-32](../../persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md).

## Изпълнение
```bash
mvn -pl database/sql-labs -Ppostgres-integration -Dit.test=PostgresLeastPrivilegeIT verify
bash spring/security/engineering-labs/redis-acl-proof.sh
```
Oracle — отделна disposable PDB и три identities, по инструкциите в SQL файла. За network policy: начертай ingress/egress matrix, DNS, approved DB/cache ports; в CNI-capable cluster докажи и allowed connection, и denied connection от непривилегирован pod. Vanilla kind не гарантира enforcement. Redis ACL не е TLS, network policy или secret rotation. Не ползвай demo пароли извън контейнера.

## Decision contract
Проблем: blast radius при компрометиран компонент. Кога: всяка production service boundary, shared DB/cache, migration; кога НЕ: не provision-вай отделна DB за всяка toy функция без риск/benefit. Печелим ограничена щета; плащаме за grants, rotation, deployment coordination и operational debugging. По-просто: минимални object grants и една ясно описана connection matrix. Доказателство: positive/negative engine tests, не само YAML. Изход: runtime може да изпълни бизнес update, но не чете чужда таблица, променя schema или приема owner identity. Checklist: effective privileges, migration identity, bound SQL, cache key/commands, ingress+egress, failure paths.

## Оригинални източници
- [Soroosh Khodami — Devoxx 2026](https://www.youtube.com/watch?v=Upd5ZqUn1qY), ~04–15 min.
- [PG17 privileges](https://www.postgresql.org/docs/17/ddl-priv.html), [schemas](https://www.postgresql.org/docs/17/ddl-schemas.html), [default privileges](https://www.postgresql.org/docs/17/sql-alterdefaultprivileges.html).
- [Oracle 19c object privileges](https://docs.oracle.com/en/database/oracle/oracle-database/19/dbseg/managing-object-privileges.html).
- [Redis ACL](https://redis.io/docs/latest/operate/oss_and_stack/management/security/acl/), [Kubernetes NetworkPolicy](https://kubernetes.io/docs/concepts/services-networking/network-policies/).
