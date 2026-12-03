# AE-GATE-02 · Strict date parsing: all green, still wrong

P1 · [Ed Burns — 10 boring reasons why Java is the best ecosystem for agentic development](https://www.youtube.com/watch?v=Qg7Uu_XBvpI), 00–03, 41–42 min. Cargo arrival-deadline editor case: all gates green but the parser accepts noncanonical year widths. Reviewer finds examples; fixing one example does not implement the general rule.

## Approved contract
[ GATE-D01–03](SPECIFICATION.md): exact ASCII MM/dd/yyyy, two digits each for month/day, four for year; real Gregorian calendar, year 0001–9999, no whitespace/normalization. In this lab "yyyy" in the API wire contract is a human-facing format notation; Java pattern uses uuuu (proleptic year), not strict year-of-era yyyy without era. Our exact ASCII width/year rule is a teaching adaptation, not claimed verbatim CargoTracker specification.

| Input | Expected |
| --- | --- |
| 02/03/2024 | 2024-02-03 |
| 02/03/24, 02/03/20245 | Reject |
| 2/3/2024, 02/03/2024junk | Reject |
| 02/29/2024, 02/29/2000 | Accept |
| 02/29/2023, 02/29/1900, 02/30/2024 | Reject |
| 01/01/0001, 12/31/9999 | Accept |
| 02/03/0000, signed/Unicode digits, null | Reject |

## BAD → partial → GOOD
SimpleDateFormat with setLenient(false) handles invalid calendar values more strictly but accepts year 24/20245 and variable-width day/month; parse can accept a prefix. A patch checking ParsePosition index equals length fixes trailing junk, not year/width. Shared mutable SimpleDateFormat also has thread-safety problems (not reproduced here). LocalDate + strict resolver + ASCII full-match + explicit year range rejects the entire invalid input family. DateTimeFormatter is immutable/thread-safe. STRICT validates resolution; lexical constraints and business range still need explicit contract. Avoid implicit timezone conversion of date-only fields.

<!-- education-snippet: lab/src/main/java/bg/hristomanov/education/aigate/StrictDeadline.java#strict-parse -->
```java
public static LocalDate parse(String value) {
    if (value == null || !CANONICAL.matcher(value).matches()) {
        throw new IllegalArgumentException("Expected MM/dd/yyyy");
    }
    try {
        LocalDate result = LocalDate.parse(value, FORMATTER);
        if (result.getYear() < 1) {
            throw new IllegalArgumentException("Year must be 0001–9999");
        }
        return result;
    } catch (DateTimeParseException ex) {
        throw new IllegalArgumentException("Invalid calendar date", ex);
    }
}
```

[Source including pattern and formatter](lab/src/main/java/bg/hristomanov/education/aigate/StrictDeadline.java) · [10 named tests](lab/src/test/java/bg/hristomanov/education/aigate/DeadlineContractTest.java) check positive, negative, round-trip and legacy/partial counterexamples. A happy-path test passes both variants; no need to change expected values to rescue defective implementation. Try removing CANONICAL check (or change year bound); run tests in disposable branch and restore; named inventory is not a mutation test.

## Database boundary (conceptual)
Validate API wire representation before mapping to LocalDate. PostgreSQL DATE is date-only; Oracle DATE also stores time-of-day. Use typed JDBC/JPA mapping and explicit business rule for time, avoid implicit NLS_DATE_FORMAT, DateStyle, SQL text parsing or relying on Oracle empty-string behavior. Test round-trip with both real engines when applicable; LocalDate proleptic Gregorian behavior need not match historical SQL/driver handling. No DB implementation in this lesson; [existing PostgreSQL/Oracle comparison](../../../database/sql-labs/docs/VM-20-POSTGRESQL-ORACLE-COMPARISON.md).

## Decision contract
Кога: strict wire/business date input. Кога НЕ: intentional flexible localized UX (normalize at separate explicit boundary). Gain: reproducible meaning; cost: strict rejection/compatibility migration. Alternative: ISO_LOCAL_DATE if API contract may change; don't silently change existing contract. Proof: independent examples + named Java tests, no CargoTracker replay.

[DateTimeFormatter JDK25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/time/format/DateTimeFormatter.html); [SimpleDateFormat](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/text/SimpleDateFormat.html); [ResolverStyle](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/time/format/ResolverStyle.html).
