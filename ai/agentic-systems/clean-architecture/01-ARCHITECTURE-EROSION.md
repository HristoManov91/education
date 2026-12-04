# ACA-01 · AI spaghetti и architecture erosion

P1 · [Maarten Vandeperre & Lutske van der Meer — AI without spaghetti: Clean architecture in the age of AI](https://www.youtube.com/watch?v=E--oDq3X74E), 06:00–21:08. Лекторите започват с legacy сайт за рецепти, добавят Java/Quarkus REST, PostgreSQL, OCR (Tess4J), LangChain4j и chatbot. Функционалният успех не доказва архитектурно качество. При демонстрацията копирани agent skills довеждат до Kotlin вместо желания Java; AI променя Flyway migration scripts; persistence моделът прониква извън infrastructure. Това са наблюдения от конкретния експеримент, не статистика за всички coding models. В демонстрацията преинициализират локалната база; не приемаме шегата за dropping production като доказан production incident.

## Source-based case

| Original branch | Проверено наблюдение |
| --- | --- |
| [03-webapp-with-database](https://github.com/luma-repositories/leo-by-lutske-and-maarten/blob/03-webapp-with-database/backend/src/main/java/be/lutske/leolegacy/interfaceadapter/rest/RecipeResource.java) | REST resource импортира RecipeEntity и RecipeRepository |
| [05-change-ocr-implementation-to-ai](https://github.com/luma-repositories/leo-by-lutske-and-maarten/blob/05-change-ocr-implementation-to-ai/backend/src/main/java/be/lutske/leolegacy/interfaceadapter/rest/RecipeImportResource.java) | Provider-agnostic extraction interface, но REST resource управлява extraction + persistence; importFromImage е @Transactional |
| [07 OpenAI](https://github.com/luma-repositories/leo-by-lutske-and-maarten/blob/07-openai-refactor-to-clean-architecture/settings.gradle.kts) и [07 Anthropic](https://github.com/luma-repositories/leo-by-lutske-and-maarten/blob/07-anthropic-refactor-to-clean-architecture/settings.gradle.kts) | Едно backend Gradle module, въпреки разделени packages |
| [07 Multiagent](https://github.com/luma-repositories/leo-by-lutske-and-maarten/blob/07-multiagent-refactor-to-clean-architecture-20261007/settings.gradle.kts) | Explicit core domain и usecases modules |
| [09-real-clean-arch](https://github.com/luma-repositories/leo-by-lutske-and-maarten/blob/09-real-clean-arch/settings.gradle.kts) | Отделни core, ports, usecases, infrastructure, configuration и validation modules |

Проверката е на избрани source files, не пълен build или количествена оценка на оригинала. Framework-independent domain може пак да е обвързан с relational schema, ако model и invariants следват таблиците вместо бизнес понятията. Виж [Design Debt](../../../spring/architecture/strategic-ddd/design-debt/README.md).

## Our adaptation

Вместо голямо второ приложение правим малка recipe import/publication лаборатория: [core](lab/core/pom.xml), [AI adapters](lab/adapter-ai/pom.xml), [JDBC adapter](lab/adapter-jdbc/pom.xml), [composition/verification](lab/verification/pom.xml). Domain не зависи от ORM, web или model framework. Independent tests проверяват не само structure, но и реално поведение. Архитектурният критерий е избраната граница; не всяко директно repository извикване е грешка в малък CRUD.

Не дублираме [Hexagonal Architecture](../../../spring/architecture/hexagonal-architecture/README.md). Тук добавяме specific AI dependency, validation, transaction и trusted test concerns.
