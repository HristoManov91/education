# Education — repository instructions

This repository is a personal, executable Java/Spring engineering knowledge base. Keep code and
technical identifiers in English, explanatory documentation/comments in Bulgarian.

## Canonical guidance

Read the active module and relevant current standards before planning or editing:
- [README.md](README.md) — repository organization, source rules and learning flow.
- [Learning module template](docs/LEARNING-MODULE-TEMPLATE.md)
- [Documentation style guide](docs/DOCUMENTATION-STYLE-GUIDE.md)
- [Documentation review checklist](docs/DOCUMENTATION-REVIEW-CHECKLIST.md)
- [Educational tests and interactive visualizations standard](docs/EDUCATIONAL-TESTS-AND-VISUALIZATIONS.md) and [prioritized retrofit backlog](docs/EDUCATIONAL-VISUALIZATION-BACKLOG.md).
- For AI topics: [AI curriculum](ai/curriculum/README.md) and its concept/module indexes.
- For database topics: [Database engineering index](database/README.md).
- For personal learning: [roadmap](docs/learning/ROADMAP.md),
  [assessment protocol](docs/learning/ASSESSMENT-PROTOCOL.md),
  [progress](docs/learning/PROGRESS.md) and [session template](docs/learning/SESSION-TEMPLATE.md).

## Source and educational quality

A source may be a video/talk, transcript, documentation, article, PDF, book, specification, code
repository or production case. A transcript is optional. Read the actual accessible primary material
and supplied attachments; if any material is inaccessible or partial, report its coverage and do
not invent missing claims, quotations or timestamps. Check material technical claims and relevant
versions against authoritative primary sources (official documentation, release notes, specifications,
JEP/RFC, official source repositories or primary research). Enrich the lesson with relevant verified
primary material where the original is incomplete, outdated or insufficient for the learning goal.
Clearly attribute speaker/author claims, official behavior, our independent examples and
actual test evidence; preserve direct source links. Do not copy entire source materials.

Inspect current main, existing lessons, canonical concept indexes, source catalogs and related PRs
before creating new material. Prefer substantive extensions and cross-links over duplicate modules.
Follow the canonical learning flow and decision contract for each new technique: problem/root cause,
when to use and avoid it, gains, costs/trade-offs, simpler alternatives, working examples and meaningful
positive/negative tests. Label architecture-only, simulated, expected and manual evidence explicitly.
Respect current module versions (Java 25 and compatible Spring Boot 4.x by default), distinguish
PostgreSQL and Oracle evidence per engine, and avoid unrelated dependency upgrades.

## Educational tests and interactive visualizations

For new or substantively extended educational demonstrations, explain in Bulgarian what each
non-trivial test proves and why (setup, assertions, conclusion and limitations). When useful,
print concise actual counters/state/results from the test, not hardcoded expected values as evidence.
Keep assertions, coverage and deterministic oracles intact; never use noisy timing as a pass criterion.
Assess interactive HTML during planning: prefer local offline standalone models with meaningful
controls, step-by-step traces or experiments, relative README/source/test links and explicit
simulation/evidence boundaries; no obligatory HTML for every topic or new platform dependency.
Follow the linked standard and retrofit existing material only within approved scope.

## Delivery and review

The normal workflow uses ChatGPT and GitHub directly; do not start Codex tasks or paid inference.
Plan placement and scope, obtain owner agreement before implementation, preserve user changes,
then use a focused branch and PR. Update relevant source/lesson/concept indexes and relative
documentation-to-code/test links. Reuse existing validation workflows and module checks.
Report exact commands, environment, test results, limitations and unexecuted/manual checks.
Review the complete diff, current main, source fidelity, acceptance contract and required
exact-head CI independently. Never weaken tests or claim unexecuted checks passed.
No merge without explicit owner authorization; verify the resulting main commit after a merge.
Do not import agent routing, CI or workflow rules from unrelated repositories.

For study sessions follow the assessment protocol, one question at a time by default. Record
progress only from actual demonstrated answers; distinguish available lessons from acquired knowledge.
