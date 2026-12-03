# AE-SCALE-02 · Coding agent failure patterns & context

Аудитория: developer с coding agent; [Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU), 10–15, 40–42 min. Надгражда [task contracts and orchestration](../../agentic-development/PLANNING-AGENTS-ORCHESTRATION.md) и [handoff](../../agentic-development/HANDOFF-AND-RESUME.md).

| Капан от лекцията | Наблюдаван сигнал | Контрамярка и proof |
| --- | --- | --- |
| Vague wish | Fix the bug без expected behavior | Task contract, observed/expected example, exact scope; SME потвърждава |
| Context bloat | Една session за седмица, stale context, repeated tokens | Scope/context locality, fresh session със validated handoff; измери usage, не гадай |
| Green test echo chamber | Same session пише implementation и expected values | Independent acceptance oracle, negative/mutation test и reviewer |
| Doom loop | Същата грешка след многократни fixes | Bounded attempts, classify failure, checkpoint, safe revert; stop и human decision |

Bad: „Fix bug, generate tests, run, create PR“ с неизвестна business policy. Good: expected cases и reproducible evidence първо, implementation после; review срещу approved spec и exact diff. Новата session или различен модел сами по себе си не дават независим oracle. [DOC-02 proof](../../../docs/documentation-engineering/02-SPECIFICATION-FIRST.md) и [AI testing](../../../spring/testing/ai-assisted-testing/README.md) вече дават нужните executable counterexamples.

## Context and retry exercise
1. Дефинирай case: invoice total се закръгля неправилно; expected amount и currency policy се потвърждават, не се измислят.
2. Запиши trusted contract, relevant files, head, evidence, allowed edits; не пращай secrets или целия chat.
3. След два неуспешни опита (наша synthetic threshold) спри, сравни test failure signatures, отдели flaky infrastructure от defect. Restore само известен собствен checkpoint; не унищожавай чужди changes.
4. Unknown provider charge не е free retry: [SC-04/09](SPECIFICATION.md). Измери tokens + review/rework и quality, а не „нова сесия = винаги по-евтина“; caching, context compaction и pricing са vendor-specific.

## Decision contract
Кога: неясен outcome, repeated failures, multi-step sessions. Кога НЕ: не изисквай тежки artifacts за прост local fix. Gain: fewer unsafe changes and waste; cost: спецификация, context rebuild, independent review. По-просто: deterministic script за механичен fix. Evidence: existing independent tests и нов retry admission test; не live LLM test. Изход: agents нямат право да определят сами success criteria.

## Източници
[Nicolas Martignole — 0 to 350 Engineers on Claude Code](https://www.youtube.com/watch?v=HzbNrEDZkYU); [AI-ready documentation](../../../docs/documentation-engineering/06-AI-READY-DOCUMENTATION.md).
