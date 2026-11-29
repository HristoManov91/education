# AS-01 · AI Security Fundamentals & Threat Modeling (P1)

## Казус: резервация с AI асистент
Клиент търси и отменя автомобилна резервация. Системата пази история, извлича условия от документи и предлага tool calls. Друг клиент има същия API. Един компрометиран текст може да повлияе на LLM, но не трябва да променя собственост, права или резервации.

```mermaid
flowchart LR
  U["Authenticated user"] --> A["Application / LLM orchestration"]
  D["Untrusted memory and RAG"] --> A
  A -->|"untrusted proposal"| P["Trusted policy gateway"]
  P -->|"allowed + business rules"| B["Owner-scoped service"]
  P -->|"denied"| X["No effect"]
  U -->|"separate confirmation"| H["Authenticated approval UI"]
  H --> P
  A --> O["Safe output renderer"]
```

LLM е probabilistic subsystem, не identity provider, policy engine, secret store или transaction manager. Определяме assets (PII, reservations, keys, source code, cost), actors (user, compromised uploader, tool, operator), trust boundaries (external content → model, model → tool, tool → data sink, agent → developer machine) и security invariants. Authentication установява identity; authorization проверява конкретен resource и действие. Safety на отговора не е safety на side effect.

| Threat | Invariant / control |
| --- | --- |
| Cross-tenant read/write | Trusted identity, scoped query, resource ownership |
| Persistent poisoned context | Provenance, integrity, access isolation; данни не са policy |
| Action without consent | Separate approval, transaction-time recheck |
| Hidden disclosure | Data minimization, authorized destination, safe renderer |
| Runaway or compromised agent | Capability budget, sandbox, stop/revoke, audit |

Naive: system prompt „не отменяй чужди резервации“. Good: service отказва независимо от текста. Обикновен endpoint без LLM трябва да спазва същите правила. Разгледай STRIDE и data-flow diagram в [Threat modeling](../../spring/security/threat-modeling/README.md).

## Decision card
Проблем: моделът интерпретира недоверени данни и предлага действия. Използвай threat model още при дизайн, повтори при нов tool или model/provider. Не прави heavyweight формален модел за всеки pure summarizer; мини анализ на data exposure пак е необходим. Печелим ясно ownership и проверими инварианти; губим време за моделиране и поддръжка. Алтернатива: изобщо без agent, обикновен form/API за критични операции.

## Доказателство и изход
[BookingGateway.java](lab/src/main/java/bg/hristomanov/education/aisecurity/BookingGateway.java) и [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java): foreign owner, cross-tenant, read-only actor и pending action не променят състоянието. Това е toy boundary, не penetration test. Начертай своя flow, отбележи кой може да подаде всяко поле и посочи къде се отказва. Ако не можеш да опишеш invariant без думата LLM, вероятно той не е достатъчно конкретен.

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)
