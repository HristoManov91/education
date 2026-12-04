# NotebookLM — Clean Architecture in the AI Era

Load [index](README.md), 01–08 chapters, [contracts](SPECIFICATION.md), [sources](SOURCES-AND-EVIDENCE.md), referenced test files and original lecture when available. Create Bulgarian audio study guide for Java/Spring backend engineer. Separate lecture observations, selected original code findings, our adaptations and actual CI evidence. Avoid treating any specific model or architecture as universally superior.

## 30 active-recall questions

1. Как възниква architecture erosion при работещ AI-generated код?
2. Какво доказва original branch 03?
3. Какво не доказват разделените packages в един build module?
4. Защо domain моделът може да зависи от database schema без ORM imports?
5. Какво е accidental duplication?
6. Кога отделяме два user intents в два use cases?
7. Кои зависимости има preview и кои publish?
8. Защо core няма нужда от Spring?
9. Как JDK filesystem API нарушава inside/outside boundary?
10. Как Maven и ArchUnit взаимно се допълват?
11. Какво доказва positive/negative javac fixture?
12. Какво притежава RecipeExtractionPort?
13. Как двата AI framework-а предават image content?
14. Кои JSON shape constraints се проверяват?
15. Защо валиден JSON не е faithful extraction?
16. Как behavioral test доказва drift при различна съставка?
17. Какво pin-ваме при model migration?
18. Защо shadow evaluation не трябва да дублира writes?
19. Къде живеят size/format guards и business policy?
20. Какво е ограничението на pineapple fixture rule?
21. Защо липсата на @Transactional не доказва, че няма transaction?
22. Как composition root отказва ambient Spring transaction?
23. Как доказваме rollback след втори ingredient insert?
24. Какви Oracle типове и DDL semantics се различават?
25. Как Git baseline и Flyway validate се допълват?
26. Защо един и същ брой тестове не гарантира същите checks?
27. Какво защитава Git object comparison?
28. Защо submodule и PR workflow не са неприкосновена trust boundary?
29. Как architect agent подава minimal but sufficient task context?
30. Защо local inference и data residency сами по себе си не доказват digital sovereignty?

Practice: run [labs](README.md), explain one negative control from each suite. Design a new adapter migration without modifying the independent oracle; propose a separately reviewed change when contract genuinely changes. Do not execute live provider calls or edit applied migrations.
