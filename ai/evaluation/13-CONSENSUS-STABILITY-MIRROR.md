# AE-13 — Consensus, stability and round-trip verification

P1 · **EVAL-CONSENSUS-FIDELITY**. AI-S45 33:56–42:48. [Rustam Mehmandarov, Taming the Chaos](https://www.youtube.com/watch?v=vNeyNkeU4ms) · [AS-15](../security/15-SECURE-EXTRACTION.md) · [Shared executable lab](../security/extraction-lab/README.md). Extend [AA-05](../agentic-systems/05-VOTING-DEBATE-BDI.md), [PST-02](probabilistic-security/02.md), [AE-05](05-RAG-EVALUATION.md), [ACT-10](../agentic-development/agent-control-theory/10.md). No duplicate general evaluator or release gate.

## Agreement is not truth

The speaker suggests several models extracting the same invoice, normalizing outputs and applying a policy for voting. In the inspected original repository MultiModelConsensus votes separately on invoice number, amount and currency, takes date from the first successful result, omits items and calculates amount agreement using successful responses. This is a teaching illustration, not a production acceptance contract. Such field voting can combine incompatible attributes, lose line-level facts or appear highly confident after several failures. Preserve a whole normalized immutable record and the exact predeclared participant roster. Count failures, invalid responses and absent participants separately; they cannot make a denominator smaller. Ties and insufficient quorum abstain. A consensus candidate must be one actually returned by a participant. Model identity is supplied by trusted runtime, not the model text; identical IDs cannot vote twice.

| Participant | Total | Currency |
| --- | ---: | --- |
| A | 1200.00 | EUR |
| B | 1200.00 | USD |
| C | 1000.00 | USD |

Field-wise 1200 USD has only one whole-record supporter. Even unanimous wrong extraction must fail independent source verification. Our conservative fixture requires a strict majority of all expected participants (and separately validates each candidate). Agreement can select a proposal; it never grants authorization. A quorum choice is a policy, not statistically calibrated confidence. No weighted model trust or actual model diversity inference.

## Stability

The speaker recommends repeated runs, including temperature/seed experiments, and warns that provider seed support is best effort. Freeze source, model revision, parameters, prompt and validator before comparing a run group; changing temperature is a different experimental arm. Count modal agreement per field, including lines, and whole-record agreement over the planned run roster. Null/missing/error is not a correct value. Report observed counts/denominators and failure rate; do not report the dominant value as truth. Exact normalized decimal representations make 36, 36.0 and 36.00 comparable; changes in actual amount remain meaningful. Stability and accuracy need separate measurements. Reuse [PST-02](probabilistic-security/02.md) for uncertainty and correlated trials, [ACT-10](../agentic-development/agent-control-theory/10.md) for paired release experiments. No statistical confidence or temperature/seed effectiveness inferred from our scripted runs.

## Mirror Test

The talk reconstructs plausible input from extracted JSON and compares it with original source. Original MirrorVerifier uses one supplied ChatModel for reconstruction and faithfulness scoring; below 0.8 logs a warning. A high score is not a deterministic gate or an independently calibrated probability. Reconstruction can omit context by design and share the same model error; the mirror cannot recover facts absent from the extraction. Cost is higher and privacy rules apply to both calls.

Our independent narrow fixture reconstructs canonical labeled facts from the complete normalized record, parses those facts back, and compares with separately reviewed expected facts for the exact document SHA-256. It separates missing, changed and unsupported facts, and demonstrates stable-but-wrong, omitted line and inconsistent reconstructed text. Round-trip consistency proves preservation of the candidate's information, not original truth. Completeness requires the source review's required roster; exact source binding prevents using a review for another document. An optional synthetic semantic score is advisory only, and NaN/out-of-range scores are invalid. No LLM judge, real semantic reconstruction or arbitrary text entailment claim; human review and a calibrated judge are appropriate where independent structured evidence is unavailable.

Do not turn a failed source comparison into a weighted average with agreement or faithfulness. Integrate the verdict into [AS-15](../security/15-SECURE-EXTRACTION.md) as a mandatory condition for automatic extraction acceptance. A separate payment workflow needs independent authorization, source authenticity, fraud checks and human approval.
