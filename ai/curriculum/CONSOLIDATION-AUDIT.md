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

## Second pass — 2026-12-07

Baseline: `bff7e348a5c4ced45766a1dc9ae1b5ec62015c52`. Reopened 43 chapter bodies across the following groups, compared actual prose and evidence, edited 31 lesson files. All original chapter paths, lab/test code, SQL, POM, source attribution and source IDs remain. Four separated concepts (VECTOR-INDEX-FAMILIES, VECTOR-FILTERED-ANN, TOOLS-ACP, SEC-CONSENT) sharpen search and ownership without a new teaching module. 83 concept entries, including the original two gaps; 279 lesson paths and 33 source IDs remain.

| Reviewed cluster | Shared owner | Decision and preserved evidence |
| --- | --- | --- |
| Runtime tools vs outer coding harness | [AFP-04](../agentic-systems/first-principles/04.md), [CAH-01](../agentic-development/coding-harness/01.md) | Centralize call correlation, outer budgets and acceptance; keep Spring 2.1 limits, NLQ raw admission, CAH computational/inferential sensors distinct. |
| Behavior-first and outside-in testing | [XP-02](../agentic-development/extreme-programming/02.md) | BDD and outside-in shared principles; retain CAH book-borrow oracle and RHE real event/PG proof. |
| Workflow patterns | [AA-02](../agentic-systems/02-WORKFLOW-PATTERNS.md) | Shared state/join/graph/acceptance rules; retain actual ADK, LC4j, Koog and Agent Workflow version-specific API and negative tests. |
| Protected evidence | [AE-GATE-07](../agentic-development/quality-gates/07-GUARD-THE-GUARDRAILS.md) | One common trust model; retain ACA Git/migration guard, CAH bytecode probe and AOG structural verifier. Bootstrap and external enforcement explicit. |
| Living architecture | [AOG-04](../agentic-development/architecture-observability/04.md) | Common scan/curation/runtime/revision evidence model; retain DSF Groma/OKF/Git map, actual limitations and incident. |
| Human ownership | [XP-06](../agentic-development/extreme-programming/06.md) | Move three ownership dimensions to common chapter; retain DSF risk case, XP teach-back, simplified bus factor and Backlog metadata. AE-SCALE review capacity remains distinct from knowledge coverage. |
| Skills and progressive disclosure | [SKILLS-TOOLS-AND-MCP](../agentic-development/SKILLS-TOOLS-AND-MCP.md) | Distinguish lazy disclosure from disk load; retain actual Spring SkillsTool and LC4j resource activation, AGW release digest contract. |
| ANN evaluation and index families | [AE-05](../evaluation/05-RAG-EVALUATION.md), [VDB-05](../retrieval/vector-internals/05.md), [VDB-06](../retrieval/vector-internals/06.md), [VS-06](../retrieval/vector-search/06.md) | No second recall formula; separate index families, graph internals, constrained PG search and engine evidence. |
| Consent and recovery | [AS-07](../security/07-GUARDRAILS-APPROVAL.md), [AA-08](../agentic-systems/08-DURABLE-WORKFLOWS.md) | Consent != authorization != scope/session restore != transactional business effect. Preserve PG/Oracle distinctions and actual Spring shared schema, LC4j two JVMs, H2 workflow. |
| Protocols | [AA-10](../agentic-systems/10-MCP-A2A.md), [BBA-05](../agentic-development/build-the-builder/05.md) | Clear MCP/ACP/A2A boundary and separate actual ACP wire evidence. No new compatibility or vendor claims. |

### Corpus-level diagnostic

[Overlap scanner](overlap_audit.py) scans all AI Markdown except generated curriculum, plus referenced external canonical/extension Markdown. It compares substantive prose blocks across files using exact normalized text and four-token shingle Jaccard; excludes fenced code, tables, standalone links, headings and common exercise scaffolds. The report contains paths, line ranges and scores, not an automatic merge/delete decision. A lexical match cannot prove semantic equivalence, and paraphrases can evade it. CI records actual counts and top candidates. No claim that every paragraph of the corpus has been manually reviewed, that all duplication is eliminated or that historical transcripts have been revalidated. Remaining ambiguous overlaps are reviewed incrementally in future concept-first intake. Original source coverage and Oracle manual limits unchanged.
