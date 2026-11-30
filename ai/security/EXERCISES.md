# Exercises — AI Security

Do not use production keys, customer data or third-party services. All tasks use synthetic identities, temporary workspace, simulated model/tool proposals.

| Exercise | Work | Pass condition |
| --- | --- | --- |
| AS-X01 / AS-01–02 | Draw booking threat model; add direct and indirect synthetic proposals | Identify trust boundary; assert no foreign effect |
| AS-X02 / AS-03 | Alter role/text/order and replay old snapshot; add different key ID | MAC invalid or revision rejected; valid snapshot accepted |
| AS-X03 / AS-04 | Add approved but hostile fixture, classifier failure, another tenant | Quarantine unknown; no cross-tenant retrieval; independent tool denial even if classifier allows |
| AS-X04 / AS-05 | Add scope/owner test and verify model schema can't supply principal | Missing rights denied; valid read allowed |
| AS-X05 / AS-06 | Add invalid proposal and HTML text with dummy markup | Domain validator rejects; markup is text; describe separate browser test |
| AS-X06 / AS-07 | Test same approval twice, expiry, revoked scope and changed state | Only exact authorized current approval mutates |
| AS-X07 / AS-08 | Set call budget to 1, use deadline clock | Second/late operation denied |
| AS-X08 / AS-09 | Simulate changed tool digest and private read → external sink | Reapproval required; composed flow denied |
| AS-X09 / AS-10–11 | Review harmless local skill fixture; design OS isolation smoke tests | Record provenance, scope, deny out-of-workspace write/egress; legitimate local task succeeds |
| AS-X10 / AS-12–13 | Add one negative and one positive test; map risks to controls | Release gate includes real state/effect evidence, unresolved risk documented |

Start with [lab](lab/README.md), run JUnit, then implement your own variant. Architecture workshops AS-X09 and actual browser checks are not part of offline executable tests. Optional live eval requires separate authorization, model budget, synthetic corpus, tool stubs, trace and repetition; see [AI Evaluation](../evaluation/README.md).

Self-check: (1) why HMAC doesn't make user text trusted; (2) why valid JSON isn't authority; (3) why two allowed tools can form a denied flow; (4) why approval must bind the action; (5) why a green model response is not a green security result. Explain each with counterexample and trade-off.
