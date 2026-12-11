# AA-20 — Enterprise embedded AI и token-aware execution

> AI-S50 · Trisha Gee, Andrey Santrosyan · [Why Java Is Perfect for AI Just Not the AI You’re Thinking Of](https://www.youtube.com/watch?v=hHu3rLsbYog)

## Цел

Да интегрираме недетерминистична интерпретация в съществуващ Java backend, без да прехвърляме бизнес правилата, правата, транзакциите и управлението на ресурсите към модела. Лекцията е източник на архитектурните принципи; изпълнимата лаборатория е наша независима реализация, не кодът от демонстрацията.

- [Лаборатория (Java 25)](lab/embedded-ai/README.md)
- [Източник, времеви ориентири и граници на доказателствата](lab/embedded-ai/SOURCE.md)
- [Acceptance contracts](lab/embedded-ai/SPEC.md) · [Active recall](lab/embedded-ai/RECALL.md)
- [Изолиран Nucleo 0.1.1 smoke test](lab/embedded-ai/nucleo-smoke/README.md)

## 1. Кой извиква кого?

Interactive assistant предлага действия в диалог; enterprise workflow има конкретен trigger, state, deadline, actor, business invariant и определен owner. Java orchestration определя кога и какво може да се извика. Remote model е зависимост, не owner на бизнес процеса.

```mermaid
flowchart TD
    A[Trusted request and exact item] --> B[Deterministic parser]
    B -->|Known valid| V[Independent verification]
    B -->|Known invalid| R[Reject or review]
    B -->|Unknown format| E[Approved model route]
    E --> G[Atomic resource admission]
    G -->|Reserved| M[Read-only model proposal]
    G -->|Denied| R
    M -->|Known response| V
    M -->|Unknown termination| H[Hold and reconcile]
    V -->|Verified and current| P[Explicit application publication]
    V -->|Mismatch or stale scope| R
```

Не всички стъпки трябва да са агенти. При known invalid input AI не е escape hatch от валидирането. При непознат формат моделът предлага интерпретация; ако няма независим source oracle, резултатът остава за review. Ако детерминистичният parser е достатъчен, той е по-евтин и проверим. Вж. [AA-02](02-WORKFLOW-PATTERNS.md), [Clean Architecture](clean-architecture/04-AI-PORTS-ADAPTERS.md).

## 2. Proposal, verified fact, effect

Три различни типа/етапа: model proposal (недоверено), verified fact (проверен source, exact scope и version), committed effect (application-controlled). Примерът с фактура за 1870 EUR от лекцията илюстрира разликата между извлечена стойност и реално одобрен разход. Типизиран JSON не доказва истинност. Дори коректната стойност не доказва право, одобрение или завършена транзакция.

В лабораторията model port е read-only. Verified типът не може да бъде конструиран от външния model caller. Publish проверява scope, reference и current version отново; повторна публикация няма втори локален effect. Не държим транзакция или DB connection през remote inference. Вж. [secure extraction](../security/15-SECURE-EXTRACTION.md), [transaction boundaries](clean-architecture/06-GUARDRAILS-TRANSACTIONS.md).

## 3. Authorization ≠ execution scope

Actor има общо право за записи 17 и 23. Run-ът обаче обработва само запис 17. Искане за 23 е забранено дори при валидно общо право.

Scope се издава от доверения application host и се свързва с actor, tenant, run и item. Не приемаме scope, tenant или actor от model output за достоверни. Child scope получава изрична ограничена capability; revoke прекратява бъдещото използване, но не връща вече прочетени данни или автоматично отменя издадени независими child grants. Scope identity и artifact grant се проверяват при действието, не само при първоначалното планиране. Вж. [AS-05](../security/05-TOOL-AUTHORIZATION.md).

Java 25 ScopedValue е lexical context, не authorization. Самостоятелно създаден virtual thread не наследява автоматично binding-а. Не пренасяме доверие чрез ThreadLocal/ScopedValue; изричната capability остава нужна. [Project Loom](../../java/concurrency/project-loom/README.md). Virtual threads са final от Java 21 (JEP 444); Scoped Values — final в Java 25 (JEP 506); Structured Concurrency е preview в Java 25 (JEP 505), не е нужна в този lab.

## 4. Agentic Telephone Game → immutable artifact handoff

Вместо всеки агент да преразказва предходния резултат, host съхранява immutable source bytes/text и предава reference: opaque ID, version, digest. Consumer зарежда точния артефакт след проверка на scope/grant/version/digest. Digest открива промяна спрямо доверения reference; не е подпис или доказателство за origin сам по себе си. Нова версия прави старите refs и unconsumed verified results stale. Не подаваме общ DB/API access на агент. В production трябва ACL, persistence, lifecycle, retention, tenant isolation и provenance.

## 5. RPM/TPM/concurrency admission — connection pool analogy

Това са различни ресурси, не една обща квота.

| Resource | Защо | Как се отчита |
| --- | --- | --- |
| Requests per minute | Provider request rate | Request slot, запазен преди изпращане |
| Tokens per minute | Provider token rate | Прогнозна резервация; trusted actual settlement |
| In-flight requests | Локален/downstream capacity | Slot до известен terminal outcome |
| Queue | Ограничаване на backlog | Bounded FIFO, timeout, cancellation |
| Financial budget | Разход/риск | Отделен ledger и правила |

```mermaid
stateDiagram-v2
    [*] --> Queued
    Queued --> Reserved: all resources available
    Queued --> Denied: deadline / full / cancel
    Reserved --> Released: cancel before dispatch
    Reserved --> InFlight: dispatch
    InFlight --> Settled: known terminal and actual usage
    InFlight --> Unknown: caller timeout / missing evidence
    Unknown --> Settled: trusted reconciliation
```

**Lab policy:** един lock проверява и резервира RPM, estimated TPM и concurrency атомарно; queue чака без partial reservation. Не държим lock през remote I/O. Strict FIFO може да създаде head-of-line blocking; не обещава tenant fairness. Консервативният 60s accounting прозорец започва при известен terminal settlement; active/unknown reservation не изтича само защото е минала минута. Това е наша безопасна, ограничена policy, НЕ реконструкция на provider rate-limit algorithm. Overrun се отчита видимо и блокира следващо admission; не претендираме, че клиентски estimate гарантира provider quota. Реален provider може да отчита input/output/cache tokens и кратки rolling/ramp limits отделно. Използваме monotonic clock за deadline и доверено actual usage. Вж. [provider documentation](https://platform.claude.com/docs/en/api/rate-limits).

Timeout на caller не означава, че remote request е приключил. Future.cancel/interrupt е локален cooperative сигнал; ако outcome е unknown, не освобождаваме reservations на сляпо. Trusted reconciliation удостоверява terminal outcome и usage. При 429/Retry-After уважаваме cooldown, но retry е ново admission, а не безкраен цикъл. Позволен е bounded retry само за известен terminal transient read-only failure; business effect не се retry-ва като model request. Отделно: [budget enforcement](../decision-engineering/scale/05-BUDGET-ENFORCEMENT.md), [reliability](09-RELIABILITY-OBSERVABILITY.md).

## 6. Deterministic-first и model routing

Съществуващ parser първо обработва познатите формати. Невалиден познат запис се отхвърля; неизвестен може да бъде изпратен към одобрен model adapter. Quality threshold за конкретната задача е hard constraint; след това cost ranking. Лабораторията използва синтетични model catalog и actual token counts, не provider benchmark. Independent verifier сравнява source-derived field values. При неизвестна семантика е нужен review, а не измислена certainty. Вж. [model routing](../decision-engineering/scale/06-MODEL-ROUTING.md).

## 7. Production design — PostgreSQL / Oracle

Лабораторията е in-memory, single JVM; НЕ е distributed gate, durable ledger, transaction manager или production authorization. За multi-instance admission е нужна обща атомарна authority (напр. транзакционен quota ledger), fencing/versioning и durable reconciliation. Не прехвърляме System.nanoTime между process/node; durable timestamps, DB time semantics и leases трябва да имат отделен contract. Unknown не трябва да изтича без доказан terminal outcome.

При publish: transaction с optimistic version predicate, exact tenant/item scope и idempotency key; commit/outbox при external effect. PostgreSQL може да използва unique constraint + ON CONFLICT и RETURNING; Oracle — unique constraint и подходящо обработен duplicate/conditional DML (RETURNING INTO, различна dialect/driver семантика). Не приемаме MERGE за универсален concurrency-safe upsert. Lock/transaction isolation, retry и deadlock behavior се проверяват с отделни реални DB tests. За сравнение [PostgreSQL / Oracle](../../database/sql-labs/docs/VM-20-POSTGRESQL-ORACLE-COMPARISON.md). Няма ново DB изпълнение в AA-20.

## 8. Framework mapping

Nucleo Tool е typed leaf; Doer кодира application-selected steps; Thinker е model-driven компонент. Изолираната лаборатория проверява реални Tool/Doer/JobDispatcher API на pin 0.1.1, без LLM. Това не доказва Thinker behavior, provider quota, ScopeGuard или artifact-store conformance. Общият lab не зависи от Nucleo; Spring AI/LangChain4j могат да адаптират същите contracts. Вж. [Nucleo smoke](lab/embedded-ai/nucleo-smoke/README.md).

## Checklist за production review

Exact actor/tenant/run/item; model не публикува; immutable source и independent oracle; version check при effect; atomic admission на всички ресурси; bounded wait/retry; различаваме known failure от unknown; не освобождаваме unknown без reconciliation; cancellation и queue cleanup; no transaction across inference; измерваме queue wait, estimated/actual tokens, saturation, denied requests, unknown holds и reconciliation без чувствителни payloads.

## AI-S51 — Agent-ready API contracts

[AA-21](21-AGENT-READY-API.md) — Complement the application-owned model port with agent-ready backend contracts: accepted request versus verified effect, exact intent and operation handle, unknown outcome reconciliation.
