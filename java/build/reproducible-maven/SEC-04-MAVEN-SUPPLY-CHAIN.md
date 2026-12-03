# P1 · SEC-04 — Maven Software Supply Chain Security

> [Лекция](https://www.youtube.com/watch?v=Upd5ZqUn1qY), ~1:46–2:31: dependency confusion, typosquatting, Enforcer, pinned versions, repository filtering, cool-down, analysis/firewall. Java 25 baseline; standalone Maven fixture, Maven Enforcer 3.7.0 (explicit pinned lab version, not claim of latest).

## Вход: вътрешна библиотека, публично repository
Разработчик копира dependency snippet. Maven разрешава transitive graph, plugins и repositories според effective POM/settings; координатите не удостоверяват издателя. Dependency confusion е риск от collision/misrouting между internal и public namespaces; typosquatting — подобно име. Не публикуваме или изтегляме вредни packages. 
Bad: arbitrary repos, ranges/LATEST/SNAPSHOT в release, auto-update без review, checksum от същия недоверен източник. Good: approved repository manager, exclusive internal namespace routing, pinned versions and plugins, trusted source/identity, audit/immutable releases. Pinning ≠ artifact authenticity; checksum ≠ signer; BOM ≠ lockfile for every dependency/plugin resolution. 
- Maven 3.9.x Resolver 1.x vs Maven 4/Resolver 2.x: remote repository filtering has version-specific enablement and prefix/groupId filter files. With no filter input a filter may not restrict a repository. Review effective settings and resolver docs for exact version. Prefer server-side repository routing + CI egress allowlist as authoritative control; Enforcer may run **after** some resolution, does not stop download/execution of all plugins/extensions. BannedRepositories sees effective session/mirrors, not every original POM URL.
- Cool-down: wait for review of newly published versions when risk allows; urgent security fixes use explicit exception. Artifact immutability and quarantine at proxy, provenance/signature verification, SCA/SBOM and dependency usage review complement each other. Do not remove reflective/service-loaded dependencies solely on dependency:analyze warning. 
- Maven `dependencyManagement` pins selected versions and mediates but doesn't add dependencies; review `dependency:tree`, effective POM/settings, build plugin versions and packaged runtime BOM. For Gradle/npm lockfiles use ecosystem-specific guidance; Maven is not npm.

## Proof
[Standalone POM](../../../spring/security/engineering-labs/maven-policy/pom.xml), [script](../../../spring/security/engineering-labs/maven-policy/proof.sh). Not added to the main reactor. Real positive Maven validate + three negative cases; exit must be nonzero **and named Enforcer rule failed**, not merely network error. Real benign dependencies; banned artifact is fictional organization policy, not a vulnerability assertion. Negative repository is .invalid and executed offline with releases/snapshots disabled. Run only with trusted Maven settings.
```bash
bash spring/security/engineering-labs/maven-policy/proof.sh
```
| Control | Demonstration |
| --- | --- |
| banDynamicVersions | pinned version accepted; exact range rejected |
| bannedDependencies | intentional benign commons-io coordinate rejected |
| bannedRepositories | fictitious repository rejected in offline session |
| Mirror/namespace filtering | architecture/manual policy; no fake resolver security claim |

## Decision contract
Problem: uncontrolled dependency provenance/resolution. When: release builds, internal namespaces and regulated artifact delivery. Not enough: Enforcer alone is not a repository firewall; don't break dev SNAPSHOT workflow with blanket release policy. Gain: deterministic review and policy enforcement; cost: upgrades, exception process, proxy/egress maintenance. Simpler: one approved Maven mirror, reviewed dependency/plugin list, reproducible artifact. Proof: named failures in real Maven, separately verify routing at repository manager. Exit checklist: GAV source? repo routing? transitive/plugins? signatures? pinned version? immutable release? exception expiry?
 
## Оригинални източници
- [Soroosh Khodami — Devoxx 2026](https://www.youtube.com/watch?v=Upd5ZqUn1qY).
- [Enforcer rules](https://maven.apache.org/enforcer/enforcer-rules/), [banDynamicVersions](https://maven.apache.org/enforcer/enforcer-rules/banDynamicVersions.html), [bannedDependencies](https://maven.apache.org/enforcer/enforcer-rules/bannedDependencies.html), [bannedRepositories](https://maven.apache.org/enforcer/enforcer-rules/bannedRepositories.html).
- [Resolver remote repository filtering](https://maven.apache.org/resolver/remote-repository-filtering.html), [Maven mirror settings](https://maven.apache.org/guides/mini/guide-mirror-settings.html), [Maven dependency mechanism](https://maven.apache.org/guides/introduction/introduction-to-dependency-mechanism.html).
- [Reproducible builds](README.md), [Software gardening](SOFTWARE-GARDENING.md), [SBOM accuracy](../../../spring/testing/testcontainers/SBOM-ACCURACY.md).

## AE-GATE-05 — Compatibility and test-skip controls

[Build/API compatibility contracts](../../../ai/agentic-development/quality-gates/05-DEPENDENCY-API-COMPATIBILITY.md) supplement this dependency policy with isolated Enforcer skip checks and Java binary/source linkage controls. No global migration of build configuration.
