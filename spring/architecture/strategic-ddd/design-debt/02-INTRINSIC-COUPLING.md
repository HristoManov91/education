# DD-02 · Intrinsic Coupling и Spork Effect

Аудитория: domain developer; [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU), 11–17, 29–31 min. Java 25 lab.

## Вход
Search първоначално намира cruises. Добавяме selected и booked flags, price и finalization. Един model решава няколко orthogonal problems (различни бизнес задачи). Авторите наричат това spork effect: implicit models, слети в едно.

```mermaid
flowchart LR
  S[Search + selected + booked] -->|separate responsibilities| Q[Search]
  S --> T[Selection]
  S --> B[Booking]
  Q -->|offer snapshot| T
  T -->|complete snapshot| B
```

Bad: booking history ползва future-only Search и скрива завършени пътувания. Good: Search owns eligibility by departure; Selection owns choice and total; Booking owns accepted snapshot/lifecycle. Общият immutable Fare в нашия lab е малка стойност с еднаква семантика, не общ mutable entity. При независими price/offer semantics въведи различни value types.

| Проблем | Evidence |
| --- | --- |
| Past departure скрива история | [badSearchReuseHidesHistoricalBooking](src/test/java/bg/hristomanov/education/designdebt/CruiseModelsTest.java) |
| По-късна selection променя history | същият файл: bookingKeepsOriginalSnapshotAfterSelectionChanges |
| Mutable вход | searchCopiesMutableInput |
| Договор | [DD-S01–05](SPECIFICATION.md) |

Това е domain separation, не автоматично bounded context или microservice separation. Всички класове са в един Java lab; няма enforced ArchUnit boundaries тук. За build-enforced разделяне виж [Strategic DDD labs](../03-LABS.md).

## Decision contract
Кога: две use cases имат различни lifecycle/rules и промяната в едното редовно засяга другото. Кога НЕ: истински общ invariant или stable shared value. Полза: по-ясен model и change isolation; цена: translation, snapshot ownership, възможно duplication. По-просто: отделна query policy ако само филтърът е проблем. Proof: тестове за search boundary и history независимо от future filter. Изход: history не е search с флаг.

## Източници
- [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU); [Strategic DDD boundaries](../01-STRATEGIC-DDD-AND-BOUNDARIES.md).
