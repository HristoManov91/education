# NotebookLM — active recall

Read CAH-01–08, contract, sources and executable evidence. Explain in Bulgarian with Java backend examples. Distinguish source claims, our design, and actually executed CI evidence.

1. Model vs inner vs outer harness: who selects and who executes an action?
2. Draw the four categories of guide/sensor with a Java example for each.
3. Which properties need hard deterministic checks and which need inferential review?
4. Why does compile failure skip later stages? What is SKIPPED versus ERROR?
5. Why gather all focused failures rather than repair only the first?
6. Design Given/When/Then for the single-copy invariant including unchanged borrower.
7. How can an assertion-free test pass an invalid implementation?
8. Why don't 11 green tests prove reusable library consumption?
9. Compare dead-library and decorative-call variants; what can bytecode audit prove?
10. Explain no-op ablation, same public surface, selected CodeSource, unchanged demo and exact expected failure.
11. Why is a crash or classloading error insufficient ablation evidence?
12. Explain repair-all vs repair-regression; why rerun all sensors and stop at budget?
13. What fields belong to a fresh repair context? What not to copy?
14. Distinguish an in-memory sequential budget from durable Git/approval controls.
15. Why can't AGENTS.md or a candidate-edited test be treated as authorization?
16. Plan a real Spring/Oracle/PostgreSQL harness and identify which claims need real DB and concurrency evidence, which remain manual.
