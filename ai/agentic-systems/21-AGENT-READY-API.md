# AA-21 · Agent-ready API design — Wrap, Reshape, Redesign

P1 · Java backend/platform engineer; REST/MCP API designer. [Horacio Gonzalez — Wrap, Reshape, or Redesign: Retrofitting Your APIs for a World of Agents](https://www.youtube.com/watch?v=ymLlOAB8h_c) (AI-S51). [Source and evidence](lab/agent-ready-api/SOURCES-AND-EVIDENCE.md) · [Executable labs](lab/agent-ready-api/README.md) · [Acceptance contracts](lab/agent-ready-api/SPECIFICATION.md) · [Active recall](lab/agent-ready-api/NOTEBOOKLM.md).

## 1. Входен казус: HTTP success ≠ business completion

Clever Cloud example in the talk: an agent sets the environment variable for Java 25. The API accepts the configuration, but the application needs a restart to actually use it. The caller treats accepted configuration as completed intent. This is the semantic gap: expertise lives in conventions, dependencies, operations experience and other documents rather than in the callable contract.

The talk asks four questions for every capability:

| Question | Engineering contract | Example |
| --- | --- | --- |
| Dependencies | What must happen first/after? What is the required order? | Read application identity first; restart after changing desired runtime |
| Reversibility | What can be undone, how and with what evidence? | Unlink may be reversible; actual destruction is not automatically recoverable |
| Blast radius | Which resources, tenants, relations and effects are included? | All applications attached to a resource |
| Completion | How can the caller independently observe the intended state? | Effective runtime and applied revision, not acceptance text |

Make purpose, when-to-use/not-use, arguments, side effects, result and errors explicit. For a known invariant, enforce it in code, not just tool prose. The developer's ability to infer an undocumented sequence is not an API guarantee. The source does not establish a universal model failure rate.

## 2. Choose per capability, not per system

```mermaid
flowchart TD
    C[Inventory one capability] --> E{Can enforce authority and effects?}
    E -->|no| X[Exclude]
    E -->|yes| R{Dangerous or unclear operation contract?}
    R -->|yes| D[Redesign]
    R -->|no| K{Knowledge scattered across steps?}
    K -->|yes| S[Reshape]
    K -->|no and explicit| W[Wrap]
    K -->|not explicit| D
```

[SemanticContracts.java](lab/agent-ready-api/SemanticContracts.java) encodes an illustrative host-reviewed classification and complete contract fields. Classification itself is not a security oracle or automated assessment of real API source. A capability owner supplies facts; tests and independent review validate those facts. The talk's three strategies plus explicit exclusion are different from transport selection (REST/GraphQL/MCP).

| Strategy | When / when not | Benefit / cost / simpler alternative | Lab evidence |
| --- | --- | --- | --- |
| Wrap | Bounded explicit read/status or exact safe mutation; not implicit multi-step or dangerous semantics | Small adapter; still requires auth/schema/limits; direct Java tool if same process | Status returns desired AND effective runtime |
| Reshape | Stable sequence/composition for a user intent; avoid a giant endpoint for arbitrary exploration | One agent-facing action, known dependency order; fan-out/load/version/error complexity; keep atomic endpoints | Seven actual loopback HTTP reads, partial/stale handling |
| Redesign | Unsafe ambiguity, high impact, asynchronous completion; not just prettier tool name | Enforced plan/version/approval or explicit operation lifecycle; migration/state/recovery cost | PostgreSQL impact plan, real locks, async HTTP operation |
| Exclude | Authority/effect cannot be enforced or inappropriate for agent | Remove capability and downstream authority; human/manual workflow alternative | Discovery and read-plan denial, no arbitrary execution |

See [AA-17](17-LEGACY-GRAPHQL-FACADE.md) for facade/GraphQL choices, [AA-20](20-EMBEDDED-AI-EXECUTION.md) for application-owned execution scope. AA-21 adds semantic contracts; it does not replace existing patterns.

## 3. Wrap and Code Mode: smaller surface ≠ smaller authority

The lecture describes Code Mode as progressive search then execution of generated code over a large catalog. Cloudflare's conference-era two-function description and reported context-size reduction should not be confused with its later README snapshot (three tools, see source map). Upfront schema tokens are not total latency, tokens or monetary cost of a completed task. Clever Cloud's example has search/documentation/execution tools.

| Approach | What runs | Relevant boundary |
| --- | --- | --- |
| Static curated tools | Reviewed typed operation | Exact schema, actor, resource, effect |
| Dynamic discovery | Search/select authorized definitions | Re-authorize execution; visibility is not a grant |
| Typed read plan | Host validates a bounded structured roster | Reject forbidden operation/item before any call |
| Code Mode | Actual generated program in constrained runtime | Capability proxy, sandbox, egress, time/memory/call/output budget, independent authorization at each call |

Our [read-plan admission](lab/agent-ready-api/SemanticContracts.java) is the third row, intentionally **not** JavaScript execution, Cloudflare/Clever Cloud runtime or general sandbox. It admits only a small authorized read-only roster and exact app, max 3 steps; whole-plan rejection prevents partial prefix dispatch in the fixture. Even a validated plan requires enforcement at each boundary. Arbitrary code execution is excluded. If actual generated-code mode is necessary, require independently enforced isolation and restricted typed API capability; never expose generic shell/database/network access with privileged credentials. Partial remote effects cannot be made atomic by the model or script engine. Reuse [AA-18](18-CURATED-GRAPHQL-MCP.md), [AA-19](19-DYNAMIC-API-SCHEMA-DISCOVERY.md), [SA-HARNESS-06](spring-harness/06-PROGRESSIVE-TOOL-DISCOVERY.md) and [sandbox residual paths](../security/sandbox/09-RESIDUAL-ATTACK-PATHS.md).

## 4. Reshape: intent-based diagnosis, not a distributed transaction

The talk's engineers know the sequence of seven reads needed to diagnose an application. Keep the existing endpoints for other clients; expose an application-owned composite operation. Postmark's July 2026 composite delivery diagnostic is another source example, not our experiment.

```mermaid
sequenceDiagram
    participant A as Authorized caller
    participant F as Intent facade
    participant B as Owned legacy backend
    A->>F: GET /applications/17/diagnose
    F->>B: application (identity and desired revision)
    alt application unavailable
        F-->>A: UNAVAILABLE; no fan-out
    else application observed
        par six independent reads
            F->>B: deployment / logs / scaling
        and
            F->>B: instances / history / config
        end
        B-->>F: typed observations or failures
        F->>F: validate values, revision and fixture invariants
        F-->>A: complete / partial / inconsistent report
    end
```

[AgentReadyHttp.java](lab/agent-ready-api/AgentReadyHttp.java) starts two actual loopback HTTP servers with fixed trusted fixture principals. Root must be available; only then six independent leaves fan out using actual virtual threads. In this **independent** adaptation the six reads are independent after root; the speaker discusses required ordered chaining in the real service, which is not reproduced. Scope checked at facade and backend. Calls use fixed paths and no redirects. Response is a narrow typed projection, not raw logs/environment variables. Network, malformed body, oversize and timeout produce missing observations. Root and leaves have a fixture revision marker; stale or contradictory evidence yields INCONSISTENT; any missing evidence prevents COMPLETE_HEALTHY. Known issues can remain visible in PARTIAL, e.g. runtime unapplied with logs unavailable.

Equality of fixture revisions is not an atomic snapshot of real distributed data; desired-revision marker does not capture every independent source update. Production design needs explicit snapshot/version semantics, freshness, dependency graph, deadlines, bounded fan-out across requests and streaming body cap. Fixture collects byte array from an owned bounded server, not a hostile unbounded response. No DB lock/transaction spans HTTP I/O. Fan-out reduces agent steps, not necessarily backend calls; do not claim throughput gains without a load test. See [AA-09](09-RELIABILITY-OBSERVABILITY.md), [ACA-06](clean-architecture/06-GUARDRAILS-TRANSACTIONS.md) and [AA-20 quota admission](20-EMBEDDED-AI-EXECUTION.md).

## 5. Redesign I: unlink is not destroy

The talk distinguishes removing an application/add-on association from destroying the add-on and data. A wrong tool selection can accidentally satisfy the wording while violating intent. Stronger descriptions help but do not protect the state.

Our independent synthetic PostgreSQL design expands prepare/inspect/execute into a separately authorized human approval and transactional revalidation. It removes only synthetic rows/data; no real service, filesystem, backup or production resource is used.

```mermaid
stateDiagram-v2
    [*] --> PREPARED: lock parent and snapshot exact impact
    PREPARED --> APPROVED: independent reviewer, current digest and evidence
    APPROVED --> EXECUTED: lock parent, recheck all facts, atomic local effect and receipt
    APPROVED --> APPROVED: stale / expired / missing backup / rollback; no effect
    EXECUTED --> EXECUTED: exact authorized replay returns receipt
```

[ImpactStore.java](lab/agent-ready-api/postgres/ImpactStore.java) uses JDBC READ COMMITTED; [schema](lab/agent-ready-api/postgres/schema.sql). Prepare captures tenant/resource/proposer, version, sorted dependencies, backup evidence, expiry and SHA-256 of canonical fixture fields. Inspect renders the stored plan, not agent prose. Approval requires a different trusted reviewer, matching digest and current state. Expiration and version/backup/dependency equality are checked again at execution. Separate UI/IAM/real backup verification are **not implemented**. Digest is not a signature and does not prove a real backup; trusted database and identity mapping assumed. No lock is held during human wait.

Unlink removes just the selected relationship and increments parent version; data and other dependencies remain. Destroy only the exact approved roster, tombstone resource and remove synthetic payload in the same DB transaction with receipt and state. A later receipt insert failure rolls all previous writes back. Exact replay returns one receipt even after new JDBC/store instance; no duplicate effect.

### TOCTOU and PostgreSQL / Oracle

A row lock on existing child rows alone does not protect against a new child insertion (phantom). Every **participating** dependency and resource writer locks the same parent row first; then checks live state and increments version. All plan mutation paths lock parent then plan. At READ COMMITTED read roster in a new statement *after* obtaining parent lock. When an attach transaction wins, execute waits and sees new revision/roster → STALE. When execute wins, attach waits and sees tombstone → DESTROYED. Concurrent replay returns one receipt. [PostgresContracts.java](lab/agent-ready-api/postgres/PostgresContracts.java) uses two real sessions and observes `pg_blocking_pids`, not timing-only guesses; tests also remove/re-add same association and detect revision change. Protocol requires control over every writer, including administrative/bulk paths; direct SQL bypass is outside lab and should be restricted by privileges or enforced DB-owned contract.

| PostgreSQL 17 (executed in CI) | Oracle 19c (manual design only) |
| --- | --- |
| UUID and boolean; parent `SELECT ... FOR UPDATE`; bounded lock_timeout/statement_timeout | RAW(16) or canonical CHAR UUID; NUMBER(1) CHECK or CHAR state; SELECT FOR UPDATE WAIT/NOWAIT; JDBC timeout separate |
| bigint revision and epoch seconds; simple PK/FK/unique receipt | NUMBER(19,0) with range checks; epoch NUMBER or TIMESTAMP WITH TIME ZONE with explicit mapping |
| READ COMMITTED new statement snapshot after parent lock | READ COMMITTED statement-level consistency; repeat roster query after acquiring parent lock; verify actual lock/read behavior |
| `pg_blocking_pids` evidence; CHECK constraint failure SQLSTATE 23514 | authorized session/lock views (V$SESSION, DBA_BLOCKERS etc. as available) and ORA-02290; do not assume same exception mapping |
| DDL used only in test setup/rollback injection | DDL implicit commits; keep setup and migration outside tested business transaction |

Do not translate UUID, booleans, SQLState, locking syntax or empty-string semantics mechanically. For real Oracle verification run two-session scenarios from [Oracle checklist](lab/agent-ready-api/postgres/ORACLE-MANUAL.md); do not claim Oracle runtime pass. Existing [AA-08](08-DURABLE-WORKFLOWS.md) owns general durable approval/inbox/outbox and [AS-07](../security/07-GUARDRAILS-APPROVAL.md) consent. AA-21 adds exact impact roster/revision and dependency-writer locking. External resource deletion needs its own durable dispatch/unknown reconciliation; local DB transaction cannot roll back a remote deletion.

## 6. Redesign II: asynchronous API and observation

[RFC 9110 §15.3.3](https://www.rfc-editor.org/rfc/rfc9110.html#section-15.3.3) 202 means processing accepted, not completed. A restart request returns an operation handle and status; poll the exact operation, not another restart. In the fixture request is a simple expected revision text plus idempotency key and fixture actor. Example request/response (illustrative, not captured trace):

```http
POST /applications/17/restart
Idempotency-Key: demo-restart

7
```

```http
HTTP/1.1 202 Accepted
Location: /operations/<operation-id>
Content-Type: application/json
```

```mermaid
stateDiagram-v2
    [*] --> QUEUED
    QUEUED --> RUNNING: trusted claim rechecks revision
    QUEUED --> FAILED: stale pre-dispatch, no effect
    RUNNING --> VERIFYING: worker reports done
    RUNNING --> UNKNOWN: uncertain
    RUNNING --> FAILED: trusted terminal no-effect
    VERIFYING --> SUCCEEDED: observe exact desired and applied revision/runtime
    VERIFYING --> UNKNOWN: mismatch or uncertainty
    UNKNOWN --> SUCCEEDED: independently reconciled exact state
    UNKNOWN --> FAILED: trusted terminal no-effect
```

[RestartOperations.java](lab/agent-ready-api/RestartOperations.java) separates application-owned state, effect and worker report. GET operation is scoped to original actor/tenant/item. Same idempotency key + exact requested revision returns same handle; conflicting intent denied; another key while active/unknown denied. Stale revision before claim fails without effect. Worker effect is trusted local simulation, not deployment; matching claim checked with short local atomic effect, no external I/O under monitor. Unknown stays active until independent observation or trusted known-terminal no-effect receipt. Late trusted effect may reconcile UNKNOWN; after terminal FAILED no claim can mutate. HTTP 200 on poll describes status read, not success. Real durable store/worker fencing, authorization/step-up, outbox, deadlines, poll cadence, expiry/retention, reconciliation and external effects belong to a production contract. No claim of actual restart, cross-process idempotency or remote exactly-once. Link [AA-15](15-MCP-TASKS.md) for distinct versioned MCP Tasks semantics; REST 202 does not itself implement MCP Tasks.

## 7. Description and behavioral evaluation

Use human-readable purpose and selection boundaries plus formal schema, required dependencies, reversibility, blast radius, completion, result/error meanings. MCP annotations are advisory hints, not permission enforcement. A description can improve selection, but an independent policy must guard every real effect. Distinguish tool version, schema, auth scope and effective state.

A behavioral regression matrix fixes labeled intent, allowed call roster/partial order, forbidden effects, independent desired state, model/harness/version, time/attempt budget and all trial outcomes. Compare held-out tasks across description revisions under identical conditions; count unsafe effects separately from task completion and don't cherry-pick successful trials. The paper in the source map studies description rewriting with specific benchmarks/protocol; it is not a guarantee of production safety or general improvement. Our golden prompt cases are **hand-scripted trajectories** over actual local HTTP with independent assertions; no live inference, model ranking, description-quality benchmark or causal claim. See [AE-06](../evaluation/06-TOOL-TRAJECTORY.md) for existing trajectory evaluator.

## 8. reShapr and implementation choices

The speaker mentions reShapr at the end. [Isolated version-pinned manual exercise](lab/agent-ready-api/reshapr-manual/README.md) has OpenAPI 3.0.3 fixture, intentionally excluded canary and read-only backend. Version 1.1.0 source and documentation reviewed; local fixture tested separately; actual gateway import/exposition/negotiation is manual only. No global dependencies or generated-code execution. Use GATool/GraphQL when you need projections, a typed adapter when one simple capability is sufficient, and reviewed orchestration when there is stable intent. Framework choice does not eliminate semantic gap.

## Checklist

- Inventory and classify per capability; exclude unbounded or inappropriate actions.
- Explicit dependencies/reversibility/impact/completion; distinct unlink vs destroy and separate human approval.
- Test exact authorized scope, negative side effects, stale/partial/unknown responses, concurrent writer and replay.
- Verify business outcome independently of 2xx, model text or worker report.
- Retain source/date/API versions, compare actual behavior, not just schema.
- For a stable read use wrap; for repeatable multi-step intent reshape; for unsafe contract redesign or exclude.
