# AA-15 · MCP Tasks — asynchronous execution and persistent status

P1 · **NEW TOOLS-MCP-TASKS**. AI-S34 ~37:00–38:30. [Tasks extension, 2026-07-28](https://tasks.extensions.modelcontextprotocol.io/specification/2026-07-28/tasks). The lecture's short example is not a durable implementation. This lesson owns the dated wire lifecycle; [AA-08](08-DURABLE-WORKFLOWS.md) still owns durable business effects.

Client declares io.modelcontextprotocol/tasks in request capabilities. The server may return a normal tool result or resultType task. CreateTaskResult directly includes taskId, status, createdAt, lastUpdatedAt, ttlMs and optional pollIntervalMs; it is not a nested task envelope. In the 2026 revision, tasks/get returns resultType complete plus the detailed task fields directly. tasks/update responds with an acknowledgement for keyed inputResponses; tasks/cancel acknowledges cancellation intent. Neither acknowledgement alone proves the eventual state. No tasks/list method in this revision. Honor polling interval, backoff and TTL; persist the task handle in the client if recovery matters.

```mermaid
stateDiagram-v2
    [*] --> working
    working --> input_required
    input_required --> working: input supplied
    working --> completed
    input_required --> completed
    working --> failed
    working --> cancelled
    input_required --> cancelled
```

Completed includes a tool result with isError true; failed means JSON-RPC execution error with details, not any rejected business request. Cancellation is cooperative; the operation may complete before cancellation takes effect. A durable handle is not proof of exactly-once execution. Use authenticated actor + task ownership on every request; bind operation dedup to intent. Serialize status changes; enforce terminal states and track effects separately. External effects need idempotent provider/relay and reconciliation. Distinguish progress subscription from persistence.

**Lab:** [extensions_lab.py](lab/modern-mcp/extensions_lab.py) deliberately implements a limited Tasks subset over actual HTTP with PostgreSQL transactions and row locks. [Tests](lab/modern-mcp/test_extensions.py) verify repeated creation, independent endpoint reopen, owner isolation, input_required→completed, error result vs failed, cancellation race and missing capability. It uses a test-controlled worker, no external side effect, scheduler, task notifications, TTL cleanup or official Tasks SDK. SDK 2.2.0 does not implement this extension in the tested Java path.

**Database notes:** PostgreSQL uses uuid, timestamptz, jsonb, ON CONFLICT and SELECT FOR UPDATE. Oracle19c equivalents are explicit RAW(16) or CHAR(36), TIMESTAMP WITH TIME ZONE, CLOB with IS JSON and unique constraint + carefully handled insert collision; newer Oracle versions have native JSON. Lock/transaction behavior must be independently tested on Oracle. No Oracle runtime in this fixture. Do not port PostgreSQL syntax unchanged.

## AI-S51 — Agent-ready API contracts

[AA-21](21-AGENT-READY-API.md) — REST 202 and operation polling require independent observed business completion. The HTTP fixture is distinct from this versioned MCP Tasks protocol and has no durable restart claim.
