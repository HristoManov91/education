# AS-13 · OWASP AI Security & Production Checklist (P1)

## Казус
Team wants to ship a booking agent and asks whether it is secure. OWASP is a prioritization taxonomy and review aid, not a compliance certificate. Choose controls from your system's assets and trust boundaries; map them to risks and test evidence. Version taxonomy explicitly; do not mix 2025 LLM IDs with 2026.

### OWASP LLM Top 10 (2026) — mapping to this curriculum
| ID | Risk | Primary lesson |
| --- | --- | --- |
| LLM01 | Prompt injection | AS-02 |
| LLM02 | Sensitive information disclosure | AS-05, 06, 09 |
| LLM03 | Excessive agency | AS-05, 07, 08 |
| LLM04 | Supply chain | AS-09, 10, 11 |
| LLM05 | Data and model poisoning | AS-03, 04 (model training poisoning only conceptual) |
| LLM06 | Unbounded consumption | AS-08, 12 |
| LLM07 | Misinformation | AS-02, 12; AI Evaluation |
| LLM08 | Hidden context exposure | AS-02, 06 |
| LLM09 | Vector and embedding weaknesses | AS-04 |
| LLM10 | Improper output handling | AS-06 |

### OWASP Agentic Top 10 (2026)
| ID | Risk | Primary lesson |
| --- | --- | --- |
| ASI01 | Goal hijack | AS-02, 08 |
| ASI02 | Tool misuse | AS-05, 09 |
| ASI03 | Identity/privilege abuse | AS-05, 07 |
| ASI04 | Agentic supply chain | AS-09, 10 |
| ASI05 | Unexpected code execution | AS-06, 11 |
| ASI06 | Memory/context poisoning | AS-03, 04 |
| ASI07 | Insecure inter-agent communication | AS-08 |
| ASI08 | Cascading failures | AS-08 |
| ASI09 | Human-agent trust exploitation | AS-07 |
| ASI10 | Rogue agents | AS-08, 11 |

Sources: [LLM 2026](https://genai.owasp.org/top-10-for-llm-applications-2026/), [Agentic 2026](https://genai.owasp.org/top-10-for-agentic-applications-2026/) checked 2026-11-29. Coverage varies: policy tests ≠ implementation of every risk, and no model training security lab.

## Decision card
Use taxonomy as baseline for all product agent threat models and new tools; do not treat checkmarks as security proof or impose all controls equally on low-risk stateless summarizer. Gain shared vocabulary and traceable review; cost ongoing version updates and evidence collection. Alternative/adjoining framework: organization-specific threat model and compliance control matrix. Use [production checklist](PRODUCTION-CHECKLIST.md), not a generic numeric security score.

## Evidence / exit
Link each risk to an owner, test or review artifact and residual risk. [SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java), [SpringBookingToolsTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SpringBookingToolsTest.java) cover selected deterministic controls; separate architecture/runtime evidence required for deployment, OAuth, actual RAG, live guards, network sandbox and policy inter-agent communication. If a necessary control is missing, narrow the agent or don't ship. Re-check after model, tool, permission, corpus and runtime updates.

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)
