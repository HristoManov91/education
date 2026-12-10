# AA-20 — Embedded AI lab (Java 25)

Без Maven dependency, database, model account или API key за основния lab. Синтетични model adapters, реална Java concurrency. [Урок](../../20-EMBEDDED-AI-EXECUTION.md) · [Source](SOURCE.md) · [Contracts](SPEC.md) · [Recall](RECALL.md).

```bash
cd ai/agentic-systems/lab/embedded-ai
classes=$(mktemp -d)
javac --release 25 -d "$classes" QuotaGate.java EmbeddedWorkflow.java TimedModelPort.java EmbeddedContracts.java
java -cp "$classes" edu.embeddedai.EmbeddedContracts
rm -rf "$classes"
```

Очакваме точно 35 named contracts и marker `AI_S50_NAMED_CONTRACTS_PASS 35`; CI проверява точния брой и marker. Това е expected result, не предварително заявен pass.

- [QuotaGate](QuotaGate.java): атомарно RPM, estimated TPM и concurrency; bounded FIFO; cancellation/deadline; conservative settlement и cooldown.
- [EmbeddedWorkflow](EmbeddedWorkflow.java): exact scope, immutable artifacts, deterministic-first parser, trusted model routing, proposal verification и explicit idempotent publication.
- [TimedModelPort](TimedModelPort.java): virtual-thread caller timeout и cooperative cancellation; unknown не се освобождава автоматично.
- [EmbeddedContracts](EmbeddedContracts.java): независими named tests с counters, controlled clock, latches и assertions.

Отделен [Nucleo smoke](nucleo-smoke/README.md) използва реалния version-pinned framework и JUnit. [CI](../../../../.github/workflows/ai-embedded-enterprise.yml) компилира Java 25 и изпълнява двата jobs независимо.

Ограничения: single JVM, synthetic models/tokens, локален in-memory effect, no real provider cancellation proof, no persistent/distributed quota или DB runtime, no general oracle за произволни log formats. Strict FIFO не е per-tenant fairness. Unknown terminal hold изисква доверена reconciliation; не се освобождава по време само.
