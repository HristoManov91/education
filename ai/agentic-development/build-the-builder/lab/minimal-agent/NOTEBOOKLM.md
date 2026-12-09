# Active recall and practice

Read BBA-13/14, source map, contracts and actual lab. Explain source observation vs our teaching fixture, problem, decision, alternatives, failure, evidence and limits.

1. What is the smallest useful coding-agent architecture?
2. Who executes a function call, the LLM or the application?
3. Trace request, streaming delta, assistant call message and correlated tool result.
4. Why not execute a partly received tool call?
5. When should error feedback trigger repair, and when should it stop?
6. One shell tool vs typed tools: context, flexibility, authorization.
7. Why is Bash not an alternative to MCP as a protocol?
8. Why is an allowlist of trusted recipe IDs safer than shell string filtering?
9. Why is a temporary directory not an OS sandbox?
10. Why do scrubbed environment and process timeout not prove containment?
11. How does independent verification differ from a model's final answer?
12. How can gopls/JDK Trees find information grep cannot?
13. Which references can semantic rename miss?
14. What are total and active MoE parameters?
15. Explain weight storage, quantization, KV cache and context window.
16. Why does tool-calling support depend on checkpoint, template and engine?
17. Why does heartbeat traffic not count as generation progress?
18. Compare inactivity watchdog, absolute deadline, call budget and output cap.
19. How does repeated-action detection handle no progress?
20. Why are tool-call/result pairs indivisible for compression?
21. What must remain outside model-visible summaries?
22. What evidence would justify routing tasks to a smaller local model?
23. What did actual CI execute, and what remains manual?

Exercise: run the scripted repair case, introduce a false final success, observe the independent verifier refuse. Compare typed vs single-tool catalogs and explain why byte count is not actual token count. Run a read-only local model separately if hardware permits, report configuration and failures, not just successes.
