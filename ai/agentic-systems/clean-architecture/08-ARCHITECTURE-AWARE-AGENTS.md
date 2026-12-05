# ACA-08 · Architecture-aware agents и digital sovereignty

P1 · [Maarten Vandeperre & Lutske van der Meer — AI without spaghetti: Clean architecture in the age of AI](https://www.youtube.com/watch?v=E--oDq3X74E), 25:20–33:00, 43:05–45:20. The authors describe different agent roles in OpenCode: product-owner model gathers requirements, architect model creates small technical tasks, implementation model executes a scoped task. Their local/remote experiments changed over time and the newer refactor was unfinished on stage. Reported costs, waiting, hardware and model choices are anecdotal case observations; no universal comparison or productivity measurement. Do not assume disabling reasoning is optimal for every implementation task.

```mermaid
flowchart TD
  R["Requirements + owner"] --> A["Architect: boundaries and contract"]
  A --> P["Task package: permitted modules, interface, acceptance"]
  P --> I["Implementation agent: least necessary context"]
  I --> V["Independent architecture, behavior, migration and security checks"]
  V --> H["Human review of exact candidate"]
```

Example task package for adding a new AI adapter:
- Required contract: RecipeExtractionPort, input/output shape, allowed image bytes and refusal policy.
- Allowed implementation scope: adapter-ai plus reviewed composition configuration; no domain rule, protected tests or migration history edits.
- Include independent expected recipe values, current approved adapter/model/prompt/inference versions, negative cases; actual test execution required.
- Need a change to shared core contract? Stop and escalate to owning team instead of making a sibling adapter depend on JDBC or weakening tests.

The full repository need not be included in every prompt. Narrow context can reduce prompt consumption and review scope; omitting necessary facts can increase failures and retries. Use existing [TaskFleet](../../agentic-development/fleet/README.md), [review and budget](../../decision-engineering/scale/README.md), [guarded workflows](../governed-workflows/README.md), not a new scheduler. Measure accepted tasks, failures/rework, end-to-end time, actual normalized token usage and total cost. Synthetic example: A spends 60 units on 10 attempts, 6 accepted → 10 per accepted; B spends 40 on 10 attempts, 4 accepted → also 10 per accepted, before review/platform overhead. Lower gross spend is not necessarily cheaper useful delivery.

## Sovereignty as an architectural decision

The lecture argues data residency alone is insufficient; jurisdiction, technology and vendor dependencies matter. Evaluate actual provider/contract/jurisdiction, data transfer and retention, model/weights license, ability to change endpoints, offline operability, hardware/runtime/driver dependencies, secrets and updates, operational skills and exit costs. Local deployment may reduce some transfers but still depends on supply chain, infrastructure, jurisdiction, access controls and resource limits. Open standards and ports preserve options, not identical model behavior. Compare with [model routing](../../decision-engineering/scale/06-MODEL-ROUTING.md) and [sandboxing](../../security/sandbox/README.md).

Practice: propose one scoped adapter migration and one protected policy change; decide which owner reviews each, which evidence runs, when to stop, and how to roll back. No live OpenCode run, cloud provisioning or model cost experiment is performed.
