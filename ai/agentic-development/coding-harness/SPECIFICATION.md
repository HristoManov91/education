# Independent contracts — CAH

Approved synthetic teaching case: reusable Java library owns a one-copy-per-book loan state; a thin demo consumes it. No actual user, external system or financial/production effect. Domain owner defines the following independently of implementation; probes are protected. Source of initial borrowing example: lecture 19:40–23:33. Unknown book, invalid member, independent instances and artifact checks are our extensions.

| ID | Independent required property |
| --- | --- |
| C01 | Scaffold produces exact library and demo source layout; immutable enum/API fixture. |
| C02 | Only LoanService and LibraryEndpoint source replacements admitted; test/policy/unknown/traversal paths rejected before write. |
| C03 | Java25 production compilation and separate library/demo JARs, independent probe compilation; compile failure skips all later stages. |
| C04 | Three focused sensors use the same snapshot with separate reports, collect ALL failures, full suite only when all pass. |
| C05 | Available known book + valid member → BORROWED and current borrower set. |
| C06 | Already borrowed copy → UNAVAILABLE, original borrower unchanged; different books have independent state. |
| C07 | Unknown book or blank/null member produces explicit refusal and no loan. Independent instances have independent state. |
| C08 | Real ArchUnit domain bytecode cannot depend on java.sql, javax.sql, demo or infrastructure; compiling negative control must fail. |
| C09 | Full required exact inventory (11 named tests) must start and finish with no skipped/aborted/container failures and consistent exit status. Weak oracle excluded. |
| C10 | Missing/invalid receipt or execution error is not PASS; full suite failure skips acceptance. Raw logs preserved. |
| C11 | Independent component audit checks actual JAR contents and two demo bytecode call sites; a reference alone is insufficient. |
| C12 | Controlled no-op library replacement preserves API, actual loading path verified, demo.jar unchanged; exactly two expected named assertion failures establish observed dependence. Other failure kinds do not count. |
| C13 | Dead-library and decorative-call controls pass full behavior tests but fail acceptance; decorative must pass call-site audit and fail ablation. Both acceptance signals collected. |
| C14 | Weak assertion-free oracle passes overwrite mutation; independent strong behavior probe fails named invariant. |
| C15 | Initial attempt + at most one repair; failures consume attempt; protected violation or ERROR stops; third proposal not executed. |
| C16 | Fresh repair context has task, snapshot/spec/guide hashes, failed properties, bounded diagnostics, reproduction and allowed scope; no previous chat or model claim. Entire gate sequence reruns. |
| C17 | Trusted fixture/probes/runner/spec/guide/POM and candidate hashes checked; successful result READY_FOR_HUMAN_REVIEW only, humanAccepted=false. |
| C18 | Source-vs-extension and runtime-vs-manual distinction; no inference/benchmark/compliance claim, no DB/concurrency/sandbox/distributed guarantee. |

Trust model: fixed synthetic scripted proposals, trusted sequential runner, ordinary trusted Maven dependencies and JDK. Code executed in temporary workspace but same OS identity; no defense against hostile Java, runner administrator, altered CI policy or tampered toolchain. Candidate proposals are complete replacement variants relative to baseline, not actual LLM-generated repairs. Full suite finite, no latency/cost/model-quality claim. Actual durable Git authorization and attempt ledger remain in RHE; Spring/PG concurrency and Oracle manual controls remain in SDD/RHE/outbox-inbox. No auto release.
