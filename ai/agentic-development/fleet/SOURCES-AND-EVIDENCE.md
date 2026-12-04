# AI-S11 · Sources and evidence boundaries

[Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg) — provided auto-generated SRT (~50:25). Read 2026-12-04; timestamps approximate. [Оригинални слайдове](https://www.julien-dubois.com/conferences/building-with-ai-agents/index-en.html): v1 project stats, estimates, six ingredients and token economics. Author case not independently rerun. Corrections: productivity estimate not control group; JDT LS results can be incomplete; cached discounts/model changes depend on provider; conflicts fixed by agents not proof of semantic correctness.

| Source | Scope |
| --- | --- |
| [BootUI main AGENTS.md](https://github.com/jdubois/boot-ui/blob/main/AGENTS.md) | checked actual content; separate worktree m2, authoritative docs, invariants |
| [Java skill](https://github.com/jdubois/boot-ui/blob/main/.github/skills/bootui-java-development/SKILL.md) | checked actual LSP usage and fallback |
| [Rubber duck skill](https://github.com/jdubois/boot-ui/blob/main/.github/skills/bootui-rubber-duck/SKILL.md) | checked same brief, critics and evidence synthesis |
| [Release agent](https://github.com/jdubois/boot-ui/blob/main/.github/agents/bootui-release.agent.md) | checked immutable tag, exact SHA, staged recovery |
| [BootUI v1.14.0 POM](https://github.com/jdubois/boot-ui/blob/v1.14.0/pom.xml), [setup](https://github.com/jdubois/boot-ui/blob/v1.14.0/docs/SETUP.md), [spec](https://github.com/jdubois/boot-ui/blob/v1.14.0/docs/SPECIFICATION.md), [AI docs](https://github.com/jdubois/boot-ui/blob/v1.14.0/docs/AI-AGENTS.md) | pinned runtime contract, distinct from main and initial v1.0 |
| [LSP spec](https://microsoft.github.io/language-server-protocol/specifications/lsp/3.17/specification/), [Git worktree](https://git-scm.com/docs/git-worktree), [Claude caching](https://platform.claude.com/docs/en/build-with-claude/prompt-caching) | official protocol/tool semantics; check release-specific support |

Main file observations are dated, not claims about v1.0. We do not copy source skills; own synthetic contracts/examples only. CI proves selected offline JUnit, real temporary Git/Maven and local HTTP cases at exact commit; no real LLM, cost invoice, language-server execution, distributed orchestration, published release or production outcomes.
