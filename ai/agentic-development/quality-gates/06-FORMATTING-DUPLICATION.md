# AE-GATE-06 · Formatting, duplication and reviewability

P1 · [Ed Burns — 10 boring reasons why Java is the best ecosystem for agentic development](https://www.youtube.com/watch?v=Qg7Uu_XBvpI), 09–10, 24–26, 47 min. The original control and treatment used Spotless with Google Java Format and baseline ratchet. Reformatting unrelated code can inflate diff metrics; CPD was a proposed next control, not used to catch the duplicated 16 lines in the author's feature runs.

| Tool | Responsibility | Negative example |
| --- | --- | --- |
| Spotless Maven 3.10.2 / Google Java Format 1.30.0 | deterministic source layout | unformatted small class |
| Checkstyle Maven 3.6.0 (default Checkstyle 9.3) | explicit style convention | wildcard import |
| PMD CPD 7.17.0 via Maven plugin 3.28.0 | token duplication | same >40 token method in two files |

[Isolated POM](analyzer-lab/pom.xml) checks simple Java fixtures (Checkstyle 9.3 is not a parser guarantee for new Java25 syntax). [Negative runner](analyzer-lab/verify_gates.py) expects file/rule/duplicate evidence; no blanket repository formatter change. CPD checks tokens, not semantic equivalence, and threshold 40 is deliberately synthetic. Intentional duplication across different domain models may be appropriate; don't extract a shared abstraction only to satisfy a metric. See [design debt](../../../spring/architecture/strategic-ddd/design-debt/02-INTRINSIC-COUPLING.md).

## Baseline ratcheting (configuration pattern, not executed here)
For large existing repos, agree a stable base ref and enforce formatting of changed files only (Spotless ratchetFrom), then tighten gradually. Need Git history and the baseline ref; compare equivalent formatting policies across experiments. Full repo normalization can be a separate reviewed mechanical PR. A baseline can itself weaken a gate if silently moved. Diff budget should follow coherent change/risk, not arbitrary line count. Keep formatted output separate from policy or behavior changes where possible.

## Decision contract
Кога: review noise and repeated duplication. Кога НЕ: prohibit all similar code or rewrite legacy code with no approved scope. Gain: readable diffs, clearer review signals; cost: formatter upgrades, false positives and refactoring risk. Alternative: IDE formatter and one convention, scoped CPD when duplication is meaningful. Proof: positive and negative fixture, baseline technique concept-only.

[Spotless Maven](https://github.com/diffplug/spotless/tree/main/plugin-maven); [Checkstyle AvoidStarImport](https://checkstyle.org/checks/imports/avoidstarimport.html); [PMD CPD check](https://maven.apache.org/plugins/maven-pmd-plugin/cpd-check-mojo.html); [small PRs](../../decision-engineering/scale/03-REVIEW-CAPACITY.md).

## AI-S44 — deterministic architecture drift

[AOG-13](../architecture-observability/13.md) adds an actual custom Checkstyle comment AST check in a separate rule JAR. The WHY marker is an opt-in example, not a repository-wide ban on comments.
