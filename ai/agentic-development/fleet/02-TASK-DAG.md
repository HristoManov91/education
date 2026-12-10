# AE-FLEET-02 · Task DAG, parallel admission and integration

Аудитория: Senior developer/orchestrator. [Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg), 22:40–24:35. DAG = directed acyclic graph (насочен ацикличен граф). Task A produces API contract, B consumes it; independent docs task C can start immediately. A green build is not dependency completion until A is integrated.

```mermaid
flowchart LR
  A[Contract] --> B[Backend adapter]
  A --> C[Frontend consumer]
  D[Independent docs] --> E[Review]
  B --> E
  C --> E
```

[TaskFleet](../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/fleet/TaskFleet.java) uses deterministic ID order, DFS validation, synchronized start, bounded active WIP and attempts. A resource key is a canonical exact ID (file or shared port/schema/build artifact); overlapping scopes wait. REVIEW holds slots and write scope until confirmed merge or known termination. Report actual writes from diff; out-of-scope isn't silently authorized. On permanent failure, dependent tasks BLOCKED, independent tasks still schedulable. No fairness, priority optimization, dynamic graph, distributed lock or real worker launcher.

<!-- education-snippet: ../../decision-engineering/lab/src/main/java/bg/hristomanov/education/ai/fleet/TaskFleet.java#fleet-admit -->
```java
public synchronized Optional<Lease> startNext() {
    List<Entry> active = entries.values().stream().filter(TaskFleet::active).toList();
    if (active.size() >= maximumActive) return Optional.empty();
    Set<String> held = new HashSet<>();
    active.forEach(e -> held.addAll(e.task.resources()));
    for (Entry entry : entries.values()) {
        if (entry.state != State.WAITING || entry.attempts >= maximumAttempts) continue;
        if (!entry.task.dependencies().stream().allMatch(id -> entry(id).state == State.MERGED)) continue;
        if (entry.task.resources().stream().anyMatch(held::contains)) continue;
        entry.state = State.RUNNING;
        entry.attempts++;
        return Optional.of(new Lease(entry.task.id(), entry.attempts));
    }
    return Optional.empty();
}
```

[12 tests](../../decision-engineering/lab/src/test/java/bg/hristomanov/education/ai/fleet/TaskFleetTest.java), [FL-01–04](SPECIFICATION.md). Base/head validation is deliberately strict in this teaching policy: when main advances, fresh candidate + revalidation before integration. Server-side merge queue/required checks and exact-head authorization remain necessary; checking then making a remote write is not atomic. A synthetic confirmed merge flag isn't proof from GitHub. Real orchestrator needs durable leases, fencing epochs, idempotency and reconciliation; do not unlock on timeout while process may write.

## Decision contract
Кога: independent tasks with explicit dependency/resource contracts. Кога НЕ: uncertain semantics or tightly coupled edits. Benefit: useful concurrency/backpressure; cost: planning, coordination, starvation risk. Simpler: serial PRs. Proof: concurrent claim + stale/retry/blocked negative tests, no live agent run. See [existing orchestration](../PLANNING-AGENTS-ORCHESTRATION.md).

## AI-S43 — extension lifecycle

[BBA-16](../build-the-builder/16.md) extends task decomposition with proposed parent/dependency graphs, total worker/depth constraints and non-escalating grants. The independent static validator does not replace TaskFleet scheduling/leases.

## AI-S48 — governed software factory

[AGW-10](../../agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) adds a real PostgreSQL17 project-row queue with SKIP LOCKED, one-held-item unique index, persistent epoch and unknown-start reconciliation. The original in-memory TaskFleet remains canonical for parallel resource scheduling; this serial project fixture does not replace it.
