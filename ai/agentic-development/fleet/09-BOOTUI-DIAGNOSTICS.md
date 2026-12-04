# AE-FLEET-09 · BootUI, CLI and MCP local diagnostics

P2 · [Julien Dubois — 223 Pull Requests in 11 Days](https://www.youtube.com/watch?v=0A2jqCqSIjg), 01–03, 49:30–50. BootUI is a developer console, not production APM. Later repo includes local REST, MCP, CLI and framework adapters. Source checked 2026-12-04; distinguish current main (unreleased previews possible) from published versions. [BootUI docs](https://www.julien-dubois.com/boot-ui/) and [tag v1.14.0](https://github.com/jdubois/boot-ui/tree/v1.14.0).

## Isolated Spring lab
[Standalone POM](bootui-lab/pom.xml) pins published com.julien-dubois.bootui:bootui-spring-boot-starter:1.14.0, Spring Boot 4.1.0 (its tagged upstream build baseline), Java25. No dependency added to normal Education apps/reactor. Tiny synthetic MVC endpoint; no external DB/LLM credentials. Default OFF, prod OFF, dev explicitly ON with loopback bind, read-only=true, METADATA_ONLY, masking, remote/trusted-gateway OFF, GitHub/Copilot/Claude session panels disabled, MCP OFF until opt-in. Do not turn on remote access or use real secrets. Never rely only on profile naming; user-supplied ON can override upstream prod policy. Keep starter out of actual production artifact.

```bash
mvn -f ai/agentic-development/fleet/bootui-lab/pom.xml test
mvn -f ai/agentic-development/fleet/bootui-lab/pom.xml spring-boot:run -Dspring-boot.run.profiles=dev
# local shell only
curl --fail http://127.0.0.1:8080/bootui/api/health
```

Open http://127.0.0.1:8080/bootui locally. Stop the foreground app when done. Explicit opt-in local MCP for this synthetic lab only via bootui.mcp.enabled=ON; tools/list JSON-RPC to /bootui/api/mcp, inspect tool schema and approved scope before any call. [Tagged AI agent docs](https://github.com/jdubois/boot-ui/blob/v1.14.0/docs/AI-AGENTS.md) and [properties](https://github.com/jdubois/boot-ui/blob/v1.14.0/docs/PROPERTIES.md). [5 real HTTP/MCP contract tests](bootui-lab/src/test/java/bg/hristomanov/education/bootuilab/BootUiLocalContractTest.java) with ephemeral ports: API disabled default/prod, dev read and disabled MCP, opt-in tool listing, global read-only runtime toggle refusal.

## Diagnostic workflow
From observed problem, collect minimal allowed runtime evidence (health/beans/mappings, later Hibernate/SQL diagnostic); create reproducible local workload; compare before/after correctness, SQL/execution and response shape. Distinguish tool refusal, missing evidence and no finding. No raw production dumps or unapproved DB action. Current [CLI docs](https://www.julien-dubois.com/boot-ui/cli) describe a later command-line surface; verify release compatibility. Our pinned lab demonstrates HTTP via local CLI curl and MCP transport directly, not installation of newer standalone bootui CLI or all advisors. BootUI consumer skill is different from repository development skill; review trusted pinned content before installing. [Existing Hibernate diagnostics](../../../persistence/hibernate-performance/docs/WEBINAR-READ-WRITE-PERFORMANCE.md) and [JFR](../../../java/jvm/jfr-troubleshooting/README.md) remain canonical.

## Decision contract
Кога: local development diagnostics with synthetic/approved data. Кога НЕ: production access, unauthorized scans, sensitive raw logs. Benefit: structured runtime context; cost: dependency, instrumentation, overhead and safety review. Alternative: Actuator restricted, SQL/JFR tests, logs. Proof: narrow pinned actual loopback integration; not security certification or performance benchmark. [Maven Central release](https://central.sonatype.com/artifact/com.julien-dubois.bootui/bootui-spring-boot-starter/1.14.0).
