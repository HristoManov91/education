# AI-S44 — deterministic architecture and rule quality lab

[AOG-13](../13.md) · [AOG-14](../14.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md).

Standalone Java 25/Maven lab with versioned rule library and separate consumer. ArchUnit 1.5.1, Error Prone 2.45.0, Checkstyle 9.3 (small Java syntax fixtures only), JUnit 5.11.4. No root reactor or global dependency changes. Real javac compilation of disposable variants with isolated output directories; real ArchUnit, FreezingArchRule and TextFileBasedViolationStore; custom compiler checks through CompilationTestHelper; real Checkstyle Checker/TreeWalker. Consumer resolves a locally installed JAR independently, not the rule sources.

```bash
cd ai/agentic-development/architecture-observability/drift-lab
python3 run_lab.py
```

The runner uses a disposable Maven repository for two separate invocations, installs the library locally, then runs the consumer tests and validates the exact named Surefire evidence. Maven downloads dependencies during setup. No external runtime service, model, Codex, production credentials, real Spring wiring or DB. No publication. No global installation of analyzers or rule profiles. The rules are narrow fixtures, not complete architectural, domain or compiler policies; runtime policy and independent branch protection are separate. The original source is the supplied SRT; code is an independent adaptation. CI is authoritative for execution.

## Evidence inventory

| Contract family | Named JUnit methods |
| --- | ---: |
| Actual compiled architecture variants | 9 |
| Actual frozen baseline lifecycle and independent shrink-only policy | 5 |
| Actual compiler checks | 6 |
| Actual Checkstyle AST | 3 |
| Actual separate JAR loading | 1 |
| Total | 24 |

[Rule library](rules/src/main/java/edu/drift/rules/ArchitectureRules.java), [reviewed store](rules/src/main/java/edu/drift/rules/ReviewedViolationStore.java), [time checker](rules/src/main/java/edu/drift/rules/InjectedTime.java), [aggregate warning](rules/src/main/java/edu/drift/rules/AggregateDecision.java), [comment checker](rules/src/main/java/edu/drift/rules/ReasonCommentCheck.java). The separate consumer uses Maven resolution and verifies the rule classes originate from the installed JAR. CompilationTestHelper selects our BugCheckers directly; plugin discovery/install into arbitrary applications is manual. No additional compiler plugin or runtime modifications in existing modules.

[Runner](run_lab.py) verifies the exact receipt inventory; a named test can contain several compiled fixtures. The freeze tests use a fresh real temporary store and a separately enforced shrink-only mode, not a preapproved production debt list. The consumer's class-roster gate rejects incomplete fixture imports. The comment policy applies only to opted-in fixture source. No claim that warnings prove a missing domain method or that structural integration markers prove real DB wiring.

### ArchUnit 1.5.1 exception boundary

The initial CI compilation exposed that the text store's concrete failure classes are package-private. The policy wrapper exposes its own public BaselinePolicyException for DRIFT-F2. Tests of the actual library use RuntimeException plus the exact pinned implementation class name, documented diagnostic and unchanged filesystem state; those implementation names/messages are version-specific observations, not public API contracts. No dependency upgrade, reflective access or relaxed admission.
