# SA-HARNESS-10 · TodoWrite и AskUserQuestion

**Лекция 02:05–02:14.** Планът може да стане explicit structured state: pending/in_progress/completed, task content и active form. TodoWriteTool публикува събития за UI/monitoring. Моделът може да маркира задача completed без фактическо изпълнение; не приемаме todo state за test/commit evidence.

[CommunityToolsTest](community-lab/src/test/java/bg/hristomanov/education/harness/community/CommunityToolsTest.java) упражнява действителния TodoWriteTool event handler и validation на повече от една in_progress задача. AskUserQuestionTool регистрира QuestionHandler; тестът задава synthetic currency question и handler избира EUR независимо от предоставения в model arguments USD. Това е deterministic callback, не истинска интеракция с потребител. Production handler трябва да bound-ва чакането, пази request/owner correlation, прекъсва run за approval при необходимост и не приема forged answers от model/user text.

**Разлика:** въпросът уточнява requirement; confirmation разрешава конкретен side effect. И двете могат да прекъснат orchestration, но confirmation трябва да се bind-не към точна action/payload/revision. Не чакай неопределено време на HTTP worker thread.

[TodoWriteTool](https://github.com/spring-ai-community/spring-ai-agent-utils/blob/v0.14.0/docs/tools/TodoWriteTool.md), [AskUserQuestionTool](https://github.com/spring-ai-community/spring-ai-agent-utils/blob/v0.14.0/docs/tools/AskUserQuestionTool.md), [durable confirmation](13-DURABLE-CONFIRMATION.md).
