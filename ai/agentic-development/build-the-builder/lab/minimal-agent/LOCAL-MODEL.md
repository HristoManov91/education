# Optional local model experiment

Manual only, never a default CI step. No paid API or external service. Use a disposable fixture with read-only tools. Enable Docker Model Runner locally, allow loopback TCP as described in [DMR API](https://docs.docker.com/ai/model-runner/api-reference/), install a compatible tool-calling checkpoint manually after checking license, disk and RAM/VRAM. Do not copy model IDs from another engine. Inspect model list; choose exact identifier. The [Mellum2 Instruct card](https://huggingface.co/JetBrains/Mellum2-12B-A2.5B-Instruct) is the authoritative model reference; vLLM tool parser is version/config dependent.

```bash
curl --fail http://127.0.0.1:12434/engines/v1/models
mvn -B -ntp -f ai/agentic-development/build-the-builder/lab/minimal-agent/pom.xml package
mvn -B -ntp -f ai/agentic-development/build-the-builder/lab/minimal-agent/pom.xml exec:java -Dexec.mainClass=edu.minimal.LocalDemo -Dexec.args='YOUR_LOCAL_MODEL_ID'
```

LocalDemo has fixed loopback endpoint and a fresh synthetic workspace. It exposes only list/read, with a fixed small task. No raw shell, arbitrary code execution, deployment or write tools. Model server must support streaming Chat Completions with function deltas and finish reasons; otherwise the failure is recorded, not silently switched to a remote provider. Model text is untrusted. Actual runtime measurements are not yet available.

Record engine/version, exact model/checkpoint/quantization, RAM/VRAM, max context/sampling, complete task roster, actual token usage if provided, number of model/tool calls, independent expected results, latency and failure modes. Compare both catalog shapes with same tasks and repeated paired runs; do not generalize from one successful example. See canonical evaluation and model-routing chapters.
