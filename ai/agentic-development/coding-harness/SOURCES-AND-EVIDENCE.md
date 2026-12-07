# Source map — CAH

## Primary material

[JI Darwish — original Devoxx talk](https://www.youtube.com/watch?v=6N6qFqn1_Uo), published 2026-10-07; [official session](https://m.devoxx.com/events/dvbe26/talks/4087/harness-engineering-building-the-system-around-your-ai-coding-agent). Exact provided auto-generated English SRT reopened 2026-12-07: 77,059 characters, 1,060 blocks, 00:00:03.274–39:53.480. The speaker explicitly says the loop is not implemented live, and a QR code points to a self-guided workshop. Workshop code/QR destination not verified; no reproduction of original demo. Names normalized from auto-caption (Claude Code, Birgitta Böckeler, ArchUnit, Terminal-Bench); uncertain product names not treated as verified tools.

| Approximate span | Contribution |
| --- | --- |
| 03:19–07:10 | Maintainability, token/cost and governance concerns; self-reported industry anecdotes/forecast not established by this module. |
| 07:10–14:58 | Model plus harness, Terminal-Bench example, inner/outer loops and context/budget. |
| 14:58–19:40 | Guides/sensors, computational/inferential, independent policy and acceptance. |
| 19:40–23:33 | One-copy book loan, BDD and TDD. |
| 23:33–25:29 | Retry/context anecdote; 82%/67.3% study not identified, no quantitative claim. |
| 25:29–28:57 | Compile gate, independent focused checks, full suite. |
| 28:57–31:00 | Fresh repair prompt and bounded stop. |
| 31:00–32:30 | Building to the Test case. |
| 32:30–36:33 | Architecture rules, lifecycle hooks, repo context, external review, sandbox/protected tests. |
| 36:33–39:53 | Four takeaways and workshop QR. |

## Directly checked independent sources (2026-12-07)

- [Birgitta Böckeler, Harness engineering for coding agent users, 2 April 2026](https://martinfowler.com/articles/harness-engineering.html): feedforward/feedback, computational/inferential, steering, timing, maintainability/architecture/behavior; independently paraphrased in CAH-01–03/07. Not a proof that any specific harness improves outcome.
- [Ma, Kereopa-Yorke, Schultz, Building to the Test, arXiv:2606.28430v1](https://arxiv.org/abs/2606.28430), [full HTML](https://arxiv.org/html/2606.28430v1): 18 runs, 222 hidden Playwright tests, 2 production Copilot CLI configurations, 3 oracle-availability conditions. Library audit and Appendix H no-op ablation; authors distinguish inert implementations from load-bearing ones. Preprint, prevalence elsewhere open. CAH Java JAR intervention is our independent analogy, not a replication or model quality experiment.
- [Terminal-Bench](https://www.tbench.ai/): leaderboard is versioned across combinations of agents and models. Current page differs from the lecture's historical snapshot; no current rankings copied or benchmark data reproduced.
- [ArchUnit getting started](https://www.archunit.org/getting-started), [1.5.1 Maven artifact](https://central.sonatype.com/artifact/com.tngtech.archunit/archunit/1.5.1): real library bytecode import and architecture rule. [JUnit 5.11.4 user guide](https://docs.junit.org/5.11.4/user-guide/): actual Jupiter execution via JUnit Platform Launcher 1.11.4, explicit selectors and summary listener. Versions pinned for lab, not a latest-version claim.
- [Existing AE-GATE](../quality-gates/README.md), [RHE](../regulated-harness/README.md), [SDD](../spec-driven-development/README.md), [AOG](../architecture-observability/README.md) canonical. Existing RTK/OpenRewrite, Git admission, architecture/testing and DB evidence not duplicated.

All Java/Python fixture code, exact sensor matrix, no-op artifact and receipts are our educational implementation. No original transcript published. No vendor/provider API, original benchmark, commercial deployment, actual UI/browser, regulatory certification or human acceptance. Source study results are not our test results.
