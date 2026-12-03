# DD-03 · Model Tension Heuristics — диагностика преди код

Аудитория: domain expert + backend team. Workshop, [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU), 17–29 min. Авторските термини са качествени сигнали; примерите в таблицата са учебна адаптация.

| Евристика | Какво наблюдаваме | Въпрос за проверка |
| --- | --- | --- |
| Linguistic tension (езиково напрежение) | „цена на избраните тарифи с опциите“ | Кое понятие всъщност има цена? |
| Cognitive binding effect | selected fares + ancillaries образуват смислено цяло | Има ли Selection като самостоятелна концепция? |
| Implicit lifecycle | completion се извежда от разпръснати flags | Кой притежава преходите? |
| High friction for low complexity | проста замяна изисква loop и няколко updates | Моделът ли е причината, или реално сложно правило? |
| State infiltration | selected flag върху всеки Fare | Състоянието на чия концепция е това? |
| Loss of atomicity | deselect и select са отделни стъпки | Какъв invariant трябва да се запази при всяка операция? |
| Invalid representable state | две selected fares за една посока | Може ли структурата да изключи това? |
| Diffusion of responsibility | много обекти решават completeness | Кой е authoritative owner? |
| Disseminated representation | изборът се реконструира от множество полета | Може ли да имаме explicit Selection? |

## Bad → good workshop
Не започвай от въпроса „как ще добавим поле към Search?“. В [EventStorming](../04-EVENTSTORMING-WORKSHOP.md) постави събития: Fare selected, Selection priced, Selection completed, Booking created. Помоли domain expert да обясни разликата между оферта, избор, цена и резервация. Провери happy path, замяна, непълен избор, две тарифи за една посока и история след departure. Ancillaries присъстват в лекцията; нашият Java lab ги оставя извън scope, не симулира pricing на опции.

Evidence card: observation → alternative explanations → implicated concept → counterexample → business invariant → test/experiment → owner. Не приемай linguistic clue като доказателство. Нормален order/parcel има отделни lifecycle-и; сходни имена не означават, че трябва да се слеят.

## Decision contract
Кога: discovery, example mapping, recurring regressions. Кога НЕ: механично класифициране на всяка сложна user story. Gain: ранно откриване на липсващи concepts; cost: време на experts и false positives. По-просто: една decision table и два counterexamples. Proof: [DD-S03–04](SPECIFICATION.md) и [tests](src/test/java/bg/hristomanov/education/designdebt/CruiseModelsTest.java); не автоматичен heuristic detector. Изход: намираме Selection, не добавяме просто още flags.

## Източници
- [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU); [Model Tension Heuristics](https://slides.com/julientopcu/model-tension-heuristics-preventing-accidental-design-debt), [EventStorming](https://www.eventstorming.com/).
