# DD-05 · Extrinsic Coupling & Distributed Monolith

Аудитория: backend/architect. [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU), 31–38 min. Domain proof + PG17, не distributed runtime demo.

## Вход
Cruising service притежава booking/completion, post-booking service — exchange/cancellation. Mobile client реконструира status от двете. Може да получи completed и cancelled едновременно. Авторите описват extrinsic coupling: един model е разделен на фрагменти, които не могат самостоятелно да еволюират.

| Сигнал | Проверка |
| --- | --- |
| Business logic leaks | Същата business policy дублирана ли е между owners? |
| Fragmented lifecycle | Един concept сменя authoritative owner напред-назад? |
| Distributed state | Нужна ли е консолидация, за да определим един authoritative status? |
| Frequent breaking changes | Изисква ли всяка промяна coordinated evolution? |

```mermaid
flowchart LR
  A[Cruising: completion] --> X[Conflicting booking state]
  B[Post-booking: cancellation] --> X
  X --> C[One booking lifecycle owner]
  C --> D[Read projections]
```

Bad: две services независимо решават terminal state. Good: един authoritative lifecycle, consumers получават facts или commands през договорени boundaries. В нашия [договор](SPECIFICATION.md) PENDING може да стане COMPLETED или CANCELLED, terminal states не се сменят. Това е синтетична опростена политика, не универсална cruise cancellation rule. Два immutable snapshots от един pending все още са възможни; persistence CAS решава commit conflict. [Java test](src/test/java/bg/hristomanov/education/designdebt/CruiseModelsTest.java), [PG concurrency](../../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresDesignDebtIT.java), [Oracle comparison](04-VALID-DOMAIN-MODEL.md).

Не всяко distributed workflow е distributed monolith. Order и Parcel имат независими lifecycle-и, макар да са свързани. Saga и Outbox могат да управляват реално distributed business process, но не решават грешна собственост на едно и също правило. Виж [Saga](../../../messaging/saga/README.md), [Outbox](../../../messaging/outbox-inbox/README.md), [Context Mapping](../02-CONTEXT-MAPPING.md).

## Decision contract
Кога: evidence от няколко сигнала за един business concept. Кога НЕ: отделни domains с независими invariants, нормално integration contract. Gain: ясна authority и change autonomy; cost: migration, contract compatibility и възможен larger deployment. По-просто: owner consolidation в един module, без нов service. Proof: terminal transitions + concurrent DB update; няма real network/Saga proof тук. Изход: authoritative booking status не е произволна комбинация от flags.

## Източници
- [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU); [Strategic DDD](../README.md), [Architecture styles](../../../../system-design/03-STYLES-BOUNDARIES.md).
