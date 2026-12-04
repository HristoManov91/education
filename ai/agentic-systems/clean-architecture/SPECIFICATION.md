# ACA · Canonical contracts

Synthetic recipe catalog. Tomato pasta: ingredients pasta, tomato; directions "Boil pasta. Add tomato.". Tomato pizza: ingredients dough, tomato; directions "Bake.". Values are independent test oracles, not an actual model accuracy evaluation. Narrow catalog rule rejects exact normalized pineapple ingredient for Kind.PIZZA, not a universal food rule.

| ID | Contract |
| --- | --- |
| ACA-C01 | Separate preview and publish intents; preview depends only on extraction, no save. Publish uses reviewed domain value and catalog port; no inference. |
| ACA-C02 | Core artifact compiles without provider/framework dependencies. Domain only depends on Java and domain. Application/ports cannot depend on outside adapters. |
| ACA-C03 | Core must not use selected infrastructure JDK packages; AI/JDBC adapters independent. Actual ArchUnit and javac negative controls must catch intended faults. |
| ACA-C04 | Defensive-copy document bytes, PNG only, 1..512 KiB; actual decoder confirms format and <=2048 each dimension before model invocation. |
| ACA-C05 | Both real framework APIs receive exact media bytes/MIME; no tools registered; one call with injected fixture model for a valid extraction. |
| ACA-C06 | Response max 8192 UTF-16 chars, exactly title/kind/ingredients/directions, no duplicate keys, trailing JSON or scalar coercion. Domain constructor checks required nonblank values/lengths and policy. |
| ACA-C07 | Bad schema, refusal, provider failure, invalid domain return sanitized ExtractionFailed. No raw model response/cause exposed by these adapters. |
| ACA-C08 | Independent golden recipes match both adapters. Structurally valid wrong ingredient is rejected by behavioral test oracle, not automatically detected by domain validation. |
| ACA-C09 | Composition root rejects ambient Spring transaction before preview or publish. Scripted model call has neither actual transaction nor bound datasource resource. |
| ACA-C10 | JDBC catalog requires actual transaction/resource. Publication writes recipe and ordered ingredients in same transaction. Later constraint violation rolls back recipe and prior ingredients. |
| ACA-C11 | Flyway actual PG schema is applied and validated; preview or invalid extraction has no DB effect. Oracle differences are design guidance only. |
| ACA-C12 | Existing protected Git paths retain same object/type/mode from base; new migrations/tests allowed, normal implementation changes allowed. Altered/deleted/renamed test, edited versioned migration, altered POM/gate/workflow or changed mode is rejected. |
| ACA-C13 | Trusted base verifier after initial introduction, exact named Java suites and negative controls; external required-check trust is not established by this lab. |
| ACA-C14 | Scoped architecture task package and model-change release checklist reuse existing eval, authorization and budget contracts. No live agent execution or deployment. |

[Evidence suites](README.md) · [Source boundaries](SOURCES-AND-EVIDENCE.md). No automatic publication by AI. Explicit reviewed publish is a trusted caller assumption; actual authentication, consent binding, durable approval, retry/idempotency and egress authorization are external responsibilities. Model behavior tests are scripted; do not infer real recognition, security against all prompt injection, or cost reduction.
