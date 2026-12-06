# Original experiment — what changed, what did not

Source: [Exquisite Evals README](https://github.com/jamesward/exquisite_evals#results), [matched comparison](https://github.com/jamesward/exquisite_evals/blob/main/results/COMPARISON-clean-20261006.md). 2026-10-06 historical reports. Same model (Kimi K2.5), chat judge DeepSeek V3.2 and Jev. One trial per task × arm, not independent evidence of generalized model superiority. Web-Brave includes WebFetch and shell. Numbers rounded as reported by authors.

| Arm | Code pass before | Tokens before | Avg seconds before | Code pass after | Tokens after | Avg seconds after |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Base | 0/4 | 4k | 13 | 0/4 | 3k | 7 |
| Shell | 1/4 | 812k | 318 | 0/4 | 744k | 261 |
| Web-Brave | 0/4 | 735k | 71 | 0/4 | 753k | 58 |
| MCP | 3/4 | 254k | 19 | 2/4 | 564k | 44 |

MCP after: chat judge 2/4, Jev 1/4. Tool improvements: filtered symbol lists, case-insensitive lookup, fallback without version words, release-only latest by default with includePreReleases. The three comparable MCP tasks had reduced input from 228k to 155k (author's 32%); HostedTool alone grew to 407k total tokens, so aggregate worsened. Original server returned milestone as latest without marking it as preview; corrected server returns GA but model wanders instead of requesting pre-release. Jackson output omits available facts. The shell-trap answer was correct by code/LLM but Jev disagreed. Five follow-up trials: one found/inspected milestone; best passed code/LLM but Jev 0.59 vs 0.60, median 312k tokens. Do not select only best run. Controls also moved, demonstrating variance. The clean matched report distinguishes stable and preview references; older comparison combined different reference versions, not a fair paired benchmark. Do not reuse historical version facts as today's latest.

Our extension: local synthetic versioned documentation and independent fixture JARs, explicit channel and negative trap, same scripted model with varying visible tools, actual SDK bridge, holdout and strict paired gate. This is not a reproduction of these paid model results.
