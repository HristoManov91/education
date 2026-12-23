# Education — анализ за интерактивно надграждане

Дата: 23.12.2026. Статус: **предложения за backlog, не реализирани визуализации**. Приоритетите тук са за образователна визуализация, не са промяна на [персоналния roadmap](learning/ROADMAP.md).

## База и обхват

Инвентаризация на `main` при commit `9c3494f45737cd6c87c0c865630cdf5ba4da7b1f`: 3 216 tracked файлови записа, 474 Java файла под `src/test` (включително helpers/IT, **не** брой test methods), 35 такива файла в осемте DSA модула. Разпределение:

| Track | Java файлове под src/test |
| --- | ---: |
| Java | 97 |
| Database | 30 |
| Persistence | 70 |
| Spring | 86 |
| Design patterns | 16 |
| System design | 7 |
| Infrastructure | 3 |
| AI | 164 |
| Docs | 1 |

Два tracked HTML файла: AI extension panel и MCP test resource. Не са общ каталог на учебни демонстрации. Отвореният [PR #230](https://github.com/HristoManov91/education/pull/230) има отделно Vue/Vite learning-app, не е в main и не е предмет на тази промяна. Не дублираме и не модифицираме този PR; при реализация преглеждаме повторно неговия статус и преизползваме подходящи модели само ако са одобрени и проверени за offline употреба.

Метод: целият recursive tree, root README, DSA index, canonical standards, learning roadmap и извадка от 6 конкретни test файла. Това е пълна структурна инвентаризация, но **не** line-by-line audit на всички 474 файла или всички README; не твърдим, че всички са без коментари или некачествени. Проверка на конкретния source/test/versions и official sources е част от всяка реализация.

## 1. Потвърдени възможности в тестовете

Линковете са към текущите класове. Числата са прочетени от assertions, не са резултати от ново изпълнение.

| Тест | Съществуващо доказателство (очаквано) | Подобрение |
| --- | --- | --- |
| [ProductValidationComplexityTest](../java/algorithms/01-algorithmic-thinking-complexity/src/test/java/bg/hristomanov/education/algorithms/complexity/ProductValidationComplexityTest.java) | И двете реализации отхвърлят ID 2,99; 100→1000 продукта/линии: nested comparisons 10 000→1 000 000, indexed logical operations 200→2 000 | Обясни защо липсващите ID принуждават full scan, какво означава equality на business резултатите; печатай действителните counters, входове и growth factors 100×/10×. Не са еднакви CPU операции. |
| [OperationGrowthTest](../java/algorithms/01-algorithmic-thinking-complexity/src/test/java/bg/hristomanov/education/algorithms/complexity/OperationGrowthTest.java) | linear 10×, quadratic 100× при n 10×; 1024→1048576 halving steps 10→20 | Таблица input/counter/growth, разлика additive/logarithmic спрямо multiplicative, не benchmark. |
| [GrowingIntBufferTest](../java/algorithms/01-algorithmic-thinking-complexity/src/test/java/bg/hristomanov/education/algorithms/complexity/GrowingIntBufferTest.java) | 1024 append → capacity 1024 и 1023 копирани; 1025 → capacity 2048 и общо 2047 копирани | Покажи скока на цената на един append, total copies и средно copies/append; не бъркай amortized с worst-case. |
| [DoublyLinkedListTest](../java/algorithms/02-linear-data-structures/src/test/java/bg/hristomanov/education/algorithms/linear/DoublyLinkedListTest.java) | При известен B node в A-B-C: 0 traversal, 2 relinks; get(7) изисква traversal | Отпечатай before/after, действителни traversal/relink counters. Обясни разликата между позиция/index и налична node reference. |
| [OpenAddressingHashTableTest](../java/algorithms/03-hashing/src/test/java/bg/hristomanov/education/algorithms/hashing/OpenAddressingHashTableTest.java) | Колизии при 3 ключа с еднакъв hash; tombstone пази reachable chain; rehash не губи данни | Сравни probe strategies, покажи available metrics и capacity, обясни отрицателния EMPTY сценарий; има полезен съществуващ български коментар за tombstone. Не добавяй production instrumentation само за trace. |
| [PoolAdmissionGateTest](../database/transaction-labs/src/test/java/bg/hristomanov/education/tx/PoolAdmissionGateTest.java) | H2/Hikari pool=1: зает permit, reject преди pool wait, release и recovery | Обобщи реалните active/waiting/in-flight/rejected counters на безопасни checkpoint-и; не вкарвай print в timing-sensitive секции; H2 не доказва PostgreSQL/Oracle. |

## 2. P0 — всичките осем DSA модула (първи фокус)

| Модул | HTML концепция и интеракция | Какво трябва да се види/провери |
| --- | --- | --- |
| [01 Complexity](../java/algorithms/01-algorithmic-thinking-complexity/README.md) | Complexity explorer: n/m, log/linear/quadratic и други growth curves; sortable cheat sheet; смяна на workload/hit-miss; dynamic buffer | Big-O/Θ/Ω assumptions; operation counts vs elapsed time; графика с log scale; resize/copy и amortized cost; трите теста от извадката. |
| [02 Linear structures](../java/algorithms/02-linear-data-structures/README.md) | Array vs LinkedList vs Deque; insert/remove/get/reverse стъпково; известен node vs index; ring buffer wrap | Преместване на клетки/връзки, head/tail, traversal и relinks; DynamicArrayTest, DoublyLinkedListTest, CircularArrayDequeTest. Reverse е допълнителен учебен модел само след проверка/одобрение на scope. |
| [03 Hashing](../java/algorithms/03-hashing/README.md) | Добавяне/търсене/изтриване на colliding keys; chaining vs linear/quadratic/double hashing; load factor | Bucket/probe path, tombstone, rehash; SeparateChainingHashTableTest, OpenAddressingHashTableTest, BrokenDeletionTest; не представяй модела като HashMap internals. |
| [04 Searching & Sorting](../java/algorithms/04-searching-sorting/README.md) | Editable array; linear vs binary; sorting race стъпка по стъпка, duplicate labels, ordered/reverse/random | Comparisons, swaps, stability, sorted input precondition; SearchAlgorithmsTest, ComparisonSortingTest, LinearSortingTest. |
| [05 Trees & Heaps](../java/algorithms/05-trees-heaps/README.md) | Insert/remove/find, BST vs AVL; rotation; traversals; array-backed heap и priority queue | Ordering/height/balance, rotations и sift; BinarySearchTreeTest, AvlTreeTest, BinaryHeapTest. |
| [06 Graph fundamentals](../java/algorithms/06-graph-fundamentals/README.md) | Editable graph с adjacency matrix/list; BFS/DFS; cycle/components | Frontier queue/stack, visited set, traversal order; BreadthFirstSearchTest, DepthFirstSearchTest, GraphRepresentationTest. |
| [07 Graph algorithms](../java/algorithms/07-graph-algorithms/README.md) | Weighted graph; Dijkstra vs Bellman-Ford, MST/Kruskal/Union-Find; Johnson като отделно deep dive при нужда | Relaxation, distances/parents, negative edge/cycle handling, disjoint sets; ShortestPathAlgorithmsTest, UnionFindAndKruskalTest, JohnsonAllPairsShortestPathsTest. |
| [08 Problem solving](../java/algorithms/08-algorithmic-problem-solving/README.md) | Sliding window/two pointers, prefix sum, backtracking tree, DP table (coin change/LCS/knapsack-like по наличните примери) | State/transition, invariant, reused subproblem и reconstructed result; ProblemSolvingPatternsTest, DynamicProgrammingFundamentalsTest, ClassicDynamicProgrammingTest, AdvancedDynamicProgrammingTest. |

Първи кандидат за реализация: 01 Complexity + 02 Linear structures с кратък test output и две самостоятелни учебни HTML страници. След обратна връзка за полезността преминаваме към 03–08, не строим learning platform. Сложността на следващите теми определя дали се разделят на няколко малки визуализации.

## 3. P1 — пряко приложими за Java backend Mid+/Senior

| Съществуващ модул/група | Интерактивен модел | Test/report focus |
| --- | --- | --- |
| [Transactions](../database/transaction-labs/README.md) / [Unit of Work](../persistence/repository-unit-of-work/README.md) | Две транзакции с timeline; isolation, locks, lost update, rollback, propagation, persistence context | Реални checkpoints, read/write/commit/rollback; H2/PG/Oracle evidence отделно |
| [SQL labs](../database/sql-labs/README.md) | JOIN/NULL, indexes, composite keys, pagination, window/recursive SQL върху малки fixtures | Редове преди/след, generated SQL и plans само при реално събрани; различия по engine |
| [Hibernate performance](../persistence/hibernate-performance/README.md) / [JPA performance](../persistence/jpa-performance/README.md) | N+1, JOIN/DTO fetch, batch, L1/L2 cache, dirty checking, keyset vs offset | SQL statement count, fetched rows, flush, cache counters; не прогнозирай latency от fixture |
| [QueryDSL/Specification](../persistence/specification-querydsl/README.md) | Filter builder, predicate tree, Page vs Slice | Generated query shape, result IDs, COUNT и bind variables |
| [Loom](../java/concurrency/project-loom/README.md) / [Loom vs Reactive](../spring/concurrency/loom-vs-reactive/README.md) | Task/thread timeline, virtual vs platform threads, cancellation, bounded resources | Latches/state, cancellation и pool limits, не wall-clock race |
| [Spring Boot 4](../spring/boot4/README.md) / [Quarkus internals](../spring/framework-internals/quarkus-build-time/README.md) | Bean lifecycle, request/proxy/transaction boundary, retry/admission; build vs runtime lifecycle | Actual event order and versions, invalid config, proxy bypass |
| [Caching strategies](../spring/caching/caching-strategies/README.md) / [Redis eviction](../spring/caching/redis-eviction/README.md) / [Distributed caching](../spring/caching/distributed-caching/README.md) | Key/TTL timeline, hit/miss, capacity, LRU/LFU, stale L1/invalidations | DB calls, eviction counters, deterministic clock, stale reads |
| [Idempotency](../spring/reliability/idempotency/README.md) / [Fault tolerance](../spring/reliability/fault-tolerance/README.md) | Duplicate request, timeout/retry, circuit states, bulkhead and backpressure, inject failures | Side-effect count, retry attempts, permit release and state transitions |
| [Integration patterns](../spring/messaging/integration-patterns/README.md) / [Consistency](../spring/messaging/integration-patterns/consistency/README.md) | REST vs event topology, noisy neighbor fairness, version rollout, consumer lag | Delivery/duplicate/capacity state, contracts and negative cases |
| [Outbox/Inbox](../spring/messaging/outbox-inbox/README.md) / [Saga](../spring/messaging/saga/README.md) | State machine: commit, publish, crash, duplicate delivery, retry and compensation | Atomicity boundary, durable status, count and replay invariants |
| [CQRS](../spring/architecture/cqrs/README.md) / [Event sourcing](../spring/architecture/event-sourcing/README.md) / [Domain events](../spring/events/domain-events/README.md) | Write vs read model, delay, event stream, snapshots/replay, transaction phases | State before/after projection, version, event count |
| [Strategic DDD](../spring/architecture/strategic-ddd/README.md) / [Design debt](../spring/architecture/strategic-ddd/design-debt/README.md) / [Hexagonal](../spring/architecture/hexagonal-architecture/README.md) | Dependency/context map with selectable relationship, invalid boundary, ACL, modular monolith | ArchUnit/Modulith violation examples, ownership and couplings |
| [Design patterns atlas](../design-patterns/README.md) | Pattern comparison playground by business case (Strategy/State/Observer/Decorator/etc.); visible object calls and alternatives | Behavior/extension invariants, not LOC-only; link existing mastery-lab |
| [Bootiful Security](../spring/security/bootiful-security/README.md) / [Threat modeling](../spring/security/threat-modeling/README.md) | AuthN/AuthZ, synthetic OAuth/OIDC/BFF flow, object-level access matrix, trust boundaries | Positive + forbidden paths and authorization decisions; fictional data, local-only |
| [Testcontainers](../spring/testing/testcontainers/README.md) / [AI-assisted testing](../spring/testing/ai-assisted-testing/README.md) | Test pyramid/slices, context cache decision, mutation oracle, startup resource diagram | Context reuse/mutation evidence, not fake CI timings |
| [System design](../system-design/README.md) / [capacity lab](../system-design/capacity-lab/README.md) / [Cloud architecture](../system-design/cloud-architecture/README.md) | Calculator for RPS, capacity, Little's Law, SLO/error budget, outage and recovery | Units, assumptions, admission, SLO and cost model, no real capacity guarantee |
| [Kubernetes](../infrastructure/kubernetes/README.md) / [OTel](../spring/observability/otel-agent-demo/README.md) | Pod rolling update, readiness/liveness/startup probes, trace/span timeline | Lifecycle events, readiness vs liveness, real trace fixture distinct from illustration |

## 4. P2 — разширяване при нужда

| Тематична група | Подход |
| --- | --- |
| [JFR](../java/jvm/jfr-troubleshooting/README.md) / [JVM performance](../java/jvm/performance-evolution/README.md) / [Native image](../java/jvm/graalvm-native-image/README.md) | Allocation/stack/heap/GC and profiling event viewer; actual recorded JFR/benchmark evidence separate from model |
| [Method handles](../java/jvm/method-handles/README.md), [JPMS](../java/jvm/jpms-encapsulation/README.md), [FFM](../java/jvm/native-interoperability/README.md), [Vector API](../java/jvm/vector-api/README.md), [agent instrumentation](../java/jvm/java-agent-instrumentation/README.md) | Selected interactive call/type/lifetime/SIMD lane diagrams; prefer runnable lab where actual JDK behavior matters |
| [Data-oriented programming](../java/language/data-oriented-programming/README.md), [Sequenced collections](../java/collections/sequenced-collections/README.md), [Gatherers](../java/streams/stream-gatherers/README.md) | Record invariants, explicit order/view/state, stream pipeline visualizer |
| [Constraint solving](../java/optimization/constraint-solving/README.md) | Editable assignments, hard/medium/soft score and pinned decisions; small independent oracle |
| [Maven reproducibility](../java/build/reproducible-maven/README.md) | Build DAG and cache/artifact provenance; real hashes from lab, model workflow only |
| [DuckDB](../persistence/analytical-sql-duckdb/README.md) | OLTP/OLAP, column/row projection, partition/row-group pruning using synthetic dataset |
| [Post-quantum](../spring/security/post-quantum-cryptography/README.md) / [FHE](../spring/security/privacy-preserving-computation/README.md) | High-level crypto data flow and decision matrix; no toy crypto presented as real security |
| [AI retrieval/vector](../ai/retrieval/vector-search/README.md) / [vector internals](../ai/retrieval/vector-internals/README.md) / [natural language query](../ai/retrieval/natural-language-query/README.md) / [semantic caching](../spring/ai/semantic-caching/README.md) | 2D embedding similarity, k/threshold ranking, filter and cache hit/miss, synthetic vectors; do not imply real embedding quality |
| [AI evaluation](../ai/evaluation/README.md) / [skills-MCP evaluation](../ai/evaluation/skills-mcp/README.md) / [probabilistic security](../ai/evaluation/probabilistic-security/README.md) | Confusion matrix, threshold, per-case failures, deterministic fixtures vs stochastic runs |
| [Agentic systems](../ai/agentic-systems/README.md), [Spring harness](../ai/agentic-systems/spring-harness/README.md), [LangChain4j runtime](../ai/agentic-systems/langchain4j-runtime/README.md), [Governed workflows](../ai/agentic-systems/governed-workflows/README.md) | Simulated tool/approval/state machine, tool errors, durable state, retry; fixture-based local model, no live paid inference |
| [Clean architecture](../ai/agentic-systems/clean-architecture/README.md), [First principles](../ai/agentic-systems/first-principles/README.md), [pattern extensions](../ai/agentic-systems/design-patterns-extension/README.md), [production infrastructure](../ai/agentic-systems/production-infrastructure/README.md) | Compare agent architecture paths, isolation and authorization; reuse general boundary diagrams rather than duplicate |
| [AI security](../ai/security/README.md) / [Sandbox](../ai/security/sandbox/README.md) | Trust flow, consent and allowed/denied operations with benign synthetic inputs; no real system exploit or fake isolation proof |
| [AI-assisted development](../ai/agentic-development/README.md), [Fleet](../ai/agentic-development/fleet/README.md), [Build-the-builder](../ai/agentic-development/build-the-builder/README.md), [Coding harness](../ai/agentic-development/coding-harness/README.md), [Regulated harness](../ai/agentic-development/regulated-harness/README.md) | Task DAG, approval/reviewer role, context flow, test gates and independent evidence; inspect existing panel before new HTML |
| [Agent control theory](../ai/agentic-development/agent-control-theory/README.md), [Architecture observability](../ai/agentic-development/architecture-observability/README.md), [Living architecture](../ai/agentic-development/living-architecture/README.md), [Spec-driven development](../ai/agentic-development/spec-driven-development/README.md), [Quality gates](../ai/agentic-development/quality-gates/README.md), [Extreme programming](../ai/agentic-development/extreme-programming/README.md) | Decision/feedback trace, drift, oracle, controlled negative cases and ownership; static diagrams sufficient for many chapters |
| [AI decision engineering](../ai/decision-engineering/README.md) / [Scale](../ai/decision-engineering/scale/README.md) | Decision trade-off calculator only with visible assumptions; avoid fictional ROI/quality claims |
| [Documentation engineering](documentation-engineering/README.md), [CRA](security/cra/README.md), [Case studies](case-studies/README.md) | Mostly existing Markdown, Mermaid, decision checklists; HTML only for a clear scenario (e.g. failure timeline or decision matrix). |
| JVM feature watch / [JDK upgrade tooling](../java/jvm/jdk-upgrade-tooling/README.md), [JDK27 lazy constants](../java/experiments/jdk27-lazy-constants/README.md), [JDK28 simple JSON](../java/experiments/jdk28-simple-json/README.md), [final field integrity](../java/jvm/final-field-integrity/README.md) | Prioritize version-specific tests and concise output over generic HTML. Distinguish proposal/EA/stable. |

## 5. План на малки PR-и

1. **Pilot P0-A (за отделно одобрение):** Complexity (01) — три потвърдени теста; self-contained complexity explorer с growth chart, validation work и buffer resize. README links, deterministic cases, браузърна проверка; същите Java assertions.
2. **Pilot P0-B:** Linear structures (02) — известен node срещу index, shifting vs relink, ring deque; отделна HTML страница; оценка на phone/desktop readability. Не обещаваме hardware performance без benchmark.
3. **P0-C:** Hashing/Search/Sort (03–04), после Trees/Graphs/Problem solving (05–08), на малки PR-и по концепция; reuse style и model logic само когато не въвежда platform dependency.
4. **P1:** transaction timeline + Hikari, Hibernate N+1, Loom resource limits, caching/fault tolerance; после messaging/security/system design и архитектурите според учебния и работния контекст. Събирай действително наблюдавани test отчети.
5. **P2:** избрани advanced/AI теми при реална учебна потребност; review преди всяко разширяване.

Критерии за успех: може да се предвиди резултат, да се промени една входна величина, да се види причината за промяна, да се възпроизведе Java proof и да се обясни trade-off без подсказка. Не записваме учебен прогрес чрез броя HTML файлове. Не определяме срок за масово обновяване на 474 файла, защото нуждата и effort са различни.

**Извън обхвата на този PR:** промяна на Java тестове/код, нови HTML страници, dependency/platform changes, прогрес, аудио, live AI, merge на PR #230. Няма изпълнени Maven/browser тестове при тази документационна инвентаризация.
