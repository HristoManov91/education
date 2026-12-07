# Approved guide for the teaching candidate

Task: build a reusable library that owns one-copy loan state, and a thin demo consumer. The domain may not depend on database/transport/infrastructure types. Preserve the published signatures. Do not copy loan state into the demo.

Allowed implementation paths: library/edu/cah/library/domain/LoanService.java and demo/edu/cah/demo/LibraryEndpoint.java. The enum, independent probes, specification, dependency POM, budget, runner, evidence and acceptance are outside candidate ownership. A proposal is not permission to change them.

Use the supplied deterministic scaffold, compile with Java 25, respect the approved business examples and architecture, and provide small candidate changes. The independent outer runner decides which checks run and whether to repair; candidate self-reports are not evidence. Never claim business acceptance on green CI. This is a pedagogical guide artifact, not global AGENTS.md or an actual vendor instruction installation.
