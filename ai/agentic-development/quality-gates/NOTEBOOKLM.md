# NotebookLM — Agent-safe Java and quality gates

Use [Ed Burns — 10 boring reasons why Java is the best ecosystem for agentic development](https://www.youtube.com/watch?v=Qg7Uu_XBvpI), [Оригинални слайдове](https://speakerdeck.com/edburns/10-boring-reasons-why-java-is-the-best-ecosystem-for-agentic-development), [curriculum](README.md), [contract](SPECIFICATION.md) and linked proofs. Български аудио урок, Senior Java engineer audience. Explain the ten reasons and three hypotheses with evidence boundaries; distinguish author-reported findings, our deterministic lab and untested ideas. Do not say Java proved best. Walk through date bug, test identity, negative controls, compiler/source/bytecode checks, build compatibility, formatting/CPD, protected ownership, and experiment design. No invented measurements or model invocation.

## Active recall
1. Защо компилиращ код може да наруши спецификация?
2. Какво отличава installed от detecting и improving?
3. Защо strict SimpleDateFormat не е каноничен parser?
4. Защо uuuu вместо yyyy при strict LocalDate?
5. Дай valid leap year and invalid century year.
6. Какъв дефект оцелява при happy-path only?
7. Защо count=2 не доказва наличието на alpha и beta?
8. Какво означават skipped, flaky и rerun в отчета?
9. Как baseline manifest предотвратява silent weakening и какво не доказва?
10. Кои класове дефекти хващат javac, Error Prone, NullAway и SpotBugs?
11. Какво доказва empty catch PMD negative?
12. Защо произволен build failure не е успешен negative control?
13. Какво се случва с old compiled caller при премахнат method?
14. Защо Maven namespace verification не елиминира supply-chain риск?
15. Как се различават Spotless, Checkstyle и CPD?
16. Кога CPD extraction би създала intrinsic coupling?
17. Какво защитава candidate workflow от самия agent?
18. Защо в експеримента H3 не е доказана убедително?
19. Какво трябва да измерваме при сравнение на agent workflow?
20. Какво не доказват JFR checks само в treatment?

Practice: run the small lab, inspect a required named test report, run isolated analyzer controls. On paper design an independent experiment; no paid AI API, no real production prompts.
