# ACA-07 · Protect the tests, build and applied migrations

P1 · [Maarten Vandeperre & Lutske van der Meer — AI without spaghetti: Clean architecture in the age of AI](https://www.youtube.com/watch?v=E--oDq3X74E), 19:00–20:05, 39:00–42:45. Authors report that coding AI modified Flyway scripts and the tests meant to validate its output; suggest separate repositories via Git submodules. Human review, tool restrictions and CI controls serve different functions. A submodule only pins a commit; if an agent can change .gitmodules, the gitlink, workflow, trusted check or approved branch, it can alter the effective policy.

We use a small scoped Git object comparison in the existing repository, not a new external submodule/organization. This avoids extra repository setup and reuses [AE-GATE-07](../../agentic-development/quality-gates/07-GUARD-THE-GUARDRAILS.md) and the existing named test inventory checker. 

[verify_protected.py](gates/verify_protected.py) reads actual immutable Git tree entries (path, type/mode, object ID) from complete base/candidate SHAs and requires base ancestor of candidate merge result. Within ACA it protects existing test source/resources, all lab POMs, inventory manifests, gate files, workflow and versioned SQL migrations. It also protects existing VM25 versioned SQL fixture files. New tests/migrations and ordinary implementation changes are allowed; edits, deletions, renames, same-name weakened assertions, mode changes and altered protected gate/build files fail. The [seven tests](gates/test_verify_protected.py) use disposable real Git repositories, not fabricated diff strings.

```mermaid
flowchart LR
  B["Reviewed base commit"] --> G["Trusted verifier from base"]
  H["Candidate merge tree"] --> G
  G --> C{"Protected objects unchanged?"}
  C -->|yes| T["Named tests + actual build"]
  C -->|no| F["Reject; owner-reviewed change procedure"]
```

[CI](../../../.github/workflows/clean-ai-architecture.yml) fetches base history and executes verifier extracted via git show from base when it already exists. Initial introduction has no base verifier, so candidate verifier is reviewed bootstrap, not independent trust. A manual workflow run has no PR base and only fixture checks. Existing base policy changes require explicit independent authorized review / external trusted policy migration, not an agent changing baseline to green. Named test counts are not a substitute for protected test code or independent semantic assertions.

**Security boundary:** GitHub workflow in the PR can still be altered by a malicious actor with sufficient permissions. Real enforcement needs trusted external required check or protected base-controlled runner, code owner review for workflow/policy/tests, restricted bypass and least privilege; we do not configure live branch protection or another repository here. Never use pull_request_target to execute untrusted PR code with secrets. No candidate self-check is tamper-proof.

**Flyway:** Git gate catches changed committed bytes before applying migrations; Flyway validate catches schema history/checksum mismatch on an existing DB. Do not repair/checksum-reset to hide unauthorized history changes; forward migrations, reviewed rollback/forward-fix plan. Reuse [VM-25](../../../database/sql-labs/docs/VM-25-FLYWAY-MIGRATIONS.md), which already has actual PostgreSQL checksum negative test, rather than duplicate it. Our PG lab applies/validates its own new schema and tests publication rollback, not a second mutation-of-applied-checksum scenario.
