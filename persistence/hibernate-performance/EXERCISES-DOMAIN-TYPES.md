# Domain types — exercises

Run JDK25, Docker for PG:
```bash
mvn -pl persistence/hibernate-performance -Dtest=TypeAuditTest test
mvn -pl persistence/hibernate-performance -Ppostgres-integration verify
```
[Model](src/main/java/bg/hristomanov/education/typeaudit/TypeExamples.java) · [calendar policy](src/main/java/bg/hristomanov/education/typeaudit/BusinessTime.java) · [contract](src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java) · [PG extra](src/test/java/bg/hristomanov/education/hperf/PostgresTypeAuditIT.java).

- Predict 2026 Sofia DST gap/overlap, 23/25-hour day ranges; compare fixed 24-hour query.
- Explain Instant vs OffsetDateTime vs ZonedDateTime; preserve actual instant and source offset in separate sessions, not only Java equality before persistence.
- Compare ordinal/name/stable code; negative unknown code and staged migration, define explicit null policy.
- Demonstrate Feb 29 conversion with year 1 vs 2000; choose scheduling rule independently.
- Compare UUID/sequence/identity and actual PG scalar widths; never infer table size or latency.
- Run [Oracle manual SQL](../../database/sql-labs/sql/oracle/vm116-domain-types.sql) only in disposable schema; record actual results. Compare native TSTZ, RAW, NUMBER/DATE. Oracle ORM execution separate and not performed here.

- Define YearMonth vs MonthDay vs Year; run half-open month query across December/January, prove first-day DATE and reject noncanonical direct SQL.
- Explain JPA 3.2 Year support and Month ordinal (0–11) vs calendar number (1–12). Do not reproduce an obsolete custom Year mapping.
- Demonstrate exact 0.1 + 0.2, signed amounts, invalid currency/precision; group SQL totals by currency, no implicit FX. Compare NUMERIC/NUMBER rounding and Oracle DATE midnight constraint. Extend existing exercises only.

Final pass: изпълни optionalAccessorDoesNotChangePersistentTypeOrNullSemantics в [shared test](src/test/java/bg/hristomanov/education/hperf/TypeAuditContract.java). Предвиди кое име е persistent attribute за FIELD и PROPERTY, кои getters попадат в metamodel, как се променя IS NULL след update и защо Optional.of("") не е преносим VARCHAR2 контракт. Дай по-проста DTO алтернатива. Не изводи LAZY/serialization поведение от scalar fixture. Oracle manual-only.
