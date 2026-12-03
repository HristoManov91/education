# NotebookLM — Design Debt & Model Tension

Зареди [Topçu & Chevalier — Devoxx 2026](https://www.youtube.com/watch?v=SoWgxHeAPGU), SRT, [учебния индекс](README.md), [спецификация](SPECIFICATION.md), code/tests и [DB comparison](04-VALID-DOMAIN-MODEL.md). Обясни на български като senior mentor: technical/design debt, entropy като метафора, intrinsic/spork, heuristic evidence, explicit Selection, atomic domain vs DB, extrinsic fragmentation, Model Mitosis като препратка, socio-technical compensation и Conway. Отделяй авторските термини от нашите fixtures. За всяка тема: казус, bad/good, trade-offs, evidence, кога НЕ. Не представяй Oracle manual като изпълнен тест.

## Active recall
1. Защо search filter може да повреди history?
2. Какво е crystallized tension?
3. Кога DRY води до неправилно споделяне на domain model?
4. Как linguistic tension и cognitive binding разкриват Selection?
5. Защо draft може да е валиден, но не и booking?
6. Как immutable map изключва duplicate direction, но не lost update?
7. Как PG/Oracle constraints и version predicate се допълват?
8. Защо Order и Parcel не са автоматично fragmented lifecycle?
9. Какво отличава intrinsic от extrinsic coupling?
10. Как мигрираш ambiguous legacy selected flags?
11. Кога feature flag е safety control и кога compensation?
12. Как Conway и ownership се свързват без blame?
13. Как събираш correlated evidence преди redesign?
14. Кога modular monolith е по-просто решение от нов microservice?

Capstone: [DD-08](08-INVESTIGATION-WORKSHOP.md). Не давай отговорите преди опита на обучаемия.
