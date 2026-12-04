# SA-HARNESS · Canonical contracts

The synthetic fixture P1 costs EUR 149 / 14900 cents. No model is an authority for price, identity, approvals or allowed tools. Each test has a deterministic fixture, actual library boundary where indicated, independent assertion and negative control where relevant.

| Contract | Expected behavior | Proof |
| --- | --- | --- |
| H-00 version resolution | Old executable Spring AI artifacts resolve 2.0.3; new modules 2.1.0; expected artifact required | [CI guard](audit/verify_dependencies.py) |
| H-01 schema vs business | malformed structured result retries within limit; valid shape with wrong amount is not valid business result; refusal not retried | [AdvisorLoopTest](lab/src/test/java/bg/hristomanov/education/harness/AdvisorLoopTest.java) |
| H-02 order | outer once; inner per copied chain; nested 2×3 = 6 calls | same |
| H-03 active view vs history | preserve full log, compact to last 2 turns; complete tool pair stays; recall old event | [SessionContractTest](lab/src/test/java/bg/hristomanov/education/harness/SessionContractTest.java) |
| H-04 scoped concurrency | wrong tenant/user denied; version-checked stale append fails; exact replay doesn't advance version | [PostgresSessionIT](lab/src/test/java/bg/hristomanov/education/harness/PostgresSessionIT.java) |
| H-05 RAG usefulness | reject injection and missing answer evidence; fail-closed on unavailable injection screening; refused answer not 0; rerank scored | [RagDecisionTest](lab/src/test/java/bg/hristomanov/education/harness/RagDecisionTest.java) |
| H-06 tool loop | actual callback result reaches next prompt; max calls limits repetition | [ToolLoopTest](lab/src/test/java/bg/hristomanov/education/harness/ToolLoopTest.java) |
| H-07 confirmation pause | entire pending reply pauses; no side effects; every call requires decision; denial produces response | same |
| H-08 discovery | initial toolSearchTool only; selected lookup available next; catalog scope and empty abstention | [ToolDiscoveryTest](lab/src/test/java/bg/hristomanov/education/harness/ToolDiscoveryTest.java) |
| H-09 bounded evaluator | <= max attempts, no success after budget exhausted, refusal not judged | [EvaluationAndDelegationTest](lab/src/test/java/bg/hristomanov/education/harness/EvaluationAndDelegationTest.java) |
| H-10 diagnostic metadata | augmented schema carries note; business method unaffected; note is untrusted | same |
| H-11 delegated context | child lacks parent-only marker; parent receives result and counts | same |
| H-12 skills/todo/question | only activate registered skills; invalid structured progress not emitted; answer from registered handler | [CommunityToolsTest](community-lab/src/test/java/bg/hristomanov/education/harness/community/CommunityToolsTest.java) |
| H-13 memory storage | fresh instance sees persisted fixture; other root not; traversal, ambiguous replacement, overwrite prevented | same |
| H-14 durable domain approval | persisted pending reply read after Spring restart; authenticated owner; approved effect/inbox/outbox once even on replay | [PostgresSessionIT](lab/src/test/java/bg/hristomanov/education/harness/PostgresSessionIT.java) |
| H-15 preview composition | actual ChatClientAgent uses fixture; typed graph computes 2×14900 | [AgentPreviewTest](preview-lab/src/test/java/bg/hristomanov/education/harness/preview/AgentPreviewTest.java) |

These contracts test actual Spring AI APIs using scripted models. They do not prove stochastic quality, all attack cases, or production performance. Model-driven tool decisions, evaluator acceptance, todo completion and memory notes are not evidence of authorized or committed business effects. The Oracle integration and transport/consolidation/backends listed as manual in the index require separate real tests before claiming support.
