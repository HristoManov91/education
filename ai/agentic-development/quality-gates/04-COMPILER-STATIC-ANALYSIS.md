# AE-GATE-04 · Compiler and static analysis gates

P1 · [Ed Burns — 10 boring reasons why Java is the best ecosystem for agentic development](https://www.youtube.com/watch?v=Qg7Uu_XBvpI), 13–22 min. Author used stricter javac, SpotBugs with selected categories, and layering tests. Error Prone, NullAway, PMD/CPD and ArchUnit were recommendations, not all used in the original experiment. Our isolated fixture extends it.

| Tool | Layer | Positive / deliberate negative |
| --- | --- | --- |
| javac -Xlint:all -Werror | compile | strict code; deprecated Date.getYear() warning becomes failure |
| Error Prone 2.45.0 | javac plugin | clean source; DeadException |
| NullAway 0.13.0 | Error Prone plugin | configured package non-null by default; null return |
| SpotBugs Maven 4.10.5.0 | bytecode | clean compiled class; NP_ALWAYS_NULL |
| PMD Maven 3.28.0 (PMD 7.17.0) | source | explicit EmptyCatchBlock rule and empty catch |
| ArchUnit/Taikai | architecture | [existing tests with negative control](../../../spring/testing/ai-assisted-testing/06-ARCHITECTURE-TESTING-TAIKAI.md) |

## Run
```bash
python3 ai/agentic-development/quality-gates/analyzer-lab/verify_gates.py
```

[POM](analyzer-lab/pom.xml) pins versions; JDK 25, compiler 3.14.1; PMD supports Java 25 since 7.16.0. Error Prone runs with JDK21+, version-specific javac internal export/open flags scoped **only to forked compiler**, not application runtime. NullAway checks annotated packages; unannotated third-party code/model assumptions need separate verification. The lab selects only DeadException and NullAway for predictable proof, PMD exactly one rule; SpotBugs all categories, max effort/low threshold. These scopes are not exhaustive SAST or proof that arbitrary hallucinated APIs/dependencies cannot exist. Compiler can only reject unresolved symbols under the configured classpath.

[Runner](analyzer-lab/verify_gates.py) builds a clean fixture with all tools; copies fresh isolated variants, expects nonzero exit AND intended diagnostic, checks actual SpotBugs/PMD/Checkstyle/CPD XML. A network failure, unsupported toolchain or compile error is not accepted as a successful negative control. No global rollout. Verify dependencies/versions against official docs when upgrading; avoid hiding warnings or narrowing categories without recorded rationale.

## Decision contract
Кога: recurring null bugs, ignored errors, deprecated APIs or architectural drift. Кога НЕ: assume analyzer output establishes domain correctness; don't enable many untriaged legacy rules at once. Gain: earlier, repeatable feedback; cost: build time, false positives, integration with compiler versions. Alternative: scoped rule/changed-code baseline, independent test for domain behavior. Proof: clean and deliberately defective fixtures; actual status is CI evidence. See [guardrail maturity](01-GUARDRAIL-MATURITY.md) and [scope protection](07-GUARD-THE-GUARDRAILS.md).

Sources: [javac JDK25](https://docs.oracle.com/en/java/javase/25/docs/specs/man/javac.html), [Error Prone Maven](https://errorprone.info/docs/installation), [NullAway compatibility](https://github.com/uber/NullAway/wiki/Compatibility), [SpotBugs Maven](https://spotbugs.github.io/spotbugs-maven-plugin/), [PMD Java support](https://pmd.github.io/pmd/pmd_languages_java.html), [PMD Maven versions](https://maven.apache.org/plugins/maven-pmd-plugin/examples/upgrading-PMD-at-runtime.html).

## AI-S44 — deterministic architecture drift

[AOG-13](../architecture-observability/13.md) adds actual custom Error Prone checks, compiler diagnostics and exact success/error result for a scoped direct time invariant and an aggregate decision warning. These are not replacements for the existing full analyzer fixture.
