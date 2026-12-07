# Executable spec-driven hotel fixture

JDK25, Docker, Maven, Python3. Run from this directory:

```bash
python3 -m unittest discover -s sensors -p 'test_*.py'
python3 sensors/trace.py lint
python3 sensors/trace.py snapshot /tmp/sdd-snapshot.json
mvn -B --no-transfer-progress clean verify
python3 sensors/mutation.py
python3 sensors/trace.py verify /tmp/sdd-snapshot.json
```

Actual dev.sivalabs Testcontainers jOOQ codegen from Flyway on PostgreSQL17 in generate-sources; no checked-in generated code. Fresh build requires Docker even for Java sensors. Runtime PG Testcontainers separate; Boot real HTTP on loopback, fixture identity header (NOT production auth), independent JDBC seed and counts. HQL comparison uses actual Hibernate on same DB. Surefire compiled annotations and ArchUnit, Failsafe UC/TC/ORM. Exact inventory and snapshot verification. Python negative controls use copies of specs or synthetic reports; compiled mutation separately builds actual production domain code and changed variant, no original file modification. No model or original demo executed. Oracle manual [runbook](oracle/README.md). [Canonical spec](spec/README.md), generated report target/spec-coverage.json recommends Tested/Automated; committed status Approved, human acceptance not performed. No UI/browser or BPMN engine; not actual production authorization or benchmark. Actual version and runtime claims require CI logs.

The fixture defaults to loopback; do not expose its fixed identity adapter as authentication. Default CI omits any external acceptance record. The concurrency test holds the actual room row with an independent JDBC transaction, observes two real HTTP callers waiting on PostgreSQL locks, releases it and verifies only one confirmed booking. Booking JSON rejects non-integral and string guest counts instead of relying on coercion.
