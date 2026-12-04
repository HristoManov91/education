# SA-HARNESS-00 · Version boundaries и security patch audit

**P1 · 2026-12-04.** Лекцията от октомври демонстрира API в развитие. Отделно проверихме GA release от 20.11.2026: Spring AI 2.0.3 и 2.1.0 съдържат поправките за 13 обявени CVE. Не приписваме всички CVE на всеки модул: reachability зависи от използваните компоненти и конфигурация.

| Линия | Решение |
| --- | --- |
| [AA-01–11](../lab/pom.xml), [AI Security](../../security/lab/pom.xml), [opt-in live evals](../../evaluation/live/pom.xml) | 2.0.1 → 2.0.3, Boot 4.1.1 остава |
| [Core harness](lab/pom.xml) | BOM 2.1.0, Boot 4.2.0, Java 25 |
| [Community](community-lab/pom.xml) | Agent Utils 0.14.0, Spring AI 2.1.0 |
| [Preview](preview-lab/pom.xml) | Spring AI Agent 0.8.0, Spring AI 2.1.0 |
| [Semantic caching](../../../spring/ai/semantic-caching/README.md) | Pure educational lab: няма реална Spring AI зависимост; production guidance е актуализирана |

Release: CVE-2026-59336, -59337, -59338, -59339, -59340, -59344, -59345, -59348, -59361, -59369, -59415, -59417, -59442. Особено важни са prompt/secret leakage в logs, uncontrolled recursion при филтри и regex, vector-store filter/tenant isolation и cross-user semantic-cache poisoning. Проверявай advisories за конкретния компонент, а не само версията на starter.

CVE-2026-59417: trusted `SemanticCacheScopeResolver` е задължителна security boundary за реалната Spring AI semantic-cache интеграция; tenant, user, permissions и версия на policy идват от authenticated server-side context, не от model/user text. Не cache-ваме, ако не можем безопасно да изчислим scope. Виж [отделния cache lesson](../../../spring/ai/semantic-caching/README.md).

CI разрешава реални зависимости чрез Maven dependency:list, после [version guard](audit/verify_dependencies.py) изисква всички намерени org.springframework.ai artifacts да са точно 2.0.3 или 2.1.0 според модула. Изисква и очаквания artifact, за да не мине празен отчет. Старите offline тестове се изпълняват, live evals само test-compile (без provider). Това е version regression guard, не пълен CVE/SBOM/SCA анализ или гаранция за production security.

**Източници:** [официален GA release](https://spring.io/blog/2026/11/20/spring-ai-2-1-0-GA-available-now/), [CVE-2026-59417](https://spring.io/security/cve-2026-59417/), [Spring AI v2.1.0](https://github.com/spring-projects/spring-ai/tree/v2.1.0).
