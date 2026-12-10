# Acceptance contracts — AA-20

Local independent teaching contracts, not provider compliance or formal proof. The actual named methods and executable roster are in [EmbeddedContracts.java](EmbeddedContracts.java); exact CI total: 35 (14 gate, 20 workflow, one ScopedValue). Nucleo has three separate tests.

| ID | Required behavior |
| --- | --- |
| EA-01 | Reserve RPM, estimated TPM and in-flight slot together; no partial reservation. |
| EA-02 | Concurrent contenders cannot overbook estimates. |
| EA-03 | FIFO queue is bounded; waiting holds no reserved capacity. |
| EA-04 | Deadline/cancellation of waiter removes it. |
| EA-05 | Pre-dispatch cancellation releases reservation. |
| EA-06 | Once dispatched, timeout/unknown retains reservation. |
| EA-07 | Only trusted known-terminal reconciliation settles unknown. |
| EA-08 | Known actual token usage replaces estimate; overrun is visible. |
| EA-09 | Window and cooldown use controlled monotonic time; active/unknown cannot expire by window alone. |
| EA-10 | No duplicate terminal accounting or invalid transitions. |
| EA-11 | Host-issued capability is exact actor/tenant/run/item, not merely RBAC. |
| EA-12 | Immutable artifact ref checks grant, identity, version and digest. |
| EA-13 | New source version invalidates stale handoff/verification; revoked scope cannot read. |
| EA-14 | Known valid row avoids model; known invalid never goes to model. |
| EA-15 | Route only approved model above quality threshold, then cost. |
| EA-16 | Proposal checked against independent source oracle; novel unsupported semantics review. |
| EA-17 | Known-terminal read-only transient retry is bounded and re-admitted; permanent/forbidden is not retried. |
| EA-18 | Explicit publication rechecks exact scope/current version; repeat has no second local effect. |
| EA-19 | Real timeout requests interrupt but does not manufacture remote completion. |
| EA-20 | ScopedValue lexical scope is not authorization or automatic raw-thread propagation. |

Out of scope: live provider pricing/rate algorithms, arbitrary model correctness, tenant fairness, distributed state, persistent transactions, real database effects and proof of external cancellation. Unknown reservation can remain held indefinitely until trusted terminal evidence; production needs reconciliation ownership and operational monitoring.
