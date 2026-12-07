# AE-FLEET-08 · Long-running agents and delivery orchestration

P1 · [Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg), 24:37–27:05, 29–36, 45–49. Author describes morning review (~09–11), parallel normal tasks (~11–17), evening deep specifications and a few larger overnight tasks. It is his schedule, not a requirement; review is bottleneck, not model speed alone. Large PR fatigue and scope creep are explicit risks. Cloud offload reduces laptop workload but adds timeout, permissions and cost; product session limits are version-specific. Do not equate autonomous session length with useful work.

## Workflow contract
1. Inspect current main/spec, split independent scopes, record base/owner/acceptance/resources. Use [task DAG](02-TASK-DAG.md) and existing [handoff](../HANDOFF-AND-RESUME.md).
2. Reserve finite WIP, build slots, memory/disk/ports, token budget. Independent short tasks during review windows; long jobs have stop condition, deadline, retry cap and durable progress. No background job without authorized runner.
3. On timeout distinguish unknown remote state from confirmed failure. Reconcile PR/head/process and charges; do not retry/clean while old worker can act. CI outages: missing check is not pass; new candidate needs fresh required checks.
4. Integration owner reviews exact diff and acceptance. Conflict resolution may produce valid text merge but wrong semantics; rerun dependent tests on current integration base. New changes invalidate review; merge only verified and authorized. No unrequested deploy.
5. Record outcome, blocked work, cost, review wait, rework and defects; cleanup only owned resources after confirmed completion. Avoid vanity PR count. See [review capacity](../../decision-engineering/scale/03-REVIEW-CAPACITY.md), [experiments](../quality-gates/08-EXPERIMENTS-EVIDENCE.md).

For persistent coordinator, PostgreSQL and Oracle can use transactional lease/unique task IDs, optimistic version and fencing; no DB transaction across network I/O; lock ordering/SQL syntax/serialization require actual engine tests. This lab is single JVM; no crash-recovery or distributed lease proof. [Budget reconciliation](../../decision-engineering/scale/05-BUDGET-ENFORCEMENT.md).

## Decision contract
Кога: multiday tasks with observable checkpoints and independent scope. Кога НЕ: uncertain policy, insufficient review capacity or unavailable authorization. Benefit: asynchronous throughput; cost: queues, rework, resource pressure. Alternative: serial task batches. Exercise: simulate timeout, stale PR and failed dependency; decide resume vs stop with evidence. Proof: scheduler tests + worksheet; no actual overnight run.

## AS-SBX-07 — Safe artifact handoff

[Factory workflow with trusted admission and receipt guards](../../security/sandbox/07-FACTORY-HANDOFF.md) composes existing scheduler contracts with runtime boundary and exact artifact identity. No second scheduler or automatic remote dispatch.

## Extreme Programming in the AI era

[XP-01–08](../extreme-programming/README.md) — independent RED/GREEN/refactor, evolutionary design, narrow Git churn, human knowledge transfer, actual semantic merge conflict and small reversible release. Existing testing, architecture and governance labs remain canonical.
