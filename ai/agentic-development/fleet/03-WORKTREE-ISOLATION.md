# AE-FLEET-03 · Git worktrees and resource isolation

P1 · [Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg), 15:20–16, 22:25, 46:40–47. Later [BootUI AGENTS.md](https://github.com/jdubois/boot-ui/blob/main/AGENTS.md) explicitly documents separate local Maven repositories and absolute paths (source snapshot checked 2026-12-04).

| Resource | Isolation policy |
| --- | --- |
| Git | branch per task, separate worktree, shared object database/refs |
| Maven | absolute per-worktree local repository; separate install artifacts with identical GAV |
| App/ports | allocate port 0 or a leased unique port, loopback only |
| Docker Compose | unique project name, labels, volumes/ports; clean only owned resources |
| PostgreSQL / Oracle | disposable DB/schema/user; per-task identity, credentials and migrations; never production |
| LSP / CPU / RAM | bound concurrent JVMs/builds; inspect process ownership before stopping |

```bash
git worktree add -b task-a ../task-a main
cd ../task-a
mvn -Dmaven.repo.local="$PWD/.m2" clean verify
```

Example commands for own disposable branch; ignore .m2, use absolute paths for children launched from other cwd. Worktrees are not a security sandbox; permissions, secrets, Git config and network still need isolation. Shared downloaded immutable dependencies may be cached safely with appropriate controls; same local SNAPSHOT GAV collision is distinct from repository locking/download integrity. Avoid killing by port/name without ownership proof.

[Real proof](git-lab/verify_worktrees.py) creates two worktrees in temp dir, merges disjoint changes and demonstrates same-file conflict; creates different jars with same GAV, verifies overwrite in temp shared Maven repo and preservation in two isolated repos. No remote pushes or global ~/.m2 modifications. Git-only mode is useful without Maven. PostgreSQL uses schema/database/roles; Oracle user/schema and PDB semantics differ, DDL commits implicitly; verify privileges, sequence and cleanup with respective engine; see [database isolation](../../../database/sql-labs/docs/VM-20-POSTGRESQL-ORACLE-COMPARISON.md). No DB runtime claim here.

## Decision contract
Кога: multiple builds or agent sessions. Кога НЕ: tiny serial change. Benefit: fewer accidental cross-task writes; cost: disk/dependency downloads/processes. Alternative: one build at a time, separate CI runners. Proof: actual Git/Maven fixtures, not a measured host benchmark. [Git worktree manual](https://git-scm.com/docs/git-worktree), [Maven install-file](https://maven.apache.org/plugins/maven-install-plugin/install-file-mojo.html).

## AS-SBX-01–03 — Execution boundary beyond worktrees

[Worktree vs container vs microVM](../../security/sandbox/01-TRUST-BOUNDARIES.md) and [real Docker runtime controls](../../security/sandbox/03-RUNTIME-POLICIES.md) add actual containment evidence for ordinary containers and separate manual SBX scenarios.
