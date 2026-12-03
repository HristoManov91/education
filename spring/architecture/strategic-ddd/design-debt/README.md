# P1 · Design Debt & Model Tension — DD-01–08

Аудитория: Mid+/Senior Java backend, architecture review. Предпоставка: [Strategic DDD](../README.md). Казусът е круизна система, в която поправка на search поврежда booking history. Целта е да откриваме не само лош код, а неправилно моделиране на бизнес проблеми и неговите организационни последствия.

Източник: [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU), предоставен английски auto-generated SRT (~49 min); [слайдове](https://slides.com/julientopcu/you-thought-technical-debt-was-bad-meet-design-debt). Примерите са наша адаптация, не оригинален source code. Термините на авторите са диагностични евристики, не универсални метрики.

| Глава | Фокус | Прибл. минути / evidence |
| --- | --- | --- |
| [DD-01](01-DESIGN-DEBT.md) | Debt, entropy, conceptual integrity | 02–11, 14–16; workshop |
| [DD-02](02-INTRINSIC-COUPLING.md) | Spork effect, отделни модели | 11–17, 29–31; Java regression |
| [DD-03](03-MODEL-TENSION.md) | Model tension heuristics | 17–29; workshop и Java evidence |
| [DD-04](04-VALID-DOMAIN-MODEL.md) | Valid states, atomicity | 21–29; Java + PG17 IT, Oracle19c manual |
| [DD-05](05-EXTRINSIC-COUPLING.md) | Distributed monolith, fragmented lifecycle | 31–38; lifecycle/DB proof |
| [DD-06](06-MODEL-MITOSIS.md) | Incremental extraction | 48–49; migration lab; отделен източник за technique |
| [DD-07](07-SOCIO-TECHNICAL-DEBT.md) | Compensation systems, Conway | 38–48; organization workshop |
| [DD-08](08-INVESTIGATION-WORKSHOP.md) | Correlated evidence, remediation | 47–49; capstone |

[Канонична спецификация](SPECIFICATION.md) → [Java code](src/main/java/bg/hristomanov/education/designdebt/CruiseModels.java) → [15 JUnit сценария](src/test/java/bg/hristomanov/education/designdebt/CruiseModelsTest.java). [PG17 integration tests](../../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresDesignDebtIT.java) (5 метода) и [Oracle19c manual SQL](../../../../database/sql-labs/sql/oracle/dd-design-debt.sql). [NotebookLM и active recall](NOTEBOOKLM.md).

```bash
mvn -pl spring/architecture/strategic-ddd/design-debt test
mvn -pl database/sql-labs -Ppostgres-integration -Dit.test=PostgresDesignDebtIT verify
```

Java 25, pure Java/JUnit, Maven parent Boot 4.1.1 за управление на versions, без Spring runtime. DB е отделен JDBC lab; Oracle няма автоматизирано runtime доказателство. Няма реални cruise APIs, inventory/payment, distributed service deployment или production benchmark. DD-01/03/07/08 са workshop/decision guides, не отделни изпълними приложения. Не приемаме лекционните примери за измерен ефект в production.

## Оригинални източници
- [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU), SRT.
- [Model Tension Heuristics — слайдове](https://slides.com/julientopcu/model-tension-heuristics-preventing-accidental-design-debt), [Model Mitosis — отделна лекция](https://www.youtube.com/watch?v=VO6BSb52K5g).
- [Ward Cunningham, debt metaphor](https://wiki.c2.com/?TechnicalDebt), [Conway, How Do Committees Invent?](https://www.melconway.com/Home/Committees_Paper.html).
- [Team Topologies](https://teamtopologies.com/), [EventStorming](https://www.eventstorming.com/), [PostgreSQL 17 constraints](https://www.postgresql.org/docs/17/ddl-constraints.html).
