# P1 · SEC-01 / A10 — Fail-closed при проверка на права

> Java 25 · съществуващ Spring Boot 4.1.1 module · JUnit unit lab без нови зависимости, network calls или публичен endpoint.
> [SEC curriculum и OWASP map](../SECURITY-CURRICULUM.md). В оригиналната лекция Soroosh Khodami (~28–31 min) дава примери с повторно предоставен телефонен номер и изтекъл домейн. Следващият permission-service казус е **наше допълнение**, по официалната OWASP A10:2025 и Authorization Cheat Sheet, не транскрипция на demo.

## 1. Вход: операцията по одобряване изглежда разрешена

Потребителят е автентикиран и има роля REVIEWER. Записът е негов, но е необходима и актуална бизнес проверка от permission service. При нормална работа се получава ALLOW или DENY. Какво правим при липсващ отговор, timeout, невалидно решение или cancellation? Ако ги приемем за „няма забрана“, можем да позволим неразрешен write.

Това са три различни състояния, които не бива да се свиват до Boolean без ясно дефинирана семантика: **разрешено, отказано, неизвестно/недостъпно**. Unknown не е DENY като диагноза, но и двете не разрешават protected операцията.

## 2. Bad → root cause → good

Антипатерни за code review (не са активни endpoint-и):
- Permission response е nullable, а fallback по подразбиране е „разреши“.
- Catch-all преобразува downstream exception в успешен резултат.
- След timeout frontend показва „успех“, въпреки че backend няма валидно решение.

Причината е смесване на policy result с transport availability. Решението е изричен contract и positive authorization преди side effect. [RecordAccessPolicy.java](src/main/java/bg/hristomanov/education/threatmodel/RecordAccessPolicy.java) проверява authenticated principal, ownership и role; след това [PermissionApprovalService.java](src/main/java/bg/hristomanov/education/threatmodel/PermissionApprovalService.java) изисква изричен ALLOW от lookup. Няма „временно разрешаване“, за да избегнем support ticket.

```text
verified principal + ownership + reviewer role
    → permission lookup
        ALLOW → invoke writer → APPROVED (само ако writer приключи успешно)
        DENY  → DENIED; no write
        null / IO failure / timeout → PERMISSION_UNAVAILABLE; no write
        interruption / unexpected error → propagate; no write from lookup stage
```

| Състояние | Резултат в lab | Примерен HTTP contract (не е реализиран тук) |
| --- | --- | --- |
| Missing authentication | DENIED при директно извикване на domain service | 401 от security filter за неавтентикирана заявка |
| Known policy denial | DENIED | 403; или обмислено 404 за скриване на existence |
| Missing/invalid decision or known downstream outage | PERMISSION_UNAVAILABLE | 503, generic problem detail |
| Explicit allow + successful writer | APPROVED | 2xx според operation contract |
| Unexpected bug | Exception propagates | 500, без stack trace/PII към client |
| Interruption | Checked interruption propagates | Caller обработва cancellation; не обещава успешен HTTP response |

Адаптерът е отговорен за timeout budget, mapping на malformed responses и exception types; тестът симулира тези граници чрез интерфейс. Не ловим Throwable, не превръщаме всички грешки в DENY и не подменяме interruption. Ако caller прихване interruption без да го предаде нататък, трябва да възстанови interrupt status според неговия contract.

## 3. README → код → доказателство

| Файл | Какво доказва |
| --- | --- |
| [PermissionApprovalService.java](src/main/java/bg/hristomanov/education/threatmodel/PermissionApprovalService.java) | Единствено ALLOW води до writer, след local policy |
| [PermissionApprovalServiceTest.java](src/test/java/bg/hristomanov/education/threatmodel/PermissionApprovalServiceTest.java) | 9 тестови метода: ALLOW/identity binding, DENY, null, timeout, IO failure, missing/foreign actor and wrong role, runtime exception, interruption, write failure |
| [RecordAccessPolicyTest.java](src/test/java/bg/hristomanov/education/threatmodel/RecordAccessPolicyTest.java) | Локална ownership/role проверка |
| [ThreatModelHttpTest.java](src/test/java/bg/hristomanov/education/threatmodel/ThreatModelHttpTest.java) | Съществуващ HTTP lab за 401/403/200, spoofing и CSRF; **не** HTTP proof за permission outage |

```bash
mvn -pl spring/security/threat-modeling -Dtest=PermissionApprovalServiceTest test
mvn -pl spring/security/threat-modeling test
```

Тестовете наблюдават не само result, а **реалните извиквания на fake writer**. За локално доказателство: временно премахни изискването за ALLOW в изолирания lab и провери, че negative tests стават червени; възстанови кода. Не променяй production policy. Fake writer не е база данни; exception при write не доказва, че реалният side effect е върнат назад.

## 4. Production mapping и граници

- Извърши проверката за точния actor, resource, action и tenant. Провереният principal не идва от свободен header.
- Задай timeout budget и bounded retry само за подходящи idempotent проверки; при отворен circuit няма автоматично ALLOW. Cache е отделно решение: freshness, revocation и scope трябва да са доказани, не fallback към произволно stale permission.
- HTTP mapping: известен отказ 403, временна недостъпност 503, неочакван дефект 500. Логни безопасно reason category, correlation ID, policy version и latency; не токени или чувствителен payload. SEC-06 ще добави detection.
- За PostgreSQL 17 и Oracle 19c принципът е един и същ: не стартирай неразрешен write; ако бизнес операцията има няколко стъпки, изисквай транзакционна атомарност и отделни rollback тестове. SQL и lock semantics при конкурентен update се проверяват отделно по engine. Виж [Database engineering](../../../database/README.md) и [Transaction labs](../../../database/transaction-labs/README.md). Този пример няма DB driver и не заявява engine-specific тестове.
- При distributed policy lookup има риск от time-of-check/time-of-use. Този lab не доказва, че правото не може да бъде отнето между lookup и write. При високи рискове обмисли atomically enforceable local invariant, policy version/precondition, transactional authorization при същия store или компенсиращ workflow с документирана семантика. Не задържай DB connection/lock през бавен remote lookup без обоснован design.

## 5. Decision contract и изход

| Въпрос | Отговор |
| --- | --- |
| Проблем | Unknown permission се приема за allow, или outage се скрива като success |
| Кога | За protected writes, чувствителни reads, admin actions и tenant boundaries |
| Кога НЕ | Не прекъсвай несвързани публични операции заради permission outage; те имат собствен contract |
| Печалба | Безопасен отказ, ясна диагностика, тестируем invariant |
| Цена | При outage достъпността за защитени операции намалява; latency/availability зависят от policy service |
| По-просто | Използвай локална authoritative policy, ако няма нужда от remote lookup |
| Доказателство | Unit tests: само ALLOW + local policy стигат до writer; реален adapter/DB тест е следващо ниво |

**Mental model:** authorization е изрично положително доказателство, не липса на отрицателен сигнал. Failure-handling е част от security contract.

**Review checklist:** идентичност от trusted context? exact resource/action/tenant? explicit allow? null/timeout/cancel? no side effects on denial? generic errors? alerting? transaction rollback? stale policy/revocation? negative tests?

## Оригинални източници

- [Soroosh Khodami — оригинална лекция](https://www.youtube.com/watch?v=Upd5ZqUn1qY), SRT ~28–31 min; lifecycle на идентификаторите.
- [OWASP A10:2025](https://top10.owasp.org/2025/A10_2025-Mishandling_of_Exceptional_Conditions/) — CWE-636, CWE-209, rollback/resource handling.
- [OWASP Authorization Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html) — deny by default, safe exit on failure.
- [OWASP Error Handling Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Error_Handling_Cheat_Sheet.html).
- [Spring Security authorization architecture](https://docs.spring.io/spring-security/reference/servlet/authorization/architecture.html); [JDK 25 TimeoutException](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/TimeoutException.html).
