# Oracle 19c — custom values, range, IP и duration (manual-only)

[VM-22](docs/VM-22-CUSTOM-AND-NATIVE-DOMAIN-TYPES.md). Изпълнявай само в disposable schema. Oracle DDL има implicit commits. Не е изпълнявано на Oracle; expected results са учебни проверки, не доказателство за Hibernate/Oracle round-trip.

## 1. Portable range endpoints

```sql
CREATE TABLE vm116_native_oracle (
    id NUMBER(19) PRIMARY KEY,
    flags_code VARCHAR2(34),
    band_lo NUMBER(10,0),
    band_hi NUMBER(10,0),
    ip_family NUMBER(1),
    ip_address RAW(16),
    elapsed INTERVAL DAY(3) TO SECOND(6),
    CONSTRAINT vm116_range_ck CHECK (
        (band_lo IS NULL AND band_hi IS NULL)
        OR (band_lo IS NOT NULL AND band_hi IS NOT NULL
            AND band_lo >= -2147483648 AND band_hi <= 2147483647
            AND band_lo < band_hi)
    ),
    CONSTRAINT vm116_ip_ck CHECK (
        (ip_family IS NULL AND ip_address IS NULL)
        OR (ip_family IS NOT NULL AND ip_family IN (4,6)
            AND ip_address IS NOT NULL)
    )
);
INSERT INTO vm116_native_oracle (id, flags_code, band_lo, band_hi,
    ip_family, ip_address, elapsed)
VALUES (1, 'b:', 10, 20, 4, HEXTORAW('C0000205'),
    NUMTODSINTERVAL(12.345678,'SECOND'));
INSERT INTO vm116_native_oracle (id, flags_code) VALUES (2,NULL);
COMMIT;

SELECT id FROM vm116_native_oracle WHERE band_lo <= 10 AND 10 < band_hi;
SELECT id FROM vm116_native_oracle WHERE band_lo <= 20 AND 20 < band_hi;
SELECT id FROM vm116_native_oracle WHERE band_lo < 21 AND 19 < band_hi;
SELECT id FROM vm116_native_oracle WHERE band_lo < 30 AND 20 < band_hi;
```

Expected sets: {1}, {}, {1}, {}. За валидни bound параметри overlap е lo < probe_hi AND probe_lo < hi. Не използвай BETWEEN за half-open ranges. CHECK разрешава само NULL двойка или valid nonempty range. Той не предпазва от припокриване между два различни реда. За конкурентни INSERT на резервирани диапазони е нужен transaction protocol (например lock на общ resource row и повторна проверка), доказан с конкурентни тестове. Не твърдим, че Oracle CHECK е PG exclusion constraint.

## 2. Host bytes и fixed elapsed seconds

```sql
SELECT id, ip_family, RAWTOHEX(ip_address), UTL_RAW.LENGTH(ip_address)
FROM vm116_native_oracle WHERE ip_address IS NOT NULL;

SELECT EXTRACT(DAY FROM elapsed) days,
       EXTRACT(HOUR FROM elapsed) hours,
       EXTRACT(MINUTE FROM elapsed) minutes,
       EXTRACT(SECOND FROM elapsed) seconds
FROM vm116_native_oracle WHERE id=1;

SELECT id, flags_code FROM vm116_native_oracle ORDER BY id;
```

Expected: family 4, four bytes C0000205, 0 days/hours/minutes и 12.345678 seconds, b: срещу NULL. IP CHECK е базов; трябва допълнително да се валидират точните 4/16 bytes за family при writes и reads, както и prefix ако домейнът го изисква. IPv6 representation, network masking и CIDR containment са отделна логика; не сравнявай просто textual prefixes. JDBC setBytes/getBytes за RAW, setString/getString за flags_code; използвай canonical codec и провери null handling. Няма port на PGobject int4range или InetAddress JDBC mapping към Oracle.

NUMTODSINTERVAL върху bounded numeric seconds и explicit interval precision е SQL вариант; реален ORM/JDBC interval mapping зависи от driver/dialect. Portable alternative: NUMBER(19,0) microseconds с проверена overflow и rounding policy. За months използвай YEAR TO MONTH или domain Period; не допускай silently loss на calendar semantics.

## 3. Negative controls

В отделни транзакции провери:
- INSERT със само една range граница, с lo=hi или извън int domain нарушава CHECK.
- INSERT на flags_code='' се интерпретира като NULL; b: остава nonempty representation.
- VARCHAR2 код не е задължително valid flags encoding: нужен migration constraint или explicit validation на всички writers.
- За elapsed провери fractional/leading precision, допустим диапазон, negative interval policy и actual JDBC bind/extract; не е достатъчно SQL literal да работи.

Cleanup:
```sql
ROLLBACK;
DROP TABLE vm116_native_oracle PURGE;
```

[Oracle 19c Data Types](https://docs.oracle.com/en/database/oracle/oracle-database/19/sqlrf/Data-Types.html).
