# AE-SCALE-05 · AI FinOps — atomic budget admission and reconciliation

Аудитория: backend/platform engineer. [Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU), 20–30 min; [AI-DE-07 ROI](../07-AI-FINOPS-GOVERNANCE.md) остава canonical economics overview. Тук учим executable enforcement.

## Case and attribution
Лекторът съобщава $86k за месец юни 2026 при под 300 потребители; на 18 юни общ workspace API cap блокира Claude Code users. Manual coaching на сменящи се top spenders не е достатъчно. Back Market преминава към router/harness, monthly per-user budgets, малко допълнение след justification (пример $20) и project-specific exceptions. Съобщено спестяване $171k за три месеца — author-reported, не independent audit, причинност не е доказана. Не приемаме тогавашни provider contract thresholds, pricing, median usefulness или market-share твърдения за универсални. Track total, median, tail/p95/top spenders, accepted outcomes; не оптимизирай само average.

## Bad → good
Bad: read remaining → call provider → debit; concurrent callers използват едни и същи пари. Good: approved quote → atomic reservation → dispatch claim → verified actual settlement. Unknown timeout keeps hold. Actual > cap creates visible debt, не „успех в рамките на бюджета“. [Specification SC-01–06](SPECIFICATION.md).

```mermaid
stateDiagram-v2
  [*] --> RESERVED
  RESERVED --> RELEASED: known pre-dispatch cancellation
  RESERVED --> DISPATCHED: claim once
  DISPATCHED --> DISPATCHED: unknown result; hold
  DISPATCHED --> SETTLED: verified actual cost
  RELEASED --> [*]
  SETTLED --> [*]
```

Цена в micro-USD, input/output тарифи отделно, round up на общата цена. [TokenPrice](../lab/src/main/java/bg/hristomanov/education/ai/budget/TokenPrice.java) използва BigInteger, проверява long overflow. Ledger пази едновременно user, team, project; extension за user не отменя team/project cap. Трите scope totals са views към един разход, не ги сумирай като triple invoice. [BudgetLedger](../lab/src/main/java/bg/hristomanov/education/ai/budget/BudgetLedger.java) и [12 tests](../lab/src/test/java/bg/hristomanov/education/ai/budget/BudgetLedgerTest.java).

### Проверима Java операция

Проверката на трите accounts и промяната на holds се изпълняват под един monitor, без network call. Това е single-process гаранция, не distributed lock.

<!-- education-snippet: ../lab/src/main/java/bg/hristomanov/education/ai/budget/BudgetLedger.java#reserve-budget -->
```java
public synchronized boolean reserve(String id, Subject subject, long maximumMicros) {
    requireText(id);
    BigInteger amount = nonNegative(maximumMicros);
    if (reservations.containsKey(id)) {
        throw new IllegalStateException("Reservation ID already used");
    }
    List<Account> affected = resolve(subject);
    if (affected.stream().anyMatch(a ->
            a.limit.subtract(a.spent).subtract(a.reserved).compareTo(amount) < 0)) {
        return false;
    }
    affected.forEach(a -> a.reserved = a.reserved.add(amount));
    reservations.put(id, new Reservation(subject, amount));
    return true;
}
```

### PostgreSQL / Oracle production design (concept-only)
JVM synchronized не защитава няколко instances. За persistent ledger: period + scope kind + scope id PK, reservation unique ID, grant unique ID, FK към accounts; точни integer/decimal units, transactional check+hold върху всички scope rows в deterministic order (SELECT FOR UPDATE), commit before network, durable dispatch state, reconciliation/outbox, no lock across provider I/O. Lock ordering и retries при deadlock се тестват на конкретна база. PG bigint/numeric и Oracle NUMBER(19,0) + explicit long range при Java long; PostgreSQL ON CONFLICT не е Oracle MERGE; Oracle empty string is NULL. READ COMMITTED row locking е общ принцип, exact behavior/locking/waits/DDL различни. Виж [PG/Oracle comparison](../../../database/sql-labs/docs/VM-20-POSTGRESQL-ORACLE-COMPARISON.md) и [real concurrent state transition lab](../../../spring/architecture/strategic-ddd/design-debt/04-VALID-DOMAIN-MODEL.md). **Няма DB schema/JDBC test в този модул**, и локалният ledger не е crash-safe. Real invoice, rate revision, provider cap, cache/tool/reasoning billing и currency conversion изискват отделна validation. Не твърди absolute hard spending guarantee при in-flight provider charges.

## Decision contract
Кога: concurrent usage, pooled budgets, unpredictable variable cost. Кога НЕ: тежък custom ledger за малък pilot с адекватен vendor cap, но и там провери cap semantics. Gain: pre-admission control, honest reconciliation; cost: state machine, uncertainty, stranded holds, auditing. По-просто: scoped vendor keys/budgets + alerts, ако гаранциите стигат. Proof: 12 deterministic JUnit tests, actual PG/Oracle budget ledger предстои само при нужда. Изход: резервирай преди request; account actual след verified completion.

## Източници
[Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU); [FinOps unit economics](https://www.finops.org/framework/capabilities/unit-economics/).

## AE-FLEET-06 — Cache-aware token economics

[Cache pricing and conservative reservation](../../agentic-development/fleet/06-CACHE-ECONOMICS.md) extends the same ledger and existing admission path. Estimated cache hit affects routing, not worst-case hold; actual settlement still uses verified usage.

## AI-S42 — accountable autonomy extension

[AE-SCALE-08](08-RISK-TIERED-AUTONOMY.md): tiered admission/spend escalation is an external policy, not permission to change risk or silently raise a cap. Existing atomic ledger remains canonical.

### AI-S50 — Embedded enterprise execution

[AA-20](../../agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Separate financial ledger from atomic RPM/TPM/concurrency reservation; retain unknown terminal holds until reconciliation.
