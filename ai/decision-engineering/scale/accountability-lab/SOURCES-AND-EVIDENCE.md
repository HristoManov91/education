# AI-S42 — sources and evidence

[Software engineering in the age of AI agents: who's in control? — Bert Jan Schrijver](https://www.youtube.com/watch?v=Z64CjgCO5gk), [Devoxx session](https://m.devoxx.com/events/dvbe26/talks/19706/software-engineering-in-the-age-of-ai-agents-who-s-in-control). Exact supplied auto-generated SRT reopened 2026-12-09: 80,350 decoded characters (80,354 bytes), 1,147 cues, 00:00:03.274–48:21.738. Captions misrecognize names and technical terms. Approximate ranges.

| Time | Speaker observation | Placement |
| --- | --- | --- |
| 00:47–03:58 | Incident anecdote, agent and human provenance questions | AE-SCALE-08 |
| 05:05–08:10 | Greenfield prototype stories; limited production concerns | RHE-01/AE-SCALE-08 |
| 08:11–10:05 | METR, perceived productivity, DORA | AE-SCALE-07 |
| 10:05–14:26 | Specs, orchestration, loop engineering, stop conditions | ACT-02/CAH-01 |
| 14:26–17:05 | Capability, acceptance, evidence, nonnegotiable verifier | ACT-02/CAH-07 |
| 17:05–26:40 | Security boundaries and reported incidents | AS-SBX, no attack reproduction |
| 26:40–31:52 | Review bottleneck, Cursor research, tiered spend, maintainability | AE-SCALE-03/05/07 |
| 32:16–34:36 | Offloading vs surrender, Oxide review, traffic lights | XP-09/10/AE-SCALE-08 |
| 34:40–38:04 | Provider continuity and contribution policy | AE-SCALE-04/06/08 |
| 38:04–42:14 | Junior development and retained judgment | XP-05/09 |
| 42:14–48:22 | Start small, verify, constrain reach, measure, accountability | AE-SCALE-07/08 |

Independent sources reopened for this implementation:
- [METR July 10 2025 study](https://metr.org/blog/2025-07-10-early-2025-ai-experienced-os-dev-study/) and [Becker et al., arXiv:2507.09089](https://arxiv.org/abs/2507.09089): 16 experienced developers, 246 tasks, Feb–June 2025 tools, expected 24% shorter, retrospectively perceived 20% shorter, observed 19% longer. The SRT says 90% lower/slower; use the primary study's 19% longer duration. Not a current model ranking or universal causal effect.
- [METR Feb 24 2026 design update](https://metr.org/blog/2026-02-24-uplift-update/): authors identify nonparticipation selection, compensation and concurrent-agent time-measurement biases; weak evidence for size of current uplift. Do not convert selected later results into a reliable population effect.
- [He et al., MSR 2026](https://doi.org/10.1145/3793302.3793349), [authors' study overview](https://www.microsoft.com/en-us/research/publication/speed-at-the-cost-of-quality-how-cursor-ai-increases-short-term-velocity-and-long-term-complexity-in-open-source-projects/), [preprint](https://arxiv.org/abs/2511.04427): matched project-level difference-in-differences, transient increase in velocity, persistent warnings/complexity. Separate LOC proxies from accepted work and long-term maintenance. Not a universal 2026 developer productivity estimate. The speaker's rounded numerical slides are not required parameters of the fixture.
- [Oxide RFD 576](https://rfd.shared.oxide.computer/rfd/0576/): self-review, responsibility and avoid wholesale regeneration during review.
- [DORA metrics](https://dora.dev/guides/dora-metrics/): follow dated service-level definitions, do not treat ticket lead time or PR count as deployment metrics.

Traffic-light model comes from talk, UNKNOWN and exact risk facts, tier budget, separate approval and strict red human-only execution are our conservative policy. Lecture's incident, Bun costs, provider geopolitical examples and OpenJDK/GraalVM contribution summaries not independently checked; not reproduced as facts or runtime cases. No actual provider calls or organizational experiment. The synthetic Python/Git lab validates accounting and admissions, not causal inference or employee skill. CI determines execution evidence.
