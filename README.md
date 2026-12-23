# Education

## Бази данни — търсене по концепция

[Database engineering: PostgreSQL и Oracle](database/README.md) — общ вход към SQL, транзакции, JDBC, индекси, Hibernate, QueryDSL, миграции, CDC и distributed persistence. Всяка DB-dependent тема има кратко сравнение в основния си урок, връзка към подробната справка и отделно обозначение на реално провереното за всеки engine.


Лична, изпълнима Java/Spring инженерна knowledge base с примери, тестове и обяснения на български език.

Целта на repository-то не е да събира копирани snippets, а да превръща полезни материали от видеа, документации и реални production проблеми в малки лаборатории, които могат да бъдат стартирани, променяни и доказвани с тестове.

## Основни правила

- Кодът, имената на класове, методи, полета и package-и са на английски.
- README документацията и обяснителните коментари са на български.
- Всеки пример трябва да показва **какъв проблем решава**, **защо възниква**, **как можем да го докажем** и **как изглежда доброто решение**.
- **Задължителен decision contract за всяка нова техника:** какъв проблем решава; кога я използваме; кога НЕ; какво печелим; какво губим (latency, ресурси, сложност, цена, operational burden); по-проста алтернатива; работещ пример и тест. Ако дадена глава е само архитектурна бележка без runnable lab, изрично я обозначаваме като такава.
- Всеки учебен модул следва задължителен flow: **реален входен казус → разбиране на проблема → bad/good решение → доказателство → изходно обобщение**.
- README не започва директно с API или код. Първо трябва да е ясно **каква реална ситуация имаме, какво може да се обърка, защо проблемът е важен и какво ще научим**.
- README не приключва само с описание на API. В края се връщаме към първоначалния казус и описваме **какво решихме, защо решението е по-добро, ограниченията му, кога да го използваме/не използваме, mental model и practical checklist за реален проект/code review**.
- Когато е полезно, пазим `bad` и `good` вариант за директно сравнение.
- `bad` примерът трябва да е реалистичен и да обяснява защо изглежда разумно, а не да е нарочно очевидно грешен код.
- Примерите в `src/main` са production-like; тестовете и експериментите са в `src/test`.
- README е основната учебна документация. Важните концепции в него трябва да сочат с **директни относителни линкове към конкретните source/config/test файлове**, които ги демонстрират.
- Всеки модул има кратка карта **`README → код`**, за да може от теорията да се стигне до изпълнимия пример с един клик.
- В Java кода коментираме основно **защо** е използван даден подход и нетривиалното поведение; не дублираме целия README като JavaDoc/коментари.
- За persistence/database теми, когато е практично, примерите трябва да разглеждат PostgreSQL и Oracle и да описват специфичните разлики.
- За подходящи теми може да има `exercise` и `solution` варианти.
- Обучителните тестове обясняват какво и защо доказват; при полезни наблюдения извеждат кратки действителни counters/резултати, без да заменят assertions. Интерактивни локални HTML модели се добавят при учебна стойност. Виж [стандарта за тестове и визуализации](docs/EDUCATIONAL-TESTS-AND-VISUALIZATIONS.md) и [приоритизирания backlog по модули](docs/EDUCATIONAL-VISUALIZATION-BACKLOG.md).
- Използваме Java 25 като основна LTS версия и актуална съвместима Spring Boot 4.x версия.

- [Documentation Style Guide](docs/DOCUMENTATION-STYLE-GUIDE.md) и [Documentation Review Checklist](docs/DOCUMENTATION-REVIEW-CHECKLIST.md): audience/altitude, canonical specification, invisible rationale, source/evidence, docs as code и AI context. При промяна на поведение обновяваме и свързаната документация в същия PR.

## Учебен flow

```text
реален казус
→ защо е проблем
→ какво ще научим
→ naive / bad вариант
→ root cause
→ good решение
→ тест / доказателство
→ връщане към началния казус
→ какво научихме + кога да го използваме + checklist
```

Подробният стандарт за входа, изхода и финалната проверка на всеки модул е в [`docs/LEARNING-MODULE-TEMPLATE.md`](docs/LEARNING-MODULE-TEMPLATE.md).

## Авторски източници → тематични учебни програми

- [Vlad Mihalcea — High-Performance Persistence & SQL: източници, карта на 30 теми и план за реализация](docs/sources/vlad-mihalcea/README.md). Това е **backlog и източников каталог**, а не обещание, че всички лаборатории са готови.

## Design Debt & Model Tension (DD-01–08)

- [**Design Debt — Topçu & Chevalier**](spring/architecture/strategic-ddd/design-debt/README.md): explicit models, valid states, intrinsic/extrinsic coupling, model mitosis и socio-technical debt; Java 25 и PG17/Oracle19c evidence.

## Software Documentation Engineering (DOC-01–06)

- [**Documentation Engineering — Christian Heitzmann**](docs/documentation-engineering/README.md): audiences, altitudes, specification-first, rationale/debt, AsciiDoc/Antora, Markdown quality gates, AI-ready context. [Практическа Java 25 спецификация](docs/documentation-engineering/SPECIFICATION.md) · [NotebookLM и active recall](docs/documentation-engineering/NOTEBOOKLM-PROMPT.md).

## Помощни материали за учене

- [NotebookLM — prompt за превръщане на техническо видео в задълбочена аудио лекция на български](docs/NOTEBOOKLM-TECHNICAL-AUDIO-PROMPT.md)

## Реални production казуси (Engineering Case Studies)

- [Case Studies — индекс на реални инженерни проблеми и решения](docs/case-studies/README.md)
  - [Case 007 — PDF/Brotli: proposed vs specified vs implemented vs adopted](docs/case-studies/007-pdf-brotli-standards-adoption.md)
- [Case 006 — Brewlet: Java OCI artifact + node-managed JDK, Kubernetes RuntimeClass и рисковете на preview архитектурата](docs/case-studies/006-brewlet-java-oci-runtime.md)
- [Decathlon — как премахват Kafka dual write чрез PostgreSQL CDC, и защо наблюдават WAL](docs/case-studies/001-decathlon-kafka-business-table-cdc.md)
- [Commerzbank — 11 TB Exadata cold-cache инцидент, SQL и архитектурна миграция към PostgreSQL (Case 002)](docs/case-studies/002-commerzbank-exadata-performance-incident.md)
- [Skyro — Temporal Saga cancellation и orphaned holds (Case 003)](docs/case-studies/003-skyro-temporal-saga-cancellation.md)
- [Port of Rotterdam — microservice overload → domain-first modular monolith migration (Case 004)](docs/case-studies/004-port-of-rotterdam-modular-monolith.md)
- [Hardwood — AI-assisted Parquet engineering, test oracles и page-level performance (Case 005)](docs/case-studies/005-hardwood-ai-parquet-engineering.md)

## Персонален учебен план и диагностика

**Учене от най-основното към Mid+ / Early Senior**, на микро-теми за 20–30-минутни сесии. За всяка тема правим адаптивен тест, коригираме не само знанията, но и точността на техническия изказ и поддържаме преговори на D+1, D+7 и D+30.

- [Старт тук: Education — учебна система](docs/learning/README.md)
- [Приоритети P0/P1/P2 и микро-теми](docs/learning/ROADMAP.md)
- [Диагностичен протокол и корекции на техническия изказ](docs/learning/ASSESSMENT-PROTOCOL.md)
- [Актуален прогрес и следващи проверки](docs/learning/PROGRESS.md)
- [Шаблон за сесия и отчет](docs/learning/SESSION-TEMPLATE.md)
- [Concept Notes — професионални обяснения за бърз преговор и аудио](docs/learning/concepts/README.md)

Оценки се записват **само след реални отговори**; приключените материали не са равнозначни на доказано усвоени знания. Актуалният progress в GitHub е основният източник.

## Задължително правило за източниците

**Всеки учебен модул съдържа секция `Оригинални източници` с директни линкове.**

Минимумът е:

1. оригиналното видео / статия / книга;
2. оригиналният примерен GitHub repository, ако има такъв;
3. официалната документация;
4. съответните JEP / RFC / specification документи;
5. допълнителните първични източници, използвани за актуализиране или проверка на материала.

Когато оригиналният материал използва по-стара или по-нова версия на Java, Spring или библиотека, нашият пример може да бъде адаптиран, но README трябва ясно да обяснява разликата и да запази линка към оригинала.

## Структура

```text
education/
├── java/
│   ├── algorithms/
│   ├── concurrency/
│   ├── collections/
│   └── jvm/
├── spring/
├── ai/
├── persistence/
├── database/
├── design-patterns/
└── system-design/
```

Структурата ще се разширява постепенно според реалните теми, вместо предварително да създаваме празни директории.

## Свързани лекции: Spring Boot Reads & Writes (Vlad Mihalcea / Jos Roseboom)

- [**Spring Boot Performance Engineering — Optimizing Writes & Reads**](persistence/hibernate-performance/docs/WEBINAR-READ-WRITE-PERFORMANCE.md) — разбор по **реалните английски субтитри на двете видеа**, PetClinic demo branches, JDBC batching/`IDENTITY`/`SEQUENCE`, PostgreSQL rewrite/COPY, StatelessSession, N+1, Blaze Entity Views, keyset; решения, trade-offs и честно измерване.
- [Упражнения и H2/PostgreSQL тестове](persistence/hibernate-performance/WEBINAR-EXERCISES.md) · [NotebookLM аудио prompt](persistence/hibernate-performance/NOTEBOOKLM-READ-WRITE-WEBINAR.md) · [PostgreSQL COPY rollback SQL demo](persistence/hibernate-performance/sql/copy-transaction-demo.sql).
- Оригинални видеа: [Writes](https://youtu.be/p4-8gRoIaAg) и [Reads](https://youtu.be/r_Akpdq5tUw). **„25×“ е demo claim, не наше измерване**; новата глава преизползва наличните runnable лаборатории, без излишно копиране на код.

## Лаборатории

### Database / SQL — Vlad Mihalcea

- [VM-27 — Hibernate Envers, auditing, soft delete и CDC](persistence/hibernate-performance/docs/VM-27-AUDITING-CDC.md)
- [VM-28 — Entity inheritance и polymorphic SQL trade-offs](persistence/hibernate-performance/docs/VM-28-ENTITY-INHERITANCE.md)
- [VM-29 — Recursive SQL с cycle detection и window ranking](database/sql-labs/docs/VM-29-HIERARCHICAL-ANALYTICS.md)
- [VM-30 — Hibernate upgrades и real dialect contract](persistence/hibernate-performance/docs/VM-30-HIBERNATE-UPGRADE-PORTABILITY.md)


- [VM-24 — PostgreSQL UPSERT under concurrency](database/sql-labs/docs/VM-24-ATOMIC-UPSERT.md).
- [VM-25 — Flyway schema migrations и checksum validation](database/sql-labs/docs/VM-25-FLYWAY-MIGRATIONS.md).


- [VM-22 — Hibernate JSONB, enum, Instant и type mapping](persistence/hibernate-performance/docs/VM-22-ADVANCED-TYPES.md).
- [VM-23 — Native SQL, SQL function и JDBC DTO mapping](database/sql-labs/docs/VM-23-NATIVE-SQL-PROCEDURES.md).

### Database / SQL — Vlad Mihalcea

- [VM-19 — Hibernate L1/L2/Query Cache и invalidation](persistence/hibernate-performance/docs/VM-19-HIBERNATE-CACHE.md), с негативен тест за stale entity след direct JDBC write.


- [VM-20 — PostgreSQL 17 ↔ Oracle 19c SQL semantics, indexes, JSON, sequences, plans and pagination](database/sql-labs/docs/VM-20-POSTGRESQL-ORACLE-COMPARISON.md) — real PG integration tests плюс ръчни Oracle scripts.


- [VM-26 — Hikari pool sizing, admission control, backpressure and read-only routing caveats](database/transaction-labs/VM-26-POOL-BACKPRESSURE.md), с [работещи Hikari тестове](database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PoolAdmissionGateTest.java).


- [VM-21 — SQL/ORM observability runbook](persistence/hibernate-performance/VM-21-SQL-OBSERVABILITY.md), с изпълними tests от наличните Hibernate, Hikari и PostgreSQL лаборатории.


- [VM-18 — JDBC streaming, PostgreSQL cursor fetch-size и statement caching](database/transaction-labs/VM-18-JDBC-FETCH-SIZE-STREAMING.md), с [реални PostgreSQL тестове](database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PostgresFetchingLabIT.java).


- [VM-15: Spring declarative transactions, proxy interception, REQUIRED/REQUIRES_NEW/NESTED, rollback rules](persistence/repository-unit-of-work/VM-15-SPRING-TRANSACTION-PROPAGATION.md) — [test lab](persistence/repository-unit-of-work/src/test/java/bg/hristomanov/education/uow/VladSpringTransactionsTest.java).


- [VM-11–VM-14 и VM-16: Hibernate identifiers, N+1 fetching, DTO/keyset pagination, JDBC batch execution, Spring Data repository traps](persistence/hibernate-performance/README.md).
- [VM-17: QueryDSL vs Spring Specification — Page/Slice, explicit COUNT, safe bind predicates](persistence/specification-querydsl/VM-17-PAGE-SLICE-COUNT.md).
  - [Практически задачи](persistence/hibernate-performance/EXERCISES.md) · [NotebookLM audio](persistence/hibernate-performance/NOTEBOOKLM-PROMPT.md) · [таргетиран Hibernate/QueryDSL CI](.github/workflows/vlad-hibernate-performance.yml).


- [VM-05–VM-07: Hikari connection lease, MVCC/isolation, optimistic/pessimistic locking and deadlock — PostgreSQL lab](database/transaction-labs/README.md).
- [VM-08–VM-10: managed/detached/merge, AUTO flush, cascade/orphanRemoval — existing JPA lab](persistence/repository-unit-of-work/VM-08-ENTITY-LIFECYCLE.md) · [VM-09](persistence/repository-unit-of-work/VM-09-FLUSH-DIRTY-CHECKING.md) · [VM-10](persistence/repository-unit-of-work/VM-10-MAPPINGS-CASCADE-ORPHAN.md).
  - [SQL + JPA path-filtered PostgreSQL CI](.github/workflows/vlad-transactions.yml). The PostgreSQL suite requires an explicit Maven profile.


- [VM-01–VM-04: SQL correctness, constraints, CTE/window functions, indexes/EXPLAIN — изпълними JDBC + PostgreSQL лаборатории](database/sql-labs/README.md).
  - [Упражнения и диагностика](database/sql-labs/EXERCISES.md) · [NotebookLM аудио урок](database/sql-labs/NOTEBOOKLM-PROMPT.md) · [Останалите теми и зависимости](docs/sources/vlad-mihalcea/TOPIC-MAP.md).
  - Отделният PostgreSQL профил не се изпълнява при обикновен `mvn verify` и се проверява от [таргетиран workflow](.github/workflows/vlad-sql-labs.yml).

### Modern Java (Java 25 runnable + Java 26/27 version notes)

- [Java Evolution Guide — 17 → 21 → 25 → 26 → 27 → 28](java/JAVA-EVOLUTION-GUIDE.md)
  - [Devoxx 2026 Playful Modern Java — targeted additions, без дублиране](java/MODERN-JAVA-PLAYFUL-FOLLOWUPS.md)
  - [P2 JDK27 Lazy Constants — preview self-check и CI](java/experiments/jdk27-lazy-constants/README.md)
  - [P1/P2 Everyday JSON — real JDK28 EA JEP 540 lab + Java25 strict Jackson tests](java/experiments/jdk28-simple-json/README.md)
    - [NotebookLM — Everyday JSON, correctness и JVM diagnostics](java/experiments/jdk28-simple-json/NOTEBOOKLM-PROMPT.md)
  - [P3 Java Next Tech Radar — Babylon, Detroit и статуса на Panama/Loom/Lilliput](java/JAVA-NEXT-TECH-RADAR.md)
- [Devoxx 2026 — P1/P2/P3 NotebookLM аудио уроци](java/MODERN-JAVA-NOTEBOOKLM-PROMPTS.md)
- [P1 Data-Oriented Programming — records, sealed types, pattern matching и exhaustiveness](java/language/data-oriented-programming/README.md)
  - [P1 JEP 500 — final-field reflection, Java25/26 CLI + CI negative tests](java/jvm/final-field-integrity/README.md)
  - [P1 Gavin Bierman — Record reconstruction invariants (Java25 + JUnit)](java/language/data-oriented-programming/RECORD-RECONSTRUCTION-INVARIANTS.md)
  - [P1 Richard Groß — Deserialization invariants: legacy Serializable vs record canonical constructor (Java25 JUnit)](java/language/data-oriented-programming/DESERIALIZATION-AND-ENCAPSULATION.md)
  - [NotebookLM — Destructuring, serialization и Java 26 integrity](java/language/data-oriented-programming/DESTRUCTURING-NOTEBOOKLM-PROMPT.md)
  - [P1 Gavin Bierman — Exact numeric conversion, int→float + independent oracle](java/language/data-oriented-programming/NUMERIC-CONVERSION-EXACTNESS.md)
  - [P2 Data interfaces / user-defined deconstruction — Java25 stable API + proposal distinctions](java/language/data-oriented-programming/DATA-INTERFACES-AND-DECONSTRUCTION.md)
  - [P2 Flexible Constructor Bodies — JEP513 Java25 runnable tests](java/language/data-oriented-programming/FLEXIBLE-CONSTRUCTOR-BODIES.md)
  - [P1/P2 Valhalla — José Paumard & Rémi Forax: nullable/atomic flattening, LoadableDescriptors и JDK28 EA proof](java/language/data-oriented-programming/VALHALLA-VALUE-OBJECTS.md#71-ново-p1-допълнение--will-valhalla-fix-tonys-billion-dollar-mistake-paumard--forax)
  - [P2 same Java25 source / two classfiles + value record nullable tests](java/language/data-oriented-programming/JDK28-EA-LAB.md#p2--loadabledescriptors-един-изходен-код-два-class-file-режима)
  - [P3 null-restricted storage / primitive classes future watch](java/JAVA-NEXT-TECH-RADAR.md#p3--valhalla-null-restricted-storage-и-primitive-classes)

- [P1 Project Valhalla — JDK 28 Value Objects, identity и migration (Java 25 tests + JDK 28 EA)](java/language/data-oriented-programming/VALHALLA-VALUE-OBJECTS.md)
  - [P2 Project Amber — primitive patterns, proposed withers и deconstructible classes](java/language/data-oriented-programming/AMBER-FUTURE-DESIGN.md)
- [P1 Stream Gatherers — windowing, scan/fold, bounded concurrency и distinctBy](java/streams/stream-gatherers/README.md)
  - [P1 Shared ForkJoinPool starvation vs bounded Virtual Thread mapping — JUnit lab](java/streams/stream-gatherers/PARALLEL-STREAM-STARVATION.md)
- [P1 Quarkus/Jackson JVM investigation — megamorphic dispatch, JIT spilling и честни JMH benchmarks](java/jvm/performance-evolution/QUARKUS-JACKSON-JIT-REGRESSION.md)
  - [P2 Quarkus build-time metaprogramming — Jandex, BuildItem, Gizmo, real CDI bean and HTTP tests](spring/framework-internals/quarkus-build-time/README.md)
  - [NotebookLM — Quarkus/JIT](spring/framework-internals/quarkus-build-time/NOTEBOOKLM-PROMPT.md)

- [P2 GraalVM Native Image — compatibility, Layers, Crema, Web Image (Devoxx 2026)](java/jvm/graalvm-native-image/README.md)
  - [Native Image Layers — 2 consumers и RSS/PSS experiment](java/jvm/graalvm-native-image/LAYERS-LAB.md)
  - [Crema/Byte Buddy — runtime class loading и JUnit](java/jvm/graalvm-native-image/CREMA-EXPERIMENT.md)
  - [Web Image / WebAssembly — P3 radar](java/jvm/graalvm-native-image/WEB-IMAGE-RADAR.md)
  - [NotebookLM аудио урок + упражнения](java/jvm/graalvm-native-image/NOTEBOOKLM-PROMPT.md)

- [P1 The Year of the Runtime — Ron Pressler, JVM evolvability и AI code review](java/jvm/performance-evolution/RUNTIME-FIRST-AI-ERA.md)
  - [P2 AI-assisted JFR — Java25 @Contextual events, real JUnit recording и безопасна извадка](java/jvm/jfr-troubleshooting/AI-ASSISTED-JFR-INVESTIGATION.md)
  - [NotebookLM — The Year of the Runtime](java/jvm/performance-evolution/YEAR-OF-RUNTIME-NOTEBOOKLM-PROMPT.md)

- [P1 JVM Performance / Project Leyden — AOT cache, Compact Object Headers и измервания](java/jvm/performance-evolution/README.md)
  - [P1 JDK26/27 GC, G1 default и cross-JDK upgrade lab](java/jvm/performance-evolution/JDK26-27-GC-UPGRADE.md)
  - [P1 JVM в контейнер — CPU/memory cgroups, OOMKilled, heap vs RSS, jlink, AOT, diagnostics](java/jvm/performance-evolution/JVM-IN-CONTAINERS.md)
  - [P1 Big Runtimes — JIT, abstraction cost, deoptimization, GC, JMH и Spring Boot/JFR labs](java/jvm/performance-evolution/BIG-RUNTIMES-JIT-ABSTRACTIONS.md)
  - [P2 JDK 28 Leyden — AOT native code compilation, compatibility и честно измерване](java/jvm/performance-evolution/LEYDEN-JDK28-AOT-CODE.md)
  - [P1 Benchmark Correctness — Coordinated Omission, bottlenecks, честни p99/throughput измервания](java/jvm/performance-evolution/BENCHMARK-CORRECTNESS.md)
  - [P1 SIMD / ILP Benchmark Fairness — доказване на реален performance gain](java/jvm/performance-evolution/SIMD-ILP-BENCHMARKING.md)
  - [P2 Java SIMD Vector API — runnable Java 25 lab, JUnit и JMH](java/jvm/vector-api/README.md)
    - [P2 JDK27 C2 subword auto-vectorization](java/jvm/vector-api/JDK27-SUBWORD-AUTO-VECTORIZATION.md)
    - [NotebookLM български аудио prompt](java/jvm/vector-api/NOTEBOOKLM-PROMPT.md)
  - [P3 Elasticsearch/Lucene case study — BBQ, simdvec/FFM, ES|QL Swiss hashing](java/jvm/performance-evolution/ELASTICSEARCH-SIMD-CASE-STUDY.md)
  - [P2 Hardwood engineering lab — bounded page pipeline, conservative pruning, independent JUnit oracle](java/jvm/performance-evolution/HARDWOOD-ENGINEERING-LABS.md)
- [P2 Sequenced Collections — encounter order и backed reversed views](java/collections/sequenced-collections/README.md)

### Java / Concurrency

- **[P1 Virtual Threads: custom schedulers, Netty boundaries и resource bulkheads](java/concurrency/project-loom/CUSTOM-SCHEDULERS-AND-EVENT-LOOPS.md)** — [Java25 JUnit](java/concurrency/project-loom/loom-labs/src/test/java/bg/hristomanov/education/loom/labs/limit/ResourceBulkheadsOnVirtualThreadsTest.java); без нестабилни custom scheduler API

- [Project Loom — Virtual Threads, Structured Concurrency и Scoped Values](java/concurrency/project-loom/README.md)
  - [P2 JDK26 Virtual Threads и class initializer wait](java/concurrency/project-loom/JDK26-CLASS-INITIALIZATION-WAIT.md)
  - [Допълнителни Virtual Threads labs — custom Joiner, context, load и observability](java/concurrency/project-loom/VIRTUAL-THREADS-LABS.md)

### Java / JVM

- **[P1 JPMS и strong encapsulation — `exports`, `opens`, module path](java/jvm/jpms-encapsulation/README.md)** — 3 реални Java25 named modules, negative javac + runtime reflection denial
- **[P1 Java upgrade — `jdeprscan`/`jdeps` и deprecated API](java/jvm/jdk-upgrade-tooling/README.md)** — negative compiler/bytecode tests
- **[P2 JDK28 EA ZGC Adaptive Heap Sizing (JEP 546)](java/jvm/performance-evolution/JDK28-ZGC-ADAPTIVE-HEAP.md)** — manual opt-in сравнение, без измислен benchmark

- [**P1 Method Handles: Reflection → FFM, Lookup, MethodType, invokeExact, CallSite и security**](java/jvm/method-handles/README.md) — Java 25 tests, bytecode inspection и cross-links към [JMH](java/jvm/performance-evolution-benchmarks/README.md)
  - [P2 експериментален marshalling модел: кеширани record accessors, allowlist и schema V1/V2](java/jvm/method-handles/MARSHALLING-PROTOTYPE.md)


- [P1 Java Agents, Byte Buddy и OpenTelemetry instrumentation](java/jvm/java-agent-instrumentation/README.md) — реален bytecode и JUnit child-JVM tests
  - [Benchmark и decision guide](java/jvm/java-agent-instrumentation/BENCHMARK-AND-DECISIONS.md)
  - [Spring Boot 4 + OpenTelemetry HTTP/Redis demo](spring/observability/otel-agent-demo/README.md)


- [P2 Java Native Interoperability — FFM API, Arena/MemorySegment, C downcalls, JUnit and optional jextract](java/jvm/native-interoperability/README.md)
  - [P2 JDK28 EA confined Arena pools — safety + benchmark](java/jvm/native-interoperability/JDK28-CONFINED-ARENA-POOLS.md)
  - [jextract — optional self-built C header → Java binding lab](java/jvm/native-interoperability/JEXTRACT-LAB.md)
  - [P2 `String` → native UTF-8: защо mutable zero-copy API е опасен](java/jvm/native-interoperability/STRING-NATIVE-COPY-BOUNDARY.md)
- [JDK Flight Recorder — production profiling и troubleshooting](java/jvm/jfr-troubleshooting/README.md)
  - [P1 IntelliJ IDEA Logpoints / Stream Debugger / AI debugging safety playbook](java/jvm/jfr-troubleshooting/INTELLIJ-DEBUGGER-PLAYBOOK.md)

### Java / Build Engineering & CI/CD

- [P2 Reproducible Builds & Build Integrity with Maven — Spring Boot JAR, determinism, two clean builds, SHA-256 и negative lab](java/build/reproducible-maven/README.md)
  - [P2 Green Maven Builds — CI Efficiency, compile-once artifact reuse, JUnit parallelism и safe workflow rules](java/build/reproducible-maven/CI-EFFICIENCY.md)
  - [CI Efficiency — runnable labs и отрицателни контроли](java/build/reproducible-maven/CI-EFFICIENCY-LABS.md)
  - [NotebookLM audio prompt — Maven reproducibility и build integrity](java/build/reproducible-maven/NOTEBOOKLM-PROMPT.md)
  - [P1 Software Gardening — Dependabot/Renovate, controlled upgrades и OpenRewrite decisions](java/build/reproducible-maven/SOFTWARE-GARDENING.md)
  - [P2 Long-Haul OSS Lifecycle — EOL/backport/extended support и exit strategy](java/build/reproducible-maven/OPEN-SOURCE-LIFECYCLE-EOL.md)
  - [NotebookLM — EOL, VEX, provenance и live patching](java/build/reproducible-maven/OPEN-SOURCE-LIFECYCLE-NOTEBOOKLM-PROMPT.md)

### Java / Algorithms

- [Data Structures & Algorithms — Java 25 roadmap](java/algorithms/README.md)
- **[P1 Constraint Optimization — Timefold Solver 2.8 (Java 25)](java/optimization/constraint-solving/README.md)**: hard/medium/soft, `@PlanningEntity`, AssignmentOption, JUnit `ConstraintVerifier`, independent score oracle
  - [P2 Routing & Replanning](java/optimization/constraint-solving/ROUTING-AND-REPLANNING.md): time windows reference search, `@PlanningPin`, pinned batch replanning
  - [P2 Spring Async SolverManager — architecture (non-runnable note)](java/optimization/constraint-solving/ASYNC-SPRING-INTEGRATION.md)
  - [01. Algorithmic Thinking & Complexity](java/algorithms/01-algorithmic-thinking-complexity/README.md)
    - [P2 Snake in 10 Lines — constraints, 1D representation, Deque/Set, edge-case JUnit и reference parity](java/algorithms/01-algorithmic-thinking-complexity/SNAKE-CONSTRAINT-DRIVEN-DESIGN.md)
  - [02. Linear Data Structures](java/algorithms/02-linear-data-structures/README.md)
  - [03. Hashing](java/algorithms/03-hashing/README.md)
    - [P2 JDK26/27 record hashing и HashMap bulk copy](java/algorithms/03-hashing/JDK26-27-MAP-PERFORMANCE.md)
  - [04. Searching & Sorting](java/algorithms/04-searching-sorting/README.md)
    - [P3 Hybrid Search / Reciprocal Rank Fusion Java25 algorithm & tests](java/algorithms/04-searching-sorting/HYBRID-RANK-FUSION.md)
  - [05. Trees & Heaps](java/algorithms/05-trees-heaps/README.md)
  - [06. Graph Fundamentals](java/algorithms/06-graph-fundamentals/README.md)
  - [07. Graph Algorithms](java/algorithms/07-graph-algorithms/README.md)
  - [08. Algorithmic Problem Solving](java/algorithms/08-algorithmic-problem-solving/README.md)

### Spring / Framework & Platform

- [P1 Bootiful Spring Boot 4 — миграция, API versioning, lazy JDBC, retry, concurrency и decision labs](spring/boot4/README.md)
  - [Boot 3.5 → 4.1 migration & compatibility](spring/boot4/01-MIGRATION-AND-COMPATIBILITY.md)
  - [Virtual Threads, transaction boundaries & Hikari proof](spring/boot4/02-TRANSACTIONS-VIRTUAL-THREADS.md)
  - [API Versioning, Retry & Concurrency Limits](spring/boot4/03-API-VERSIONING-RESILIENCE.md)
  - [P2 gRPC / Quartz vs JobRunr / BeanRegistrar — decision guides](spring/boot4/04-GRPC-JOBS-BEAN-REGISTRATION.md)
  - [P2 Observability, SSRF, JVM/Leyden — измерване и ограничения](spring/boot4/05-OBSERVABILITY-SECURITY-JVM.md)
  - [NotebookLM prompts и упражнения](spring/boot4/NOTEBOOKLM-PROMPTS.md)

### Spring / Security

- [**P1 Application Security & Software Supply Chain — SEC-01–08 (Soroosh Khodami)**](spring/security/SECURITY-CURRICULUM.md): OWASP Top 10:2025, DB/Redis least privilege, secure CI, Maven policy, JAR signing, detection, CVE triage и AI/cloud posture; [учебни упражнения](spring/security/SECURITY-NOTEBOOKLM.md). Java 25, PG17 real IT, Oracle19c manual.

- [P1 Bootiful Security — authentication, password hashes, passkeys, MFA, OAuth2, BFF и MCP](spring/security/bootiful-security/README.md)
  - [OAuth2/OIDC, Token Relay, BFF и secured MCP — architecture](spring/security/bootiful-security/OAUTH2-BFF-MCP.md)
  - [Hands-on exercises + Senior recall](spring/security/bootiful-security/EXERCISES.md)

- [P2 Post-Quantum Cryptography — ML-KEM, HKDF, AES-GCM, ML-DSA и hybrid TLS migration](spring/security/post-quantum-cryptography/README.md)
  - [Gateway/TLS 1.3, negotiated group, JWT/PKI граници](spring/security/post-quantum-cryptography/TLS-AND-MIGRATION.md)
  - [NotebookLM аудио урок](spring/security/post-quantum-cryptography/NOTEBOOKLM-PROMPT.md)

- [P1 STRIDE Threat Modeling — Spring Boot object-level authorization, spoofing и HTTP negative tests](spring/security/threat-modeling/README.md)
- [P2 Homomorphic Encryption — Java 25 score oracle + real OpenFHE BFV encrypted computation](spring/security/privacy-preserving-computation/README.md)
  - [FHE schemes — BFV, BGV, CKKS, TFHE и bootstrapping](spring/security/privacy-preserving-computation/FHE-SCHEMES.md)
  - [FHE vs TEE vs MPC — архитектурни trade-offs](spring/security/privacy-preserving-computation/FHE-TRADEOFFS.md)
  - [Real OpenFHE lab — separate client/worker, signed integer oracle и negative tests](spring/security/privacy-preserving-computation/openfhe-lab/README.md)
  - [NotebookLM аудио урок](spring/security/privacy-preserving-computation/NOTEBOOKLM-PROMPT.md)
- [P1 EU Cyber Resilience Act — applicability, reporting, SBOM lifecycle, release evidence](docs/security/cra/README.md)
  - [Release evidence template](docs/security/cra/RELEASE-EVIDENCE-TEMPLATE.md)
  - [NotebookLM — CRA / Threat Modeling audio prompt](docs/security/cra/NOTEBOOKLM-PROMPT.md)

### Spring / Concurrency

- [Loom vs Reactive — WebMVC + Virtual Threads срещу WebFlux/Reactor](spring/concurrency/loom-vs-reactive/README.md)

### Infrastructure / Kubernetes for Java Developers

- [P1 Kubernetes for Java Backend Developers — Spring Boot 4 / kind, Deployments, probes, security, resource limits и rolling updates](infrastructure/kubernetes/README.md)
  - [Kubernetes operations — restart, OOMKilled, graceful shutdown, troubleshooting](infrastructure/kubernetes/OPERATIONS.md)
  - [P2 Live Patching vs Java Rolling Update — kernel/library/JDK/JAR decisions](infrastructure/kubernetes/LIVE-PATCHING-VS-ROLLING-UPDATES.md)
  - [P2 Advanced Kubernetes — Flox, mirrord, runtime sandboxes, admission и resource resize](infrastructure/kubernetes/ADVANCED-WATCH.md)

### Spring / Testing

- [Containers & Testcontainers — от Linux process до Spring Boot integration test](spring/testing/testcontainers/README.md)
  - [P1 Java container image hardening — minimal images, SBOM, signatures, CVE triage, reproducibility](spring/testing/testcontainers/JAVA-IMAGE-HARDENING.md)
  - [P1 SBOM accuracy lab — CycloneDX PURL reconciliation + 5 offline tests](spring/testing/testcontainers/SBOM-ACCURACY.md)
  - [P1 VEX/Backport Evidence — CycloneDX BOM-Link + 18 offline adversarial checks](spring/testing/testcontainers/VEX-BACKPORT-EVIDENCE.md)
  - [P2 Toxiproxy latency & JDK21/25 virtual-thread pinning lab](spring/testing/testcontainers/TOXIPROXY-VIRTUAL-THREADS.md)
  - [Hands-on labs за Windows 11 и macOS](spring/testing/testcontainers/LABS.md)
- [P1 Spring Boot Testing in the AI Era — unit/slice/HTTP, TestContext cache, mutation и AI тестове](spring/testing/ai-assisted-testing/README.md)
  - [P2 Architecture Testing — ArchUnit + Taikai, CI fitness rules и AI/SonarQube guardrails](spring/testing/ai-assisted-testing/06-ARCHITECTURE-TESTING-TAIKAI.md)
  - [Context caching & CI](spring/testing/ai-assisted-testing/02-CONTEXT-CACHING-CI.md)
  - [AI testing guardrails и mutation testing](spring/testing/ai-assisted-testing/03-AI-GUARDRAILS.md)
  - [NotebookLM P1 prompts](spring/testing/ai-assisted-testing/NOTEBOOKLM-PROMPTS.md)

### Spring / Caching

- [Caching curriculum overview](spring/caching/README.md)
- [Caching strategies — Cache-Aside, Write-Through, Write-Behind, Refresh-Ahead и Spring Cache](spring/caching/caching-strategies/README.md)
- [Redis Eviction — TTL, maxmemory, LRU, LFU и memory pressure](spring/caching/redis-eviction/README.md)
- [Distributed Caching — Spring Cache + Redis + L1/L2 near cache](spring/caching/distributed-caching/README.md)

### Spring / AI

- [Semantic Caching — exact vs semantic cache, thresholds и context isolation](spring/ai/semantic-caching/README.md)

### AI / Engineering — дългосрочна база знания

- [**AI Engineering — общ индекс, актуализиране и регистър на източниците**](ai/README.md)
  - [P1/P2 AI-Era Software Engineering — decisions, refactoring, archaeology, team interactions, ROI](ai/decision-engineering/README.md)
  - [AI knowledge maintenance](ai/KNOWLEDGE-MAINTENANCE.md) · [Source register](ai/SOURCE-REGISTER.md)

- [**P1 AI Evaluation — Eval-Driven Development (AE-01–10)**](ai/evaluation/README.md): golden datasets, deterministic/Dokimos, judges, RAG, tools, security, feedback and CI; [offline Java lab](ai/evaluation/lab/README.md), [opt-in live](ai/evaluation/live/README.md).

- [**P1 AI Security — Securing Agents and AI Applications (AS-01–13)**](ai/security/README.md): prompt injection, memory/RAG, authorization, approval, MCP/skills, output/egress, sandbox and security CI; [offline Java/Spring lab](ai/security/lab/README.md).

### AI / Agentic Development

- **[P1 Clean Architecture in the AI Era — ACA-01–08](ai/agentic-systems/clean-architecture/README.md)** — provider-independent AI ports, behavioral compatibility, real Maven/ArchUnit boundaries, PostgreSQL publication transactions and protected Git checks.
- **[P1 Governed Agentic Workflows — AGW-01–09](ai/agentic-systems/governed-workflows/README.md)** — context graphs, negative transfer, trajectory mining, actual Neo4j/Cypher, graph-to-Java compiler, drift and runtime grants.
- **[P1 Spring AI Agent Harness — SA-HARNESS-00–14](ai/agentic-systems/spring-harness/README.md)** — Spring AI 2.1 advisors, Session API, tool discovery, decision loops, durable confirmation, community tools and experimental Agent.
- **[P1 Enterprise Agentic Application Architecture — AA-01–11](ai/agentic-systems/README.md)** — pattern catalog, actual LangChain4j and Spring AI APIs with fixture models, durable PostgreSQL approval, isolated Quarkus CDI, MCP/A2A.

- **[P1 Secure agent sandboxes — AS-SBX-01–07](ai/security/sandbox/README.md)** — microVM vs container, host credential broker, kit/MCP policy, real Docker proof and artifact handoffs.

- **[P1 Multi-agent engineering — AE-FLEET-01–09](ai/agentic-development/fleet/README.md)** — task DAG, Git/Maven isolation, independent critique, Java LSP, cache-aware routing, release integrity and local BootUI diagnostics.

- **[P1 Agent-safe Java quality gates — AE-GATE-01–08](ai/agentic-development/quality-gates/README.md)** — Ed Burns; date contracts, named test evidence, isolated analyzer/compatibility negative controls and experiment design.

- **[P1 Modern Java 25 Code Review Contract за coding agents](ai/agentic-development/MODERN-JAVA-REVIEW-CONTRACT.md)** — semantics, security, tools, независими тестове и compatibility

- [AI-assisted development — instructions, skills, planning, agents и orchestration](ai/agentic-development/README.md)
  - [Project setup guide — от празен repository до организирана AI работа](ai/agentic-development/PROJECT-SETUP-GUIDE.md)
  - [Hands-on labs](ai/agentic-development/HANDS-ON.md)
  - [Vendor mapping — Codex, Claude, Copilot, Gemini като adapters](ai/agentic-development/VENDOR-MAPPING.md)

### Spring / Reliability

- [Idempotency — safe retries without duplicate side effects](spring/reliability/idempotency/README.md)
- [Retry + Timeout + Circuit Breaker + Bulkhead — fault-tolerance patterns](spring/reliability/fault-tolerance/README.md)
  - [P1 Production API Resilience — shared 429/Redis cooldown, resumable syncs, load shedding, credential recovery](spring/reliability/fault-tolerance/PRODUCTION-API-RESILIENCE-P1.md)

### Spring / Messaging

- [**P1 Event-Driven Consistency — EC-01–08**](spring/messaging/integration-patterns/consistency/README.md): decision axes, hybrid Saga, durable inbox, gaps, retry/DLT, Kafka vs XA, Modulith registry and failure testing; [H2/Modulith lab](spring/messaging/integration-patterns/consistency/lab/README.md), [targeted Kafka proof](spring/messaging/integration-patterns/consistency/kafka-lab/README.md).

- [P2 Integration Patterns — REST vs Queue vs Pub/Sub, coupling, commands/events and fair multi-tenant queues](spring/messaging/integration-patterns/README.md)
  - [01 — Integration Decision Guide (P2)](spring/messaging/integration-patterns/01-INTEGRATION-DECISION-GUIDE.md)
  - [02 — Queue Fairness, Noisy Neighbor, Cells and Shuffle Sharding (Java runnable lab)](spring/messaging/integration-patterns/02-QUEUE-FAIRNESS-NOISY-NEIGHBOR.md)
  - [03 — AsyncAPI Contract-First: OrderCreated sender/receiver specs, schema tests, CLI docs (P2)](spring/messaging/integration-patterns/03-ASYNCAPI-CONTRACT-FIRST.md)
  - [04 — Solve the Right Integration Problem: JSON/XML vs PDF extraction (P1)](spring/messaging/integration-patterns/04-SOLVE-THE-RIGHT-INTEGRATION-PROBLEM.md)
  - [05 — Protocol Adoption: Java 25 producer/consumer capability matrix + 12 JUnit tests (P1)](spring/messaging/integration-patterns/05-PROTOCOL-ADOPTION-AND-COMPATIBILITY.md)
  - [NotebookLM — legacy interoperability / PDF-Brotli и safe rollout](spring/messaging/integration-patterns/NOTEBOOKLM-LEGACY-INTEROPERABILITY.md)

- [Transactional Outbox + Idempotent Consumer / Inbox](spring/messaging/outbox-inbox/README.md)
- [Saga Pattern — orchestration, compensation и durable workflow state](spring/messaging/saga/README.md)
  - [Temporal Saga — cancellation, unknown outcomes и reconciliation (P1 Deep Dive)](spring/messaging/saga/TEMPORAL-CANCELLATION-DEEP-DIVE.md)

### Spring / Events

- [Domain Events — aggregate events, transaction phases и integration boundaries](spring/events/domain-events/README.md)

### System Design & Software Architecture (P1) — end-to-end

- [**Cloud Architecture — Resilience, Portability & Multi-Cloud (CA-01–08)**](system-design/cloud-architecture/README.md): deployment, boundaries, cross-cloud reliability, DR, IAM, data sync, FinOps и observability; [Java/Spring tests](system-design/cloud-architecture/lab/README.md).

- [**System Design & Architecture Track — 16 микро-теми**](system-design/README.md): от NFR/SLO и traffic estimates до architecture choices, boundaries, failure models и ADR
  - [1. Requirements, SLIs/SLOs, error budgets](system-design/01-REQUIREMENTS-SLOS.md)
  - [2. Capacity planning, throughput, Little's Law](system-design/02-CAPACITY-PERFORMANCE.md)
  - [3. Architecture styles, modular monolith vs microservices, DDD](system-design/03-STYLES-BOUNDARIES.md)
  - [4. Data ownership, consistency, sync/async communication](system-design/04-DATA-COMMUNICATION.md)
  - [5. Overload, failure containment, reliability, security](system-design/05-FAILURE-AND-OPERATIONS.md)
  - [6. C4 diagrams, ADRs and architecture fitness functions](system-design/06-C4-ADR-REVIEWS.md)
  - [7. Reporting/Signing Platform — full design capstone](system-design/07-REPORTING-PLATFORM-CASE.md)
  - [Runnable Java25 capacity & admission control lab](system-design/capacity-lab/README.md)
  - [16 diagnostic cases](system-design/ASSESSMENT-CASES.md) · [NotebookLM audio prompt](system-design/NOTEBOOKLM-PROMPT.md) · [Primary sources & evidence](system-design/SOURCES-AND-EVIDENCE.md)

### Spring / Architecture

- [CQRS — separate write/read models, synchronous и eventual projections](spring/architecture/cqrs/README.md)
- [Ports & Adapters / Hexagonal Architecture — build-enforced inside/outside boundaries](spring/architecture/hexagonal-architecture/README.md)
  - [P2 The Hexagonal Hangover — architecture trade-offs, cohesion/coupling/distance/volatility и code review](spring/architecture/hexagonal-architecture/P2-ARCHITECTURE-DECISIONS.md)
- [Strategic DDD & Microservice Boundaries — Context Mapping, ACL и executable Java/Spring labs (P1)](spring/architecture/strategic-ddd/README.md)
  - [1.1 Fundamentals — Bounded Contexts, Ownership & Boundaries](spring/architecture/strategic-ddd/01-STRATEGIC-DDD-AND-BOUNDARIES.md)
  - [1.2 Deep Dive — Context Mapping & Integration Relationships](spring/architecture/strategic-ddd/02-CONTEXT-MAPPING.md)
  - [1.3 Hands-on — Maven boundaries, ACL, local projections и ArchUnit](spring/architecture/strategic-ddd/03-LABS.md)
  - [1.4 P1 EventStorming — Workshop за откриване на реални бизнес граници](spring/architecture/strategic-ddd/04-EVENTSTORMING-WORKSHOP.md)
  - [1.5 P1 Spring Modulith — executable modules, verification и module tests](spring/architecture/strategic-ddd/05-SPRING-MODULITH.md)
  - [Port Clearance Modulith — Java 25 runnable lab](spring/architecture/strategic-ddd/modulith-lab/README.md)
  - [NotebookLM — два P1 prompts (EventStorming и Spring Modulith)](spring/architecture/strategic-ddd/NOTEBOOKLM-EVENTSTORMING-MODULITH.md)
- [Event Sourcing — append-only streams, replay, projections, concurrency и snapshots](spring/architecture/event-sourcing/README.md)

### Persistence / Query Design

- [**P2 DuckDB Analytical SQL — Java25 JDBC, CSV/Parquet, 12 JUnit tests + DuckLake/Quack decision guide**](persistence/analytical-sql-duckdb/README.md)
  - [NotebookLM — From Laptop to Lakehouse](persistence/analytical-sql-duckdb/NOTEBOOKLM-PROMPT.md)

- [Specification Pattern + QueryDSL — composable dynamic search](persistence/specification-querydsl/README.md)
- [Repository + Unit of Work — JPA persistence context, dirty checking и transaction semantics](persistence/repository-unit-of-work/README.md)
- [P1 Devoxx Deep Dive — When ORM Becomes OMG: HikariCP, transaction boundaries, N+1 и DTO projections](persistence/jpa-performance/README.md)
  - [Практически упражнения — connection lifecycle, fetch plans и production diagnosis](persistence/jpa-performance/EXERCISES.md)
  - [NotebookLM — аудио урок по JPA/Hibernate performance](persistence/jpa-performance/NOTEBOOKLM-PROMPT.md)

### Design Patterns

- [Design Patterns Atlas — problem-first Java/Spring patterns](design-patterns/README.md)
  - [Creational patterns](design-patterns/creational/README.md)
  - [Structural patterns](design-patterns/structural/README.md)
  - [Behavioral patterns](design-patterns/behavioral/README.md)
  - [Pattern comparisons](design-patterns/PATTERN-COMPARISONS.md)
  - [Spring mapping](design-patterns/SPRING-MAPPING.md)
  - [Backend/Application patterns roadmap](design-patterns/BACKEND-PATTERNS-ROADMAP.md)
  - [**Mastery Track — 25 concepts, diagnosis and checkpoints**](design-patterns/MASTERY-TRACK.md)
  - [Diagnostic scenario bank — no answers upfront](design-patterns/ASSESSMENT-CASES.md)
  - [Refactoring Katas — naive code, trade-offs and negative tests](design-patterns/REFACTORING-KATAS.md)
  - [Advanced patterns — Interpreter, Null Object, Data Mapper](design-patterns/advanced/README.md)
  - [Spring Boot mastery capstone — executable report workflow](design-patterns/mastery-lab/README.md)
  - [Verified sources, claims and executable test evidence](design-patterns/SOURCES-AND-EVIDENCE.md)

## VM-32 — Multi-tenancy & Database Isolation

Нова самостоятелна учебна тема в съществуващия Hibernate модул. Трите модела на изолация, действителни PostgreSQL тестове и Oracle VPD manual. [VM-32 — Multi-tenancy](persistence/hibernate-performance/docs/VM-32-MULTI-TENANCY.md) — PostgreSQL 17 / Oracle 19c, evidence per engine; Oracle manual-only.
