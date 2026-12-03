# NotebookLM — Enterprise AI adoption and agentic engineering

Зареди [Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU), [индекс](README.md), [SC contract](SPECIFICATION.md), Java code/tests и [AI-DE-07](../07-AI-FINOPS-GOVERNANCE.md). Създай български аудио урок по седемте глави: problem → observed case → bad/good → trade-offs → proof → when NOT. Разграничи author-reported metrics от synthetic fixtures; не представяй нашия admission lab като live provider integration или Oracle test. Не препоръчвай актуални модели/цени по стар SRT.

## Active recall
1. Какви са четирите collisions и защо повече генериран код не означава delivery velocity?
2. Какво отличава vague wish от task contract?
3. Как context bloat влияе на качество и разход? Кога fresh session не помага?
4. Защо green tests могат да запазят грешка?
5. Кога спираш doom loop? Какво трябва да има checkpoint?
6. При 10 PR/day × 45 min и 240 min capacity колко работа остава непроверена?
7. Какво е self-contained PR и кога не трябва да го делиш?
8. Защо AGENTS.md, CODEOWNERS и rulesets са различни?
9. Кой носи on-call отговорността при cross-team contribution?
10. Изчисли quote по SC-01; защо няма floating point?
11. Какво става при две concurrent reservations на общ team cap?
12. Защо timeout след dispatch не освобождава автоматично бюджета?
13. Как отчитаме actual над reservation? Какво е idempotent settlement?
14. Защо user extension не отменя project cap?
15. Как routing отхвърля евтин неразрешен endpoint? Какво не доказва ZDR?
16. Как max attempts и trusted task ID ограничават retries?
17. Как би пренесъл ledger към PostgreSQL или Oracle без network call в DB transaction?
18. Как да измериш value и quality без vanity metrics?

Практика: изпълни JUnit lab, после mutation exercise: в disposable branch замени compareTo(amount) < 0 с <= 0 и провери exact-budget rejection regression; махни INTERNAL region/retention check и провери policy rejection. Върни mutation; не променяй очакванията. Не твърдим, че тези две mutations са изпълнени в CI. Изпълни пилотния worksheet за собствената организация; без реални customer prompts или paid model calls.
