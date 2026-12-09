# AI-S44 — deterministic architecture and rule quality lab

[AOG-13](../13.md) · [AOG-14](../14.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Recall](NOTEBOOKLM.md).

Standalone Java 25/Maven lab with versioned rule library and separate consumer. ArchUnit 1.5.1, Error Prone 2.45.0, Checkstyle 9.3 (small Java syntax fixtures only), JUnit 5.11.4. No root reactor or global dependency changes. Real javac compilation of disposable variants with isolated output directories; real ArchUnit, FreezingArchRule and TextFileBasedViolationStore; custom compiler checks through CompilationTestHelper; real Checkstyle Checker/TreeWalker. Consumer resolves a locally installed JAR independently, not the rule sources.

```bash
cd ai/agentic-development/architecture-observability/drift-lab
python3 run_lab.py
```

The runner uses a disposable Maven repository for two separate invocations, installs the library locally, then runs the consumer tests and validates the exact named Surefire evidence. Maven downloads dependencies during setup. No external runtime service, model, Codex, production credentials, real Spring wiring or DB. No publication. No global installation of analyzers or rule profiles. The rules are narrow fixtures, not complete architectural, domain or compiler policies; runtime policy and independent branch protection are separate. The original source is the supplied SRT; code is an independent adaptation. CI is authoritative for execution.
