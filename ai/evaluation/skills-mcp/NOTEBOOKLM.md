# NotebookLM — active recall

Read seven chapters, case study, source map, contracts and code. Explain in Bulgarian with backend/API examples. Separate historical observations, implementation and runtime evidence.

1. Define Task, Arm, Run, Judge, metric and paired keys; calculate task×arm×trial×judge matrix.
2. What must be frozen? Why randomize live run order and isolate memory?
3. Why is latest ambiguous? Compare 1.2.0, 1.10.0, 1.11.0-M1 using Maven semantics.
4. Independent metadata, GAV, artifact JAR and API signature vs model claim; handle stale references.
5. Why does a skill not grant knowledge or permissions? How does actual MCP disclosure differ?
6. Trace request vs callback vs tool result; why fake markup is not execution evidence.
7. Code checks, chat judge and typed judge: compare their evidence, strengths and limitations.
8. Five finding outcomes; why default failOnInconclusive=false is not a strict release gate.
9. Score probability mass vs expected value; confidence/calibration not truth.
10. Count input/output/nested tool/judge usage; schema bytes are not tokens.
11. Why did the original MCP optimization worsen aggregate results? Interpret one-trial/controls.
12. Paired regression gate: no missing cells, no quality regression or hard violation; unknown cost blocks.
13. How to avoid optimizing only training dataset or changing gold answers to pass?
14. Bounded hill climbing and human approval; no deployment from eval alone.
15. What can local transcript replay prove? Inspector limitations and production redaction.
16. Design opt-in live study and contrast actual local SDK runtime with scripted quality results.
