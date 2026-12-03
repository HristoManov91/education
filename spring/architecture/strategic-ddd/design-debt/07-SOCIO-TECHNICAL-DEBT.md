# DD-07 · Socio-Technical Design Debt & Compensation Systems

Аудитория: tech lead, architect, product/team leads. Workshop; [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU), 38–48 min.

## Вход
Cruising добавя cancellation insurance, но post-booking не знае правилото за refund. Teams синхронизират changes, feature flags и releases; появява се координационна роля. Авторите разглеждат това като tension, която се е crystallized на system/organization level.

```mermaid
flowchart TD
  A[Model fragmentation] --> B[Synchronized evolutions and releases]
  B --> C[Band-aid processes]
  C --> D[Palliative roles]
  D --> E[Organizational fragmentation]
  E --> A
```

| Сигнал от лекцията | Наблюдение | Проверка |
| --- | --- | --- |
| Synchronized evolutions/releases | Feature чака друг backlog | измери wait time и причина |
| Band-aid processes | многобройни flags, double runs, version coordination | кои са временни safety measures, кои постоянна компенсация? |
| Palliative roles | постоянна координация на activation | дали работата изчезва при правилна boundary? |
| Unclear ownership | спор кой service обработва seat change | кой притежава lifecycle/invariant? |
| Backlog takeover | чужди features заемат critical path | co-change и dependency history |
| Manager as shadow designer | нов team се създава около фрагмент | как организационното решение влияе на model ownership? |

Не обвиняваме индивиди. Management decision може да е разумна реакция на delivery bottleneck, а feature flags и coordination да са необходими. Търсим repeated compensation и root cause. Conway's Law свързва communication structure със system design; Reverse Conway Maneuver е съзнателно съгласуване на team boundaries с desired architecture, не гаранция и не незабавна реорганизация.

Упражнение: начертай dependency/ownership map за cruise teams, release timeline, wait time, incidents, consumer contracts. Избери time-boxed collaboration, едно lifecycle ownership решение и обратима миграция. Сравни coordinated release frequency, blocked work, regressions, lead time преди/след; не измисляй числови резултати.

## Decision contract
Кога: повтарящ се cross-team coordination, unclear ownership и correlated design signals. Кога НЕ: еднократна launch coordination, regulatory approval или независими capabilities. Gain: по-малко friction и ясна authority; cost: transition, social trust, learning и potential reorg. По-просто: explicit owner и временно collaboration без structural change. Proof: workshop + actual flow evidence при реален проект; не изпълнен организационен експеримент. Изход: адресираме model fragmentation, не премахваме механично процесите.

## Източници
- [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU); [Conway](https://www.melconway.com/Home/Committees_Paper.html), [Team Topologies](https://teamtopologies.com/), [existing Team Topologies lesson](../../../../ai/decision-engineering/06-TEAM-TOPOLOGIES.md).
