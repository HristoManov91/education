# AI-S38 · Independent acceptance contracts

| ID | Contract | Evidence |
| --- | --- | --- |
| MIN-01 | Actual loopback HTTP request carries tools and history; split SSE name/arguments assembled before dispatch | AgentTest |
| MIN-02 | Actual Bash/javac/java fixture, nonzero compile status fed back, fixed repair and independent output | AgentTest |
| MIN-03 | Final model answer alone cannot certify artifact; wrong/no build fails verifier | AgentTest |
| MIN-04 | Unknown/malformed/extra arguments rejected without execution; no raw shell or arbitrary Java on host | AgentTest, WorkspaceTest |
| MIN-05 | Correlated tool results, no reused call IDs, no partial batch execution | AgentTest |
| MIN-06 | Repeated same action and no workspace progress warns, then stops; global cap independent | AgentTest |
| MIN-07 | Actual HTTP SSE silence/heartbeat watchdog and absolute deadline; truncated tool stream fails before dispatch | AgentTest |
| MIN-08 | Process deadline, stdout/stderr and overflow, bounded environment; no containment claim | WorkspaceTest |
| MIN-09 | Compression removes only completed pairs; policy/task/ledger remain; context overrun stops | AgentTest |
| MIN-10 | Typed and single-tool catalog use same fixed scenario and outcome; serialized byte size not tokens | AgentTest |
| MIN-11 | JDK semantic resolver distinguishes homonym calls in synthetic source | WorkspaceTest |
| MIN-12 | Existing Docker isolation runner remains canonical, not SBX/microVM proof | existing runner |
| MIN-13 | Local model opt-in read-only, no paid inference, no model weights in CI | local runbook |

All fixture expectations independent of model final answer. Runtime limits and fixture path control are not security for arbitrary untrusted code. No production, Oracle, real provider performance or original Go reproduction.
