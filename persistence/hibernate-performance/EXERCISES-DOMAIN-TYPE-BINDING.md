# VM-22/17 — упражнения

[Глава](docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md) · [PG17 contract](src/test/java/bg/hristomanov/education/typecontracts/PostgresDomainTypeContractIT.java) · [Oracle19c manual](VM-22-ORACLE-DOMAIN-BINDING-EXERCISES.md).

1. Сравни JSON List, SQL ARRAY и @ElementCollection за етикети с дубликати, ред, FK и често търсене. Избери mapping, обоснови го, покажи physical SQL type.
2. Изпълни PG test за mutable JSON и no-op; покажи SQL statement и version. Защо @DynamicUpdate не е partial JSON patch? Какво става с mutable POJO с reference equality?
3. Обясни защо @EnumeratedValue върху поле със стойност "A" позволява rename на Java constant без промяна на DB code. Направи migration plan за добавяне на нов код; проверка и на direct SQL writer.
4. Изпълни native bind negative control (42883), после CAST parameter AS jsonb с апостроф и nonmatch. Защо cast(column as text) не е същото?
5. Изпълни malformed JSON тест (22P02) и докажи rollback на предходния flushed UPDATE. Обясни кога е нужен нов transaction.
6. Провери разликата между SQL NULL, empty SQL ARRAY, JSON null и empty JSON array. Защо array membership не доказва sequence equality?
7. Планирай Oracle variant: IS JSON/JSON_EXISTS/PASSING, VARCHAR2/CLOB, named VARRAY, Oracle JDBC bind/extract. Отдели manual expected results от runtime evidence.

Оценяване: запиши собствено обяснение, SQL/тест резултат и аргументи за PostgreSQL/Oracle. Не отбелязваме learned само при merge/прочит.

8. Докажи round-trip с две allowed JSON kind стойности и отказ на unknown kind; опиши staged schema migration и защо encryption не принадлежи на безусловен entity callback.
9. Сравни native enum и stable code, bind typed JDBC Array и обясни rollback при unknown label. Кои операции са ORM и кои JDBC?
10. За PG 2x2 grid докажи защо DDL dimensions не стигат, защо CHECK IS TRUE и lower bounds са важни; сравни Oracle normalized grid.
