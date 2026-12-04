# ACA-03 · Compile-time module boundaries и ArchUnit

P1 · [Maarten Vandeperre & Lutske van der Meer — AI without spaghetti: Clean architecture in the age of AI](https://www.youtube.com/watch?v=E--oDq3X74E), 23:02–25:40, 27:00–30:06, 39:00–42:45. Пакети в един Gradle/Maven module не налагат compile classpath isolation. Истински отделни artifacts ограничават imports чрез dependency graph. Не е необходим отделен deployable service за всеки module.

```mermaid
flowchart TD
  W["verification: composition + independent tests"] --> A["adapter-ai"]
  W --> J["adapter-jdbc"]
  W --> C["core"]
  A --> C
  J --> C
```

[Reactor POM](lab/pom.xml), [core POM](lab/core/pom.xml), [AI POM](lab/adapter-ai/pom.xml), [JDBC POM](lab/adapter-jdbc/pom.xml), [verification POM](lab/verification/pom.xml). Java 25; core has only test-scoped JUnit dependency; AI and JDBC adapters depend on core but not each other. Composition root is in verification module. New lab stays isolated from the main Education reactor, runs via dedicated CI.

Важна подробност от лекцията: JDK library също може да създаде infrastructure coupling. File system, sockets или JDBC в domain не стават чист бизнес модел само защото не изискват външна Maven dependency. Нашият rule explicitly rejects core dependencies on java.io, java.nio.file, java.net, java.sql, javax.sql. Това не е формално доказателство за pure functions или пълна sandbox проверка.

[ArchitectureBoundaryTest](lab/verification/src/test/java/bg/hristomanov/education/cleanai/verification/ArchitectureBoundaryTest.java) (ArchUnit 1.5.1) imports actual production classes with tests excluded; confirms key classes present, checks core/domain, infrastructure effects and adapter isolation. Negative fixtures are imported separately, not deployed: framework leak into domain, file-system dependency into domain, JDBC dependency into AI. Same rules must reject them with expected offending class. A JDK compiler test accepts a class referring to Recipe with only core classpath and rejects a ChatClient import with the expected missing-package diagnostic. This supplements actual Maven module build, not a second fake build system.

Trade-off: module boundaries add configuration/versioning/assembly overhead. Start with meaningful business/technology boundaries, avoid twenty empty layers for trivial apps. Jakarta standards may ease runtime replacement but still require behavioral and deployment validation. See [canonical Hexagonal module](../../../spring/architecture/hexagonal-architecture/README.md) and [ArchUnit/Taikai](../../../spring/testing/ai-assisted-testing/06-ARCHITECTURE-TESTING-TAIKAI.md).
