# Control ownership and incident response worksheet

Use one row per mandatory control, with designated accountable human/team, independent verifier, exact revision and evidence location; do not use a shared group name as a substitute for an actual owner. The fixture uses eight control IDs; extend the roster only through a separately approved policy revision.

| Control ID | Owner category | Required independent proof | Incident owner action |
| --- | --- | --- | --- |
| model-limitations | model provider/internal model owner | dated model identity, known limitations and independent evaluation | hold affected capability, review replacement |
| tool-authorization | tool developer | actual allowed and denied operation with independent effect evidence | revoke grant, inspect action receipts |
| artifact-admission | tool developer | reviewed origin/bytes, digest and loader/runtime review | quarantine artifact, preserve evidence |
| context-scope | tool developer | denied foreign/private retrieval; separate principal/tenant test | revoke read scope, determine disclosure |
| local-runtime-isolation | platform/security | actual runtime permissions, mounts and network evidence | isolate owned worker, suspend new work |
| configuration-integrity | platform/security | exact base/head configuration and protected deployment policy | hold promotion, compare trusted snapshot |
| egress-rendering | platform/security | actual allowed/blocked receiver observations | stop affected sink, assess disclosure |
| operator-review | consuming engineer | scoped approved task, exact reviewed candidate and current mandatory evidence | stop integration, escalate |

Record independently: deployment/release digest, assessment generation, owner identity, verifier identity (not owner), incident owner, evidence receipt ID and observed outcome. UNKNOWN, NOT_RUN, missing or FAIL is a hold for a required control; do not average scores or treat a scanner clean report as proof. The Python sample is a serial, in-memory admission decision over trusted synthetic receipts; it cannot authenticate them, determine legal responsibility, verify provider reports or enforce actual runtime shutdown.

## Incident workflow

1. Stop new privileged actions at the real enforcement point; quarantine the affected artifact or session, revoke credentials as appropriate, do not presume cancellation of in-flight effects.
2. Preserve exact reviewed/candidate revisions, independently observed effect logs, timestamps, scope and configuration. Avoid copying secrets or private prompts to external analysis. Assess actual disclosures/effects rather than only the model's text.
3. Identify the failed control(s), actual owner and upstream dependency. Distinguish observed failure, hypothetical exposure and unknown evidence. Patch supported affected dependencies and rotate compromised credentials where required.
4. Re-run positive and negative controls against the corrected exact revision with independent assurance. A restored file hash alone does not close an incident. Re-authorize only the narrow required capability; old evidence or grant is not valid for the new assessment generation.
5. Follow the organization's disclosure, monitoring and incident procedures. Escalate unresolved effects; do not silently retry or claim recovery from a successful unit test.

Practice: map each of the four historical cases in [source map](SOURCES-AND-EVIDENCE.md) to affected trust boundaries, one primary control owner and separate verifying party. Identify which guarantees are actually established by the lab and which need a real deployment test.
