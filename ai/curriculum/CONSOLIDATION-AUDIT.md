# AI Knowledge Consolidation Audit — 2026-12-07

Baseline commit: `156ccb327500cf608fca8eb9820724e24b417bf2`. Complete recursive Git tree (not truncated). In `ai/`: 938 tracked files, 495 Markdown, 241 Java, 66 Python, 48 Maven POM, 18 SQL. Counts include support/test files; POM count is not lab count. 29 teaching module roots, 279 indexed lessons; 33 source register IDs include non-lecture references. Counts refer to pre-consolidation snapshot.

## Coverage

A1 complete path inventory; A2 module outline/numbered chapter map; A3 targeted high-overlap content comparisons; A4 canonical reading ownership; A5 selective shared theory consolidation in the same PR; A6 preserve lab/source/test paths; A7 thematic prerequisite roadmap; A8 future intake policy and index gate. This is a safe first consolidation pass, **not an exhaustive semantic or sentence-level audit of all Markdown files**. Classification uses module outlines and paths, actual chapter reading for selected high-overlap clusters. Historical SRTs and external sources have not been independently revalidated in this audit. Preserve original evidence status.

| Cluster | Canonical shared material | Specialized evidence kept |
| --- | --- | --- |
| Judge calibration | [AE-04](../evaluation/04-LLM-JUDGE-CALIBRATION.md) | ACT evidence packet, actual Jury; SME actual DecisionJudge; PST statistics |
| Experiment/regression | [AE-10](../evaluation/10-CONTINUOUS-EVAL.md) | ACT one-factor intervention; SME bounded hill climbing |
| Vector math | [VDB-01](../retrieval/vector-internals/01.md) | VS-01 model compatibility; real DB tests and ES numerical regression |
| Retrieval metrics | [AE-05](../evaluation/05-RAG-EVALUATION.md) | VS-06 filtered ANN; VDB-06 toy graph and actual engines |
| TDD | [XP-02](../agentic-development/extreme-programming/02.md) | CAH-04 BDD library invariants; Spring test layers/PIT |
| Tool loops | [AFP-04](../agentic-systems/first-principles/04.md) | Actual Spring manager/Advisor; NLQ extraction |
| Workflow patterns | [AA-02](../agentic-systems/02-WORKFLOW-PATTERNS.md) | ADK, LC4j, Koog, Agent Workflow distinct SDKs |
| Protected evidence | [AE-GATE-07](../agentic-development/quality-gates/07-GUARD-THE-GUARDRAILS.md) | CAH bytecode/ablation; ACA Git and migration proof |
| Architecture | [AOG-04](../agentic-development/architecture-observability/04.md) | DSF Groma/PG incident; ACA ports and boundaries |
| Ownership/delivery | [XP-06](../agentic-development/extreme-programming/06.md), [AE-SCALE-03](../decision-engineering/scale/03-REVIEW-CAPACITY.md) | Actual semantic merge/revert; fleet worktree; teach-back |

## Remaining work

Full semantic review of every lesson, finer concept decomposition and deduplication within remaining clusters are incremental work. LLM foundations and complete RAG ingestion explicitly GAP. Do not generate content solely to fill all 19 folders. No lab, original source, SQL, POM, test, NotebookLM or chapter path removed. No paid AI or Codex. Oracle manual-only wherever existing modules say so. Short contextual reminders are allowed; canonical shared theory should not become parallel courses.
