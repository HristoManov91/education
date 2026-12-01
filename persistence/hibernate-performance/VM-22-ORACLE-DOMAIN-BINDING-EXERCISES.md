# Oracle 19c — JSON, enum codes и named SQL collections (manual-only)

[VM-22/17](docs/VM-22-17-DOMAIN-TYPES-JSON-BINDING.md). Не е изпълнявано на Oracle. Използвай само собствен disposable schema с CREATE TYPE/CREATE TABLE privileges. Oracle DDL има implicit commits; не пускай в production и не разчитай на rollback за DDL. Не използвай общодостъпни реални декларации. PG тестът не доказва Oracle Hibernate dialect/driver mapping.

## 1. Създай изолиран fixture

```sql
CREATE TYPE vm116_labels_t AS VARRAY(16) OF VARCHAR2(64);
/
CREATE TABLE vm116_type_oracle (
    id NUMBER(19) PRIMARY KEY,
    decision_code VARCHAR2(1) NOT NULL
        CHECK (decision_code IN ('P','A','R')),
    attributes CLOB NOT NULL CHECK (attributes IS JSON),
    labels vm116_labels_t
);

INSERT INTO vm116_type_oracle VALUES (
    1, 'P', '{"source":"O''Reilly","risk":"low"}',
    vm116_labels_t('red','blue','red')
);
INSERT INTO vm116_type_oracle VALUES (
    2, 'A', '{"source":"other"}', vm116_labels_t()
);
INSERT INTO vm116_type_oracle VALUES (
    3, 'R', '{}', NULL
);
COMMIT;
```

Очаквани проверки: stable code A не е Java enum name; JSON check пази SQL writers; VARRAY максималният размер е DDL contract, различен от PG ARRAY. Празна колекция и NULL са различни; empty VARCHAR2 е NULL, не е empty collection или JSON empty string.

## 2. Bind на JSON value и membership

```sql
SELECT id FROM vm116_type_oracle
WHERE JSON_EXISTS(attributes, '$?(@.source == $probe)'
                  PASSING :source_value AS "probe");
-- SQL client bind :source_value = O'Reilly; JDBC uses ? instead of :source_value.

SELECT t.id, x.COLUMN_VALUE AS label
FROM vm116_type_oracle t, TABLE(t.labels) x
WHERE t.id = 1;
```

Очаквани резултати: source bind намира само id=1; разгъването на id=1 съдържа три елемента с два red. Не разчитай на реда на SELECT без подходяща SQL ORDER BY. За зададен fixed SQL/JSON path използвай PASSING за динамичните стойности. Не конкатенирай JSON path от user input. Не използвай PG @>, cast(... as jsonb) или GIN syntax.

JDBC:

```java
try (var ps = connection.prepareStatement("""
        SELECT id FROM vm116_type_oracle
        WHERE JSON_EXISTS(attributes, '$?(@.source == $probe)'
                          PASSING ? AS "probe")
        """)) {
    ps.setString(1, sourceValue);
    try (var rs = ps.executeQuery()) {
        // verify exact returned id set
    }
}
```

За JSON document INSERT използвай подходящ String/character stream/CLOB binding според driver и DDL, проверявай размер и IS JSON. Не assume-вай, че Oracle 19c има стандартния 21c native JSON type.

## 3. Named collection binding

Oracle не поддържа същия unnamed-array createArrayOf contract като PG. Използвай именувания SQL тип, с owner-qualified name когато е нужно. Примерът е илюстративен; изисква отделен Oracle JDBC driver и реална проверка.

```java
var oracle = connection.unwrap(oracle.jdbc.OracleConnection.class);
var array = oracle.createOracleArray("VM116_LABELS_T",
        new String[]{"red", "green", "red"});
try {
    try (var ps = connection.prepareStatement(
            "UPDATE vm116_type_oracle SET labels=? WHERE id=?")) {
        ps.setArray(1, array);
        ps.setLong(2, 1);
        // expect 1 row, commit/rollback per caller's transaction
        ps.executeUpdate();
    }
} finally {
    array.free();
}
```

Извлечи с ResultSet.getArray, обработи NULL отделно, освободи JDBC Array след прочит. Сравни VARRAY с nested table и нормализирана child table. Не избирай VARRAY за произволно голяма/неограничена колекция. Не пренасяй PG columnDefinition или Hibernate ARRAY fallback като Oracle runtime доказателство.

## 4. Specialized contracts (Oracle19c manual)

За stage избери VARCHAR2(16 CHAR) NOT NULL CHECK (stage IN ('RECEIVED','VALIDATED','APPROVED')) или lookup FK, не PG named enum. За 2x2 grid използвай child table:

```sql
CREATE TABLE vm116_grid_cell (
    grid_id NUMBER(19) NOT NULL REFERENCES vm116_type_oracle(id),
    row_no NUMBER(1,0) CHECK (row_no BETWEEN 1 AND 2),
    col_no NUMBER(1,0) CHECK (col_no BETWEEN 1 AND 2),
    cell_value NUMBER(10,0),
    PRIMARY KEY (grid_id,row_no,col_no)
);
INSERT INTO vm116_grid_cell VALUES(1,1,1,7);
INSERT INTO vm116_grid_cell VALUES(1,2,1,9);
SELECT row_no,col_no,cell_value FROM vm116_grid_cell
WHERE grid_id=1 ORDER BY row_no,col_no;
DROP TABLE vm116_grid_cell PURGE;
```

Expected: distinct valid cells; completeness of all four cells needs separate invariant, not implied by PK/CHECK. VARRAY maximum size is enforced but is not a PG rectangular 2D shape. For polymorphic JSON, JSON_TABLE can expose kind values and IS JSON checks syntax; verify application allowlist separately. No Oracle ORM enum/JSON polymorphic or array runtime claim.

## 5. Negative controls и cleanup

В отделни транзакции провери:
- INSERT с decision_code='X' трябва да наруши CHECK; rollback.
- INSERT на malformed JSON string трябва да наруши IS JSON; rollback.
- SELECT id, labels за id=2 и id=3 и JDBC getArray различава empty и NULL.
- При връщане на VARCHAR2 empty string се отчита NULL; не смесвай с JSON string "".
- При реален ORM fixture провери generated DDL, bind, extract, dirty/no-op, optimistic version и HQL predicate с подходящ OracleDialect и driver.

След упражненията в disposable schema:
```sql
ROLLBACK;
DROP TABLE vm116_type_oracle PURGE;
DROP TYPE vm116_labels_t;
```

[Oracle JSON storage](https://docs.oracle.com/en/database/oracle/oracle-database/19/adjsn/overview-of-storage-and-management-of-JSON-data.html) · [Oracle JDBC collections](https://docs.oracle.com/en/database/oracle/oracle-database/19/jjdbc/Oracle-collections.html).
