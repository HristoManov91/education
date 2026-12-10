# Nucleo 0.1.1 — isolated real API smoke test

This is an isolated educational module, not a global dependency or a recommendation to deploy this version. Java 25; Maven dependency ai.redouble:nucleo-core:0.1.1. Source verified at [v0.1.1 commit e6fc3d0deee1ea4357c4138571a14816a8a58824](https://github.com/redouble-ai/nucleo/tree/e6fc3d0deee1ea4357c4138571a14816a8a58824). [Artifact](https://central.sonatype.com/artifact/ai.redouble/nucleo-core/0.1.1). Current docs may describe later APIs.

```bash
cd ai/agentic-systems/lab/embedded-ai/nucleo-smoke
mvn -B --no-transfer-progress clean test
```

[Three JUnit cases](src/test/java/edu/embeddedai/nucleo/NucleoSmokeTest.java):
1. A deterministic Tool runs on an actual dispatcher virtual thread, returns a typed result and preserves the workflow/user context.
2. A Doer owns two ordered typed child calls; assert lineage and step iteration, not just output.
3. Typed invalid input fails without the leaf read effect.

Dispatcher startup/shutdown is bounded; calls are time-bounded; CI checks exact test names, no failure/error/skip. No Thinker, model API, account or DB. No claim about ScopeGuard, artifact implementation, quotas, live model behavior or security conformance. The synthetic incident pair is application-owned; this is not the independent AA-20 exact-item security test. The independent [core lab](../README.md) defines those invariants.

Compare [Spring AI harness](../../../spring-harness/README.md) and [LangChain4j runtime](../../../langchain4j-runtime/README.md). Framework choice does not replace business authority and verification.
