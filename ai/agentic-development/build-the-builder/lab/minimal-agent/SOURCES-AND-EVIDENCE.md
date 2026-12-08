# AI-S38 · Sources and evidence

[Philippe Charrière — One tool to rule them all: bash, a tiny LLM, and the birth of a coding agent](https://www.youtube.com/watch?v=wWfj4AJahlQ). [Devoxx Belgium official session](https://m.devoxx.com/events/dvbe26/talks/22911/one-tool-to-rule-them-all-bash-a-tiny-llm-and-the-birth-of-a-coding-agent), 5 October 2026. Exact supplied English auto-generated SRT reopened in full 2026-12-08: 36,805 characters, 539 cues, 00:00:03.274–30:08.279. Captions misrecognize Genkit, Mellum2, llama.cpp, vLLM, gopls and Bob. Approximate source ranges; paraphrase.

| SRT range | Observation | Canonical placement |
| --- | --- | --- |
| 01:03–04:17 | Mellum2, local engine and API, model runner request panel | BBA-14 |
| 04:21–09:42 | Function call proposal, Genkit loop, four tools/product arithmetic | AFP-04, BBA-13 |
| 09:42–11:23 | Real CLI wrappers, Go module and fetch | BBA-13 |
| 11:23–14:44 | One Bash tool, help/man, tool description size | BBA-13 |
| 14:50–16:54 | Bob interactive loop, YAML, history and tool traces | BBA-13 |
| 16:54–19:06 | SBX microVM and credentials proxy | existing AS-SBX |
| 19:13–23:33 | Go compile/run, remembered answer, gopls help/references/rename | BBA-13, AE-FLEET-05 |
| 23:33–25:17 | Additional tools, endless loops, RAG, context compression, MCP | BBA-14 |
| 25:17–30:08 | Mini Me, local-model guardrails, Q&A on small models/routing | BBA-14 |

Independent references reviewed: [JetBrains Mellum2 Instruct model card](https://huggingface.co/JetBrains/Mellum2-12B-A2.5B-Instruct), [DMR REST API](https://docs.docker.com/ai/model-runner/api-reference/), [gopls command-line](https://go.dev/gopls/command-line), [speaker follow-up describing watchdog and loop detection](https://www.linkedin.com/posts/phcharriere_hello-mini-me-an-agent-born-while-preparing-activity-7512178256557719552-chlJ), [Genkit Go models](https://genkit.dev/docs/go/models/), [Docker isolation documentation](https://docs.docker.com/ai/sandboxes/security/isolation), [Mini Me project](https://mini-me.org/). Original Codeberg demo repository access was blocked during intake; not reproduced. The official abstract says under 10B, the actual transcript and model card say 12B total / 2.5B active; distinguish announcement vs demo model rather than reconcile as total size. Speaker hardware and threshold are anecdotal. No local model downloaded, no inference benchmark, no claims of sandbox/LLM vendor parity. Our Java design and synthetic fixtures are independent engineering extensions. CI provides actual evidence of process and wire behavior; docs are not proof.
