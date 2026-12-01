# VM-22 — упражнения за custom и native types

[Глава](docs/VM-22-CUSTOM-AND-NATIVE-DOMAIN-TYPES.md) · [Тестове](src/test/java/bg/hristomanov/education/typecontracts/PostgresNativeDomainTypesIT.java) · [Oracle19c manual](VM-22-ORACLE-NATIVE-DOMAIN-EXERCISES.md).

1. Сравни converter, JavaType/JdbcType, UserType и embeddable за immutable code, mutable flags и native range. Какво трябва да докаже всеки mapping?
2. В локален disposable branch замени deepCopy с return value. Какво става с in-place mutation? Върни коректната реализация и покажи SQL/version; не мърджвай negative variant.
3. Провери, че cache representation и assemble не споделят mutable object. Обясни защо това не е L2 runtime test.
4. Пресметни membership/overlap на [10,20), [19,21), [20,30); провери canonical (9,19]. Какво става при empty/unbounded ranges?
5. Сравни InetAddress, inet и cidr. Защо /24 не е валиден в host-only mapping? Как би запазил IPv6 prefix без DNS?
6. Сравни 12.345678 fixed seconds с calendar month и day при DST. Направи precision/overflow policy за PG interval и Oracle DAY TO SECOND.
7. Изпълни Oracle manual в отделна schema, сравни ranges/flags/RAW/interval. Дай concurrency решение за cross-row overlap; отбележи кое е runtime и кое design.

Оценяване: собствено обяснение, SQL assertions, code review и trade-offs. Merge не означава learned.
