# Практическо разширение — собствен MCP server с контролирани бизнес операции (AI-S52, P1)

За Java/Spring backend разработчик, който вече има service слой. Започни от [AA-10](../../10-MCP-A2A.md), [AA-12](../../12-MCP-MODERN.md) и [AS-05](../../../security/05-TOOL-AUTHORIZATION.md). Този tutorial обединява наличните знания, без нов Maven модул.

## 1. Казус и root cause

Двама служители имат отделни документи. Искаме клиент с AI интерфейс да показва кратък списък от собствените документи и при разрешение да променя заглавие. В обикновения REST интерфейс вече има бизнес права. Наивният подход е автоматично да публикуваме целия service като инструменти и да считаме login или описанието на инструмент за достатъчна защита. Изглежда евтино, но разширява достъпа и резултатите без отделен контракт. Документът не трябва да се разкрива само защото клиентът може да го идентифицира. Нито една инструкция на модела не замества проверката на собствеността.

Решението е малка MCP адаптация към същия контролиран бизнес слой. Протоколът е интерфейс, не отделна система за бизнес права. Грешно е да оценяваме успеха само чрез естествения отговор на асистента; проверяваме данните и ефектите независимо.

```mermaid
flowchart TD
 C[Локален MCP client] -->|HTTP + fixture access token| S[Spring Security resource server]
 S -->|проверена identity + базов scope| T[DocumentTools]
 S -->|невалидна identity| D[Отказ]
 T -->|доверен actor + типизирани параметри| B[DocumentService]
 B -->|scope + собственост + валидност| R[Кратка проекция / локална промяна + audit]
 B -->|без право или невалидни данни| N[Без промяна]
```

Диаграмата е наша адаптация, не слайд на лектора. Сървърът в тестовете слуша само на loopback. Няма външни API/LLM, реални документи, реален IdP или клиентски credentials.

## 2. Какво вземаме от лекцията и какво уточняваме

| Интервал (прибл.) | Авторски пример или идея | Инженерен извод и място |
| --- | --- | --- |
| 03:38–11:32 | Модел, контекст, tools, workflow; добавяне на пресни данни | Избери най-простия нужен слой; [first principles](../../first-principles/README.md), RAG не е authorization. |
| 11:34–19:40 | Информационни и действащи tools; контекст и token cost | Кратки ясни схеми, ограничени резултати; [SME](../../../evaluation/skills-mcp/README.md) за реални сравнителни оценки. Цените и процентите от лекцията са исторически авторски примери, не измервания от нашия lab. |
| 19:43–23:35 | Общ преносим MCP интерфейс вместо повторение на интеграции | MCP адаптира бизнес capability; локална библиотека или REST може да е по-просто. Не дублираме [AA-18](../../18-CURATED-GRAPHQL-MCP.md) и [AA-21](../../21-AGENT-READY-API.md). |
| 24:38–29:51 | Tools, resources, prompts; STDIO, SSE, Streamable HTTP | Разграничаваме предназначение и версия; [AA-12](../../12-MCP-MODERN.md). |
| 29:55–32:26 | Account-bound OAuth за private context | Това е концептуално обяснение, не завършен защитен live demo. [AS-14](../../../security/14-MCP-CIMD.md) притежава OAuth discovery и resource binding. |
| 32:46–36:46 | Spring annotations, тестове и Inspector | Java/Spring unit тестове плюс wire проверка; Inspector е допълнителен ръчен инструмент, не заместител на CI. |
| 36:51–48:09 | DVaaS: локален статичен tool, resource, публичен connector | Първият tool връща фиксирани видеа; промененият параметризиран пример не проработва в Inspector (~44:24–45:08), resource е показан, публичният connector е авторска демонстрация. Не твърдим, че сме изпълнили оригинала. |

### Кога кой интерфейс?

| Избор | Кога | Кога не | Полза / цена и доказателство |
| --- | --- | --- | --- |
| Typed local service или `@Tool` | Един Java процес и ограничени клиенти | Независими разнородни MCP клиенти | Без допълнителен transport; повторно интегриране при други процеси. [AS-05](../../../security/05-TOOL-AUTHORIZATION.md) има директни adapter tests. |
| MCP tool | Нужен е контролиран read или бизнес ефект с параметри | Данните вече са част от приложния контекст или операцията е прекалено широка | Стандартизация и discovery срещу schema/context cost, network и version lifecycle. Нашият wire test доказва локалното извикване без LLM. |
| MCP resource | Контекст, идентифициран с URI, например одобрен справочник | Не го използвай като неограничен файлов/DB достъп | Повторна употреба; проверка на права и freshness. Resource може да е динамичен, не само статичен. Съществуващ [AA-14](../../14-MCP-APPS.md) има resource evidence; тук няма нов resource handler. |
| MCP prompt | Повторяем шаблон за потребителски workflow | Когато търсим средство за enforcement | Последователни взаимодействия, но не права, validation или доказателство за намерение. Архитектурна бележка, без нов prompt runtime. |

Моделът може да предложи tool; host/client решава как да изпълни допустимите операции. Спецификацията описва типични interaction модели, не задължителен UI. Избираме `@McpTool` за малък, изричен contract. `@McpToolParam` описва параметрите; описанието и JSON Schema не заместват runtime validation. Използването на прогресивно discovery може да намали размер на изпращаните схеми, но не гарантира качество или разрешение; сравнявай с измерени usage и tool-selection eval, не с байтове като заместител на tokens.

### Transport

STDIO е локален процес с OS права; Streamable HTTP е за отделни клиенти, с отделни authentication, network и availability разходи. Старият HTTP+SSE transport е legacy; SSE може да е формат за streaming отговор и не е синоним на legacy transport. Лекцията предхожда ревизията 2026-07-28. Spring AI 2.1.0 `STATELESS` и `MODERN` не означават еднакъв wire protocol; сравни [съществуващия Spring Migration тест](src/test/java/edu/mcp/SpringMigrationTest.java). Не добавяй transport, ако typed Java port е достатъчен.

## 3. Good решение: от authentication до бизнес ефект

- Съществуващата Spring Security конфигурация валидира JWT подпис, issuer, срок и точен audience; HTTP слой изисква reports.read. PRM рекламира read/write scopes, но не предоставя права сам по себе си. Доверената resource identity не се извежда от клиентския адрес.
- `DocumentTools` взима subject и authorities от проверения `JwtAuthenticationToken`, не от model arguments. Тестовата конфигурация е синхронна; при async/distributed обработка пропагирай контекста изрично. Не копирай тестовия JWT issuer/keys, loopback HTTP или CSRF настройка във browser приложение.
- [DocumentService](src/main/java/edu/mcp/DocumentService.java) филтрира собствени документи преди проекцията; лимитът е 1–5. Моделът получава само идентификатор и заглавие, не самия вътрешен запис.
- За `rename_my_document` базовият read scope не стига: service изисква write scope и проверява собствеността. Входът се валидира преди ефект. Не размразяваме tenant context, не излагаме универсални операции. Статусът DENIED е локален бизнес резултат, не HTTP 403 и не протоколна грешка; клиента трябва да го разпознава. При повторно същото заглавие не се създава нов локален audit запис. Не правим обща претенция за идемпотентност при конкуриращи се промени.
- Одобрението на реални чувствителни промени е отделно от правото за изпълнение. Прочети [AA-08](../../08-DURABLE-WORKFLOWS.md) и [AS-07](../../../security/07-GUARDRAILS-APPROVAL.md); тук няма реален approval workflow.

**Decision contract:** използвай явни capabilities + trusted actor + service guard за private данни и контролирани промени; ако не е нужно AI да променя данни, остави read-only MCP, а write — в обикновения UI. Печелим по-малки резултати, ясна отговорност и тестируеми права; губим време за отделен contract, scope lifecycle, тестове, наблюдение и съвместимост. HTTP само по себе си добавя latency; не твърдим конкретно ускорение. Не използвай общ admin credential за user-facing MCP. За публични справки без private state опрости бизнес ownership логиката, но не пропускай необходимата транспортна граница и quotas.

## 4. README → код → доказателство

| Requirement | Код | Тест |
| --- | --- | --- |
| Базова JWT/resource metadata интеграция | [Spring конфигурация](src/test/java/edu/mcp/SpringMigrationTest.java) | actualSignedJwtIssuerAudienceExpiryScopeAndMetadata (съществуващ) |
| Реален annotated tool през Modern HTTP | [DocumentTools](src/test/java/edu/mcp/SpringMigrationTest.java) | securedDocumentToolUsesVerifiedActorAndBusinessPolicy |
| Scope, owner, projection и validation | [DocumentService](src/main/java/edu/mcp/DocumentService.java) | [DocumentServiceTest](src/test/java/edu/mcp/DocumentServiceTest.java) |
| Преди/след и audit без външен ефект | DocumentService | writeRequiresScopeAndOwnershipBeforeEffect, invalidInputLeavesStateUnchanged |

В [SPECIFICATION](SPECIFICATION.md) са очакваните контракти, а [CI](../../../../.github/workflows/modern-mcp.yml) проверява точните именувани тестове. Setup: JDK25, Maven, достъп до Maven dependencies; съществуващите версии Boot 4.2.0 / Spring AI 2.1.0 / Java SDK 2.2.0 от [pom.xml](pom.xml). От директорията на lab:

```bash
mvn -B --no-transfer-progress -Dtest=DocumentServiceTest,SpringMigrationTest test
```

Очакване: JUnit изпълнява 3 domain и 3 Spring тестови метода; новият wire тест използва локален случаен порт, който се затваря след теста. За целия lab: `mvn -B --no-transfer-progress clean test`. На етапа на създаване на PR няма локално изпълнение (JRE21, няма Maven/JDK25). Резултат се признава след CI. Допълнителен ръчен преглед на собствен локален учебен сървър чрез [MCP Inspector](https://modelcontextprotocol.io/docs/tools/inspector) може да потвърди списък на tools и description/schema; не е изпълнен тук. Използвай проверена версия на инструмента, локални синтетични данни и затвори процесите след работа. Не е необходим LLM или live public endpoint.

## 5. Production checklist и ограничения

- Започни с конкретното потребителско намерение и минимален набор capabilities; не публикувай цялото REST API автоматично.
- Отдели resource metadata, token identity, scope и object authorization; при multi-tenant система проверявай trusted tenant + owner, не само subject. Повтори проверката при извършване на ефекта.
- Валидирай семантичните параметри и ограничи резултата; описанията не са security policy.
- За реални операции добави transactional audit, idempotency/reconciliation, контрол на конкурентните промени, безопасни error responses и независими тестове.
- Измервай реални latency, tool success, usage и отказани effects; не копирай исторически цени или проценти.
- In-memory fixture е с фиксиран issuer/двама synthetic users, без persistent audit, multi-tenant storage, TLS, browser OAuth, refresh/revocation, registration или production deployment. PostgreSQL/Oracle не са използвани тук; за persistent permissions/audit се използват съществуващите DB материали, не правим претенция за engine parity.
- Ако единствената нужда е вътрешен Java call, не добавяй MCP. Ако няколко клиенти използват едни и същи бизнес capabilities — тесен MCP adapter има смисъл. Ако операцията е чувствителна, предпочети read-only и отделно одобрено изпълнение.

## Оригинални източници

- [Dan Vega — JavaOne 2026](https://www.youtube.com/watch?v=1LnpBJ6TLLc) и [официална страница](https://www.danvega.dev/speaking/javaone-2026-building-securing-mcp-servers-java). Предоставен auto-generated SRT: 90 050 bytes/chars, 1314 cues, 00:00:04.600–00:48:09.948, прочетен 2026-12-15. Без препечатване на SRT.
- [DVaaS README](https://github.com/danvega/dvaas/blob/master/README.md), [POM](https://github.com/danvega/dvaas/blob/master/pom.xml), [YouTubeTools](https://github.com/danvega/dvaas/blob/master/src/main/java/dev/danvega/dvaas/tools/youtube/YouTubeTools.java): прегледани като по-късна mutable master версия; README описва по-стар Java24/Boot3.5.5/Spring AI1.1 milestone, POM към проверката е Java26/Boot4.1.0/Spring AI2.0.0. Не отъждествяваме тези версии със сценичното demo.
- [MCP 2026-07-28 tools](https://modelcontextprotocol.io/specification/2026-07-28/server/tools), [resources](https://modelcontextprotocol.io/specification/2026-07-28/server/resources), [prompts](https://modelcontextprotocol.io/specification/2026-07-28/server/prompts), [authorization](https://modelcontextprotocol.io/specification/2026-07-28/basic/authorization).
- [Spring AI 2.1 MCP Server starter](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-server-boot-starter-docs.html): HTTP transport не конфигурира автоматично authentication/authorization.
- [Daniel Garnier-Moiroux, Spring blog — Securing MCP Servers](https://spring.io/blog/2025/09/30/spring-ai-mcp-server-security/) — исторически материал за 1.1.x, не конфигурационен рецепт за 2.1.

Оригиналното видео не е гледано директно; използвани са транскриптът, страницата на автора, избран код и официалните референции. Не е изпълнен оригиналният DVaaS проект; независими синтетични примери, проверката на build е отделна.
