# AE-FLEET-07 · Reusable skills and release automation

P1 · [Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg), 17:43–20:15, 47–49. Author first performed releases manually, extracted and refined a skill. Later [BootUI release agent](https://github.com/jdubois/boot-ui/blob/main/.github/agents/bootui-release.agent.md) separates prepare, signed tag, publish and recovery; actual code/config snapshot evolves.

```mermaid
flowchart LR
  A[Approved procedure] --> B[Reusable skill]
  B --> C[Deterministic preflight]
  C --> D[Human/owner approval]
  D --> E[Protected CI release]
  E --> F[Reconcile registry and smoke evidence]
```

Capture successful manual steps + failure/rollback scenarios; preserve canonical version rules; encode deterministic checks in scripts. Release is irreversible once artifact coordinate published. Keep approved source SHA and immutable tag object; verify signature/trust and build provenance; publish exact checked artifact, not current main. On failure inspect registry before rerun; recover at existing tag/coordinate per registry policy. Never force-push/recreate a real released tag. Separate dependency update / release / deployment authority. Use [existing jar signing](../../../java/build/reproducible-maven/SEC-05-JAR-SIGNING.md) and [Maven supply chain](../../../java/build/reproducible-maven/SEC-04-MAVEN-SUPPLY-CHAIN.md) for security controls.

[Example skill](release-lab/example-skill/SKILL.md) is illustrative, not installed. [Git proof](release-lab/verify_release.py) verifies annotated tag object and approved commit in disposable repo, rejects stale CI/lightweight/moved/wrong-commit tags. Negative force-tag only in temporary repo. It is not signed-tag authentication, artifact registry proof or real release. No remote actions.

## Decision contract
Кога: repeated stable process with costly mistakes. Кога НЕ: ambiguous first release or unauthorized publish. Benefit: reproducible checks and recovery; cost: maintaining version-specific rules. Alternative: explicit checklist, manual approval and existing workflow. [Git tag](https://git-scm.com/docs/git-tag), [Agent Skills](https://agentskills.io/specification).
