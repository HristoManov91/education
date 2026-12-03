# DD-08 · Design Debt Investigation & Remediation Workshop

Аудитория: Senior backend/architect. [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU), 47–49 min. Capstone, не автоматичен debt scanner.

## Вход
Една search bug поправка чупи history, изборът позволява duplicate state, а post-booking чака промяна от cruising. Целта е да определим location, depth и scope на design debt чрез body of evidence, не един smell.

| Evidence | Hypothesis | Counterexample / proof |
| --- | --- | --- |
| Search filter засяга history | intrinsic coupling | отделни semantics; Java regression |
| Selected flags и duplicate direction | missing Selection concept | валиден draft; Java/PG constraints |
| Complete/cancel в различни services | extrinsic coupling | order/parcel като независими lifecycle; PG CAS |
| Coordinated releases + backlog takeover | compensation system | законово release window може да е независима причина |

## План за review
1. Събери incident, co-change и business examples. Запиши source, date и observed vs inferred.
2. Направи EventStorming без предпоставката за current model. Mark tensions по concept/model/system/process/organization.
3. Потвърди няколко сигнала и алтернативни обяснения. Дефинирай business invariant и owner.
4. Избери smallest reversible fix: local rule, model extraction, ownership consolidation или team collaboration. ADR: why, rejected alternatives, risks, revisit.
5. Изпълни [spec tests](SPECIFICATION.md), [Java proof](src/test/java/bg/hristomanov/education/designdebt/CruiseModelsTest.java), [PG tests](../../../../database/sql-labs/src/test/java/bg/hristomanov/education/sql/PostgresDesignDebtIT.java); Oracle manual отделно. Провери docs/diagram/source coherence.
6. В реалния проект измери PR change surface, regression count, coordination wait и time-to-deliver за съпоставими changes; не използвай LOC или heuristic count като единствен metric.

Decision note: scope, confirmed evidence, alternatives, expected outcome, independent oracle, migration/rollback, owner/revisit, unknowns. [Documentation review](../../../../docs/DOCUMENTATION-REVIEW-CHECKLIST.md).

## Decision contract и изход
Кога: устойчиви симптоми с evidence на няколко нива. Кога НЕ: big-bang redesign по един smell. Gain: обосновано приоритизиране; cost: investigation и migration effort. По-просто: локална корекция, ако не се открива model mismatch. Proof: реалните учебни test contracts и ръчната workshop карта; няма измерена production productivity. Mental model: направи implicit models explicit, не фрагментирай един lifecycle; различавай симптом, причина и компенсация.

## Източници
- [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU); [Model Tension slides](https://slides.com/julientopcu/model-tension-heuristics-preventing-accidental-design-debt), [C4/ADR](../../../../system-design/06-C4-ADR-REVIEWS.md).
