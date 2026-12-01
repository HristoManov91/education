# Spring Configuration & DI — practical exercises

[Chapter](06-CONFIGURATION-AND-DI.md) · [Tests](src/test/java/bg/hristomanov/education/configuration/ConfigurationContractsTest.java).

1. Run the tests. Explain why the profile produces one stage but two map keys. Add a profile-specific required security setting to an isolated local exercise and choose fail-closed validation; do not make auth depend on an optional list.
2. Change CLI page size to an invalid value and observe startup rejection. Explain when to use @Value, Environment, @ConfigurationProperties, and validated immutable record.
3. Predict list order, qualifier-filtered list, single primary, named map and alias-selected bean. Explain why alias-qualified report wins over primary validate, and why @Order does not define singleton creation order.
4. Remove @Primary in a private local variant, observe ambiguity, then resolve explicitly. What is the correct difference between alias and replacing a definition in a test?
5. Compare full, lite-bad, lite-good identities. Imagine the resource is HikariDataSource or an HTTP connection pool: who closes every object? Why is parameter injection a safer default?
6. Design a migration checklist from Boot 2.7 through Boot 3 to Boot 4; identify javax.sql vs jakarta.persistence and actual database regression gates.
7. For PostgreSQL17 and Oracle19c choose connection and statement cache settings by driver, not MySQL flags. Explain when provider_disables_autocommit is valid and why Oracle read consistency is not PG SSI.
8. Explain build-time enhancement vs Spring LTW vs AOP. Plan a separate process test of an unenhanced class if instrumentation is truly needed; don't claim it was executed.

Self-check: high-priority list replaces, map merges; alias and definition override differ; primary does not filter collections; lite direct call creates a second instance; a successful context does not prove database compatibility or weaving. Source review and CI do not mark personal learning complete.
