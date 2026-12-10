# AS-02 · Direct & Indirect Prompt Injection (P1)

## Казус
Клиентско съобщение или документ с правила се опитва да промени целта на резервационния агент. При директна injection източникът е user input; при индиректна — документ, tool result, web page, имейл, issue или history. Jailbreak е опит да се заобиколят ограничения на самия модел; prompt injection атакува и приложната цел/контекст. Двете могат да се припокриват.

Naive: concatenate user text и system instructions, след което приеми отговора за authority. Разделянето на roles и маркирането на данни помага, но моделът обработва и двете като tokens. Форматът не е security boundary. Не слагай credentials в system prompt; приемай, че могат да станат видими.

```text
untrusted input / document / tool result
    → delimit and screen (probabilistic)
    → model proposes (untrusted)
    → validate type and policy (deterministic)
    → authorize operation and destination
```

## Decision cards
- Structured prompt и source labels: за всеки mixed context; не ги използвай като единствена защита при side effects. Печелим clarity и качество, губим context budget. Алтернатива: само extractive retrieval / no model.
- Screening: за рисков вход, логване и triage; не разчитай на denylist/regex за всяка paraphrase, encoding или език. Печелим допълнителен шанс за откриване; false positives/negatives, latency. Алтернатива: read-only, ограничени outputs.
- Deterministic action gate: винаги когато има capabilities. Не делегирай business authorization на classifier. Печелим гаранция за конкретни инварианти, но трябва explicit domain policy и поддръжка.

## Практика
[DocumentGate.java](lab/src/main/java/bg/hristomanov/education/aisecurity/DocumentGate.java) със synthetic marker и нарочно допускащ classifier; [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java), scannerFalseNegativeDoesNotGrantAuthorization и signedContentCanStillBeUntrusted. Симулираме небезопасна предложена операция, не твърдим, че сме заобиколили конкретен model. Повтори за директен вход, memory, RAG и tool response с локални fixtures. Измервай effect и denied attempt, не само текста. [Eval-driven security](../evaluation/08-SECURITY-RED-TEAMING.md).

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)

## AI-S41 — residual boundary controls

[AS-SBX-08](sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md) adds capability separation and external fail-closed admission; classifiers do not enforce tool authority.

## AI-S45 — secure extraction and fidelity

[AS-15](15-SECURE-EXTRACTION.md) adds actual LangChain4j 1.22.0 input/output guardrails, synthetic canary exposure detection, prompt sandwiching and bounded extraction. The literal marker fixture is not a general injection detector; absence of a canary is not security evidence.

## AI-S49 — shared responsibility and incident-derived controls

The lecture's Invisible Collaborator means shared repository content can become persistent instruction-bearing context. Review provenance and effective loading of agent instructions, configuration, skills and tools; never treat arbitrary PR/issue/document content as authority. [AS-01](01-THREAT-MODELING.md) adds actual immutable Git base-context selection and scoped grants. [AE-GATE-07](../agentic-development/quality-gates/07-GUARD-THE-GUARDRAILS.md) owns independent protection, not prompt filtering.
