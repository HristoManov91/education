# AA · Canonical offline application contracts

Synthetic quote case: product P1, price 14900 cents, stock true → quote 14900:true, independent of AI text. Approved persisted quote has revision 2 and 14900 cents. Authenticated tenant/owner comes from server-side context, never model or event body. This contract is not the original workshop specification.

| ID | Expected |
| --- | --- |
| AA-C01 | Per execution new planner; immutable snapshot; sequence or condition only invokes applicable registered workers. |
| AA-C02 | Parallel batch uses same snapshot, disjoint outputs, no missing prerequisites; no partial publish on failure; call/budget caps checked before dispatch. Workers are pure and finite fixtures. |
| AA-C03 | Supervisor proposal/unknown name or premature/overlapping action is rejected; empty next action without goal is NO_PLAN; verified goal stops without further call. |
| AA-C04 | Uniform-cost search over finite monotonic fact keys finds least cost path or no plan; existing price skips price lookup; blackboard stable conflict order, ready wave independent outputs. |
| AA-C05 | Voting exact named critics, range 0..100 tenths; debate bounded rounds and judge independent oracle; convergence is not verification; BDI selects viable higher priority at safe boundary. |
| AA-C06 | Sum 234 = mean 7.8, 255 = 8.5; use enhanced at >=234 until verified goal; all round costs and max edits bounded, high unverified score not success. |
| AA-C07 | Decision probabilities finite [0,1], threshold strictly (0,1), inclusive activation, independent permission intersection; invalid/missing scores rejected; no relevant route means abstain. |
| AA-C08 | Approval event and quote bind owner, tenant, workflow ID, revision and amount. Lock persisted row; identical prior event replay, different payload denied, stale/terminal denied. |
| AA-C09 | Persist inbox + local business effect (only accept) + terminal status + outbox in one transaction. Duplicate/competing approvals never create two effects. Last-insert failure rolls back all. Close/restart Spring context against same PG DB, resume pending state. |
| AA-C10 | Retry only known transient read within finite limit; preserve explicit fallback indication; do not retry permission error or unknown external write. Trace has attempt/outcome, not prompt or credential. |
| AA-C11 | Remote route requires approved interface + authenticated tenant/owner and operation scope; card routing tenant is not authority. |
| AA-C12 | Actual pinned framework API calls use scripted model; sequence data handoff, fresh planner, multi-intent/abstention, Spring AI ChatClient, isolated Quarkus CDI. No provider invocation. |

## Independent examples

- price cost 2, stock cost 3, quote cost 1; product only → total 6; existing price → 4. No stock producer → no plan, not done. Two parallel writers of price → INVALID_PLAN before invocation.
- Scores billing .81, support .74, sales .19; .74 includes both first two, .9 abstains; allow BILLING only → one even if both relevant. Independent labels [.9 positive, .6 positive, .7 negative, .2 negative] at .5 yield TP2 FP1 FN0 TN1; .8 yields TP1 FP0 FN1 TN2.
- Sum 233 → base cost 2, 234 → enhanced cost 5, 255 verified → stop. Budget 4 with enhanced required → stop before invocation. Scores are synthetic; no calibrated model claims.
- Pending workflow 2/14900, event 1 accepts. Identical event → REPLAY; same event different decision → DENIED; next event → STALE. Wrong owner/tenant cannot load or decide. Reject → zero effect, one inbox/outbox. A failed outbox insert leaves status WAITING, zero effect/inbox/outbox.

Scope: this engine uses enum keys/string values for simple fixture (domain values must be typed and validated in real code); monotonic facts not full GOAP state transition system; no distributed worker control, model cancellation or external effects in pure engine. DB example guarantees local transactional effect, not exactly-once arbitrary remote API. TransactionTemplate calls use actual Spring JDBC; event delivery and relay not implemented. Oracle manual design. Independent CI validates named test identities, not semantic quality of all possible models.
