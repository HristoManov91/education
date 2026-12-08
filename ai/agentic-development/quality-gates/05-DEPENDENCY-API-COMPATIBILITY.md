# AE-GATE-05 · Build, dependency and API compatibility

P1 · [Ed Burns — 10 boring reasons why Java is the best ecosystem for agentic development](https://www.youtube.com/watch?v=Qg7Uu_XBvpI), 18–24 min. Author's 2020 Java EE7 baseline was kept on its target platform by explicit Enforcer restrictions. No hallucinated dependency or unrequested migration was observed in the feature runs. Java compatibility helps but doesn't make arbitrary dependency changes safe.

## Build contract
Canonical [SEC-04 Maven supply chain](../../../java/build/reproducible-maven/SEC-04-MAVEN-SUPPLY-CHAIN.md) already includes executable Enforcer dependency controls. Reuse rather than duplicate. Pin plugin/runtime versions; verify dependencies and provenance; enforce JDK range, convergence and permitted namespaces/technology. GroupId verification reduces some squatting opportunities but does not eliminate dependency confusion, malicious legitimate publishers, new unrelated namespace or compromised repository. Don't accept invented artifact coordinates just because resolution succeeds.

[Isolated fixture POM](analyzer-lab/pom.xml) requires Java 25 and skipTests/maven.test.skip/maven.test.failure.ignore=false. [Runner](analyzer-lab/verify_gates.py) tests each property with named failure. An Enforcer rule cannot prevent its own disabling; protect configuration and invocation externally. No changes to production dependencies or real CI ownership.

## API compatibility proof
Java source vs binary vs behavioral compatibility are different. Our runner builds three versions of DeadlineApi and one caller against v1:
| Candidate | Old compiled caller | Recompile caller |
| --- | --- | --- |
| Keep deadline() and add extra() | works (prints v2) | compatible for this caller |
| Rename deadline() to arrivalDeadline() | NoSuchMethodError | cannot find symbol |

Keeping signature while returning a different business value is binary-compatible but may be behaviorally breaking. Use an approved API/JSON/DB migration contract and independent consumers. javap/JLS/JVM linkage evidence is narrow; [japicmp](https://siom79.github.io/japicmp/MavenPlugin.html) and [Revapi](https://revapi.org/) compare broader released API surfaces, but are **not executed in this lab**. JDK release, Jakarta namespace, Spring BOM, framework/plugin behavior and runtime image are version-specific. Do not silently upgrade on unrelated task.

## Decision contract
Кога: library/public API, legacy platform migration risk, agent suggesting dependency/framework changes. Кога НЕ: don't ban approved modernization forever. Gain: fewer unplanned compatibility breaks; cost: maintenance of rules and intentional migration exceptions. Alternative: small explicitly approved version change plus contract tests. Proof: real Java linkage/recompile negative + existing SEC evidence, not comprehensive binary/API compatibility.

[JLS 25 binary compatibility](https://docs.oracle.com/javase/specs/jls/se25/html/jls-13.html); [Maven Enforcer](https://maven.apache.org/enforcer/enforcer-rules/requireProperty.html); [Maven Central namespace](https://central.sonatype.org/register/namespace/).
[AI-DE-08](../../decision-engineering/08-AI-MIGRATION-ENGINEERING.md) extends API compatibility to a real Maven artifact graph: legacy javax EntityManager consumer compiles against the old JPA library and fails against the migrated one. Versioned artifacts coexist; matching coordinates alone do not prove compatible types. The broader linkage proof above remains canonical.

