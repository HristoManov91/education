# P1 · Application Security & Software Supply Chain — SEC-01 → SEC-08

> Източник: [Soroosh Khodami — Write Java Code Like a Seasoned Hacker: 2026 Edition](https://www.youtube.com/watch?v=Upd5ZqUn1qY), предоставен английски auto-generated SRT (~2 h 47 min). Времето е приблизително по субтитрите. Това е защитно ориентирана учебна програма, не възпроизвеждане на атаките от сцената. Статистики и vendor claims не приемаме за независимо потвърдени. Не разполагаме с проверен оригинален demo repository; не приписваме нашия код на автора.

## Вход: защо едно „secure“ Spring приложение не е достатъчно

Имаме API за документи, отделна authorization услуга, PostgreSQL/Oracle, Redis, CI/CD и вътрешен Maven repository. Unit tests са зелени; security checks се правят при release. Но отказ на permission service, прекомерна DB роля, неподписан artifact или липсващи alerts могат да превърнат малък дефект в инцидент. Въпросът е не само „има ли CVE“, а **какъв контрол пази всяка граница и как доказваме, че отказва безопасно**.

Моделът от лекцията: prevent → detect → mitigate → remediate. AI ускорява както разработването, така и откриването на дефекти, но не отменя базовите security controls. DevSecOps е споделена отговорност на development, operations и security; хората, процесите и governance не се заменят с scanners.

## 1. Карта на лекцията и реализация

| Етап | Източник (прибл. по SRT) | Учебен резултат | Състояние / граници |
| --- | --- | --- | --- |
| SEC-01 · OWASP Top 10:2025 | 17–31 min: категории, exceptional conditions | Матрица risk → control → evidence; fail-closed permission lab | Реализиран код и тестове в [A10 lab](threat-modeling/FAIL-CLOSED-PERMISSIONS.md); CI се проверява в PR |
| SEC-02 · Defense in Depth | 4–15 min: последователни пропуски в различни компоненти | Изолирани DB runtime/migration permissions, bind parameters, Redis ACL, network segmentation | Backlog; PostgreSQL real tests, Oracle manual или real evidence само при наличен engine, CNI enforcement отделно |
| SEC-03 · Secure CI/CD | 32–51 min: four-eyes, shift-left, secrets, scanners | Security gates, untrusted PR isolation, scoped tokens, SAST/DAST/SCA/IaC decisions | Backlog; не активираме scanners и credentials глобално без review |
| SEC-04 · Maven Supply Chain | ~1:55–2:19: dependency provenance, version pinning, repository controls | Maven Enforcer tests, repository routing и immutability | Backlog; без malicious packages; Maven 3/4 version notes |
| SEC-05 · Signing & Verification | ~2:33, 2:39–2:46: signing demo | JDK 25 jarsigner, trusted signer + content coverage gate | Backlog; локални ephemeral keys; unsigned/tampered/untrusted negative cases |
| SEC-06 · Detection & Alerting | ~1:20–1:32: detection patterns, correlation, SIEM | Structured audit, time-window tests, bounded state, privacy | Backlog; локални synthetic events, SIEM optional |
| SEC-07 · Vulnerability Management | ~2:20–2:39: inventory, scanning, reachability, prioritization | SBOM/release identity, triage, EPSS/KEV/VEX | Backlog; EPSS/KEV като допълнителни официални източници, не приписани на лектора; без автоматична risk acceptance |
| SEC-08 · AI & Cloud Posture | ~52–73 min, ~1:33–1:45: AI-assisted development, posture | Разширяване на AI security, attack-surface decisions, финален evidence audit | Backlog; vendor-neutral notes, без claims за реален cloud scan |

Всички осем учебни глави са реализирани; CI резултатите се проверяват на точния PR head, а manual сценариите остават отделно обозначени. Не е пълен security audit на целия repository. P1 е приоритет за Senior backend; P2 е инфраструктурно/архитектурно продължение. Java 25 и Spring Boot 4.x са базата на Education, не твърдение за точната версия на сцената.

## Изпълнение и граници на доказателствата

- [Целеви SEC CI](../../.github/workflows/security-engineering.yml): 24 нови Java unit test метода, 8 synthetic Python gate tests, JDK CLI signature, Maven Enforcer и реален Redis ACL.
- [PG17 CI](../../.github/workflows/vlad-sql-labs.yml): 5 нови real PostgreSQL IT, със задължителен report и без skipped tests.
- [NotebookLM и active recall](SECURITY-NOTEBOOKLM.md): въпроси и production capstone.
- Няма заявка за реално Oracle/NetworkPolicy enforcement, live scanner/Dependency-Track/SIEM или cloud tooling; тези проверки са ръчни. Не бъркаме PASS на fixture с доказателство за production security.

## 2. SEC-01 — OWASP Top 10:2025: риск, защита, проверка

[Официалният OWASP Top 10:2025](https://top10.owasp.org/2025/) е awareness документ, не сертификат за сигурност и не изчерпателен checklist. Не бъркаме web Top 10 с API Top 10:2023, ASVS или AI Top 10. Използваме точните идентификатори на **2025**; A03 и A10 са новите категории, а A08 има различен фокус от A03.

| Категория | Въпрос за code review | Съществуващ материал / evidence | Какво остава |
| --- | --- | --- | --- |
| A01 Broken Access Control | Проверяваме ли собствеността и действието, независимо от ролята и gateway? | [STRIDE HTTP lab](threat-modeling/README.md) — object ownership, role, CSRF, spoofed header; [BFF/OAuth](bootiful-security/OAUTH2-BFF-MCP.md) | Реални tenant/DB policies, downstream token trust |
| A02 Security Misconfiguration | Кои endpoints, secrets, debug interfaces и мрежови граници са достъпни? | [Actuator controls](bootiful-security/README.md#management-endpoints-actuator-accessexposureauthorization), [Kubernetes](../../infrastructure/kubernetes/README.md), [image hardening](../testing/testcontainers/JAVA-IMAGE-HARDENING.md) | Environment-specific exposure, CNI network proof; [SEC-02](SEC-02-DEFENSE-IN-DEPTH.md)/[SEC-03](SEC-03-DEVSECOPS.md) |
| A03 Software Supply Chain Failures | Как се удостоверява произходът на artifact и кой контролира dependencies/build? | [Reproducible Maven](../../java/build/reproducible-maven/README.md), [Software Gardening](../../java/build/reproducible-maven/SOFTWARE-GARDENING.md), [SBOM accuracy](../testing/testcontainers/SBOM-ACCURACY.md) | [SEC-03](SEC-03-DEVSECOPS.md), [SEC-04](../../java/build/reproducible-maven/SEC-04-MAVEN-SUPPLY-CHAIN.md), [SEC-05](../../java/build/reproducible-maven/SEC-05-JAR-SIGNING.md), [SEC-07](SEC-07-VULNERABILITY-MANAGEMENT.md); live scanner/routing остава manual |
| A04 Cryptographic Failures | Кое е криптиране, кое signature, кое hashing? Къде са ключовете и rotation? | [Bootiful password hashes](bootiful-security/README.md), [TLS/crypto](post-quantum-cryptography/README.md), [OAuth token validation](bootiful-security/OAUTH2-BFF-MCP.md) | Не слагай sensitive PII в signed-only JWT; production KMS/key lifecycle не е доказан |
| A05 Injection | Потребителските данни остават ли данни, а не SQL/HTML/команди? | [QueryDSL & bind parameters](../../persistence/specification-querydsl/VM-17-PAGE-SLICE-COUNT.md) — SQL input correctness; [SSRF boundary](../boot4/05-OBSERVABILITY-SECURITY-JVM.md) — свързан риск при URL input, не синоним на injection | [SEC-02 DB privileges](SEC-02-DEFENSE-IN-DEPTH.md); output encoding, path validation и command avoidance изискват отделни проверки |
| A06 Insecure Design | Моделирани ли са бизнес злоупотреби, lifecycle и trust boundaries? | [STRIDE](threat-modeling/README.md), [System Design — failure and operations](../../system-design/05-FAILURE-AND-OPERATIONS.md) | Recovery lifecycle, rate limits и сценарии при смяна на ownership |
| A07 Authentication Failures | Как доказваме identity, password hashing, MFA и recovery? | [Bootiful Security](bootiful-security/README.md), [OAuth/BFF](bootiful-security/OAUTH2-BFF-MCP.md) | Реален IdP и revocation/recovery tests; не разчитаме само на client storage |
| A08 Software or Data Integrity Failures | Проверяваме ли trust boundary за binary/data payload, а не само формата? | [Deserialization invariants](../../java/language/data-oriented-programming/DESERIALIZATION-AND-ENCAPSULATION.md), [Reproducible Builds](../../java/build/reproducible-maven/README.md) | [SEC-05 trusted artifact integrity](../../java/build/reproducible-maven/SEC-05-JAR-SIGNING.md); reproducibility ≠ authenticity |
| A09 Security Logging & Alerting Failures | Има ли безопасни audit events, actionable alerts и response owner? | [Observability](../observability/otel-agent-demo/README.md), [STRIDE — Repudiation gap](threat-modeling/README.md) | [SEC-06](SEC-06-DETECTION-ALERTING.md): unit detector; durable audit, alert delivery и SIEM остават manual |
| A10 Mishandling of Exceptional Conditions | При null/timeout/revocation/partial failure какво прави authorization и бизнес операцията? | [Fail-closed lab](threat-modeling/FAIL-CLOSED-PERMISSIONS.md), [Fault Tolerance](../reliability/fault-tolerance/README.md) | Real HTTP adapter, DB rollback и recovery lifecycle tests остават извън новия unit lab |

Категорията е класификация на риска, не един test = цяла категория. Някои контроли покриват повече от една категория. Изрично различаваме **код/тестове, manual runbook и backlog**. Този индекс не заявява пълно OWASP покритие.

## 3. Изход и decision contract

- Проблем: фрагментиран security review, при който зелен scanner заменя проверката на бизнес и инфраструктурни граници.
- Кога: нови услуги, промени в authorization, dependency/release процес, cloud конфигурация; review след инцидент.
- Кога НЕ: не използвай Top 10 като единствена acceptance/compliance проверка, нито задължавай всеки toy lab да инсталира SIEM и cloud tooling.
- Печалба: общ език, търсими материали, конкретни negative tests; цена: поддръжка, false positives, gate latency, operational cost.
- По-просто: започни с trust boundaries, OWASP category, един owner, един положителен и един отрицателен тест за всеки съществен риск.
- Доказателство: от root изпълни `mvn -pl spring/security/threat-modeling test`; SEC-01 добавя unit tests за **липса на protected write при неизяснено право**. Не представлява penetration test.

**Практическо упражнение:** за API за одобряване на документ начертай user → API → policy service → DB → audit; за всяка граница посочи identity, owner, очакван отказ, тест, сигнал при инцидент. Разгледай recovery след пренасочен телефон или изтекъл домейн — вторият собственик на идентификатора не е непременно първоначалният account owner. Не допускай безусловно reset само по този факт.

## Оригинални източници

- [Soroosh Khodami, Devoxx 2026 — оригиналното видео](https://www.youtube.com/watch?v=Upd5ZqUn1qY), предоставен SRT; особено 17–31 min за OWASP и lifecycle examples.
- [OWASP Top 10:2025 — Introduction / changes](https://top10.owasp.org/2025/0x00_2025-Introduction/) и [A10:2025](https://top10.owasp.org/2025/A10_2025-Mishandling_of_Exceptional_Conditions/).
- [OWASP Authorization Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html) и [Error Handling](https://cheatsheetseries.owasp.org/cheatsheets/Error_Handling_Cheat_Sheet.html).
- [Spring Security authorization architecture](https://docs.spring.io/spring-security/reference/servlet/authorization/architecture.html) — за Spring Security 7 проверявай съвместимостта с pinned версията в module POM.
- Допълнителните официални източници и специфични версии се регистрират в съответните SEC-02–08 материали.
