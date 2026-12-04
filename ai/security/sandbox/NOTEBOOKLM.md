# NotebookLM — Secure agent sandbox architecture

Load [index](README.md), [canonical contracts](SPECIFICATION.md), [source map](SOURCES-AND-EVIDENCE.md) and original [Jean-Laurent de Morlhon — A Fleet of AI Agents, Each in Its Own Sandbox](https://www.youtube.com/watch?v=mnoUXIT4nMY). Български аудио урок: trust, repeat, run without me, build my own. Compare worktree/container/microVM, host credential injection, filesystem/network/caps/resource limits, kit approval, MCP operation policy, snapshot lifecycle, artifacts. Explain positive and negative controls and explicitly distinguish model, real container, manual microVM and unexecuted cloud.

## Active recall
1. Защо worktree не е sandbox?
2. Какво споделят Linux контейнерите?
3. Какво изолира private guest Docker daemon?
4. Защо microVM не означава липса на всички рискове?
5. Какво остава видимо за агента при credential proxy?
6. Как може да злоупотреби с permission без да знае key?
7. Какво се проверява преди lookup?
8. Защо redirect и DNS/IP policy са отделни?
9. Как две заявки се конкурират за последно разрешение?
10. Защо failure не връща permit автоматично?
11. Какво доказва no-new-privileges и какво не?
12. Защо positive recheck след denied network е важен?
13. Каква е разликата между workload/mixin и image digest?
14. Защо kit request не е разрешение?
15. Как MCP gateway policy може да бъде заобиколена чрез директен достъп, и коя защитна граница е нужна?
16. Какво действително прехвърля sbx move?
17. Какво не се прехвърля и защо cloud rules се проверяват наново?
18. Защо credential files могат да попаднат в snapshot?
19. Кои metadata са нужни за artifact receipt?
20. Защо hash не е authorization или provenance?
21. Къде се поставят admission/receipt guards в съществуващия TaskFleet?
22. Кои доказателства още липсват за production?
Practice: run named JUnit and local container proof in authorized environment, then design a two-agent safe workflow. Optional shell-only lab; no provider credentials, paid models, cloud or Codex.
