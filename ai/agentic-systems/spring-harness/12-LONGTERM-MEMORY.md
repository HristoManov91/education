# SA-HARNESS-12 · Long-term memory и AutoDream

**Лекция 02:26–02:34.** Conversation history е история на конкретен session; long-term memory е selectively retained facts/preferences/feedback/project knowledge across sessions. Лекторът показва memory files, index и consolidation (AutoDream). Consolidation не трябва да повишава untrusted content до system policy.

| Етап | Contract |
| --- | --- |
| Candidate extraction | Source event, owner, type, observed time |
| Review/merge | Dedup; conflicting facts остават uncertain; user correction има provenance |
| Store | Trusted owner-specific root, scope, retention |
| Recall | Retrieve only relevant authorized entries |
| Delete/update | Explicit policy, audit, invalidate stale summary/index |

[AutoMemoryTools proof](community-lab/src/test/java/bg/hristomanov/education/harness/community/CommunityToolsTest.java) използва реална библиотека с JUnit TempDir: file persists across fresh object instance, roots са отделни, existing file не се overwrite-ва през create, parent traversal и ambiguous string replacement се отхвърлят. Това е local filesystem example, не distributed multi-tenant storage certification; symlink races и authorization се разглеждат отделно. AutoDream/model-based consolidation и scheduled memory advisor са source-guided/manual — не стартираме фонов модел, не използваме лични данни. Session compaction е друга задача (SA-HARNESS-03).

[AutoMemoryTools](https://github.com/spring-ai-community/spring-ai-agent-utils/blob/v0.14.0/docs/tools/AutoMemoryTools.md), [AutoMemoryToolsAdvisor](https://github.com/spring-ai-community/spring-ai-agent-utils/blob/v0.14.0/docs/tools/AutoMemoryToolsAdvisor.md), [AS-03 memory integrity](../../security/03-MEMORY-INTEGRITY.md).

[AGW-02 Negative transfer](../governed-workflows/02-NEGATIVE-TRANSFER.md) adds API/policy-version and tenant applicability before similarity; [AGW-03](../governed-workflows/03-TRAJECTORY-MINING.md) separates observed runs from verified promotion candidates.
