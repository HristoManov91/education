# AI-S42 — accountable autonomy and delivery evidence

[AE-SCALE-08](../08-RISK-TIERED-AUTONOMY.md) · [AE-SCALE-07 metrics](../07-COMMUNITIES-METRICS.md) · [Source map](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Pilot worksheet](PILOT.md) · [NotebookLM](NOTEBOOKLM.md).

Standard Python 3 and Git, isolated disposable synthetic repositories. No provider, network, Codex, production credentials or additional dependencies. The policy checks immutable trusted task facts, risk tier and allowed actions; the provenance gate examines actual Git parent, exact HEAD and changed paths, and synthetic independently supplied approval and CI receipts. The metrics exercise accounts for a frozen matched task roster, unsuccessful attempts, costs, review/rework, and daily WIP/backlog. It is not a stochastic queue model, benchmark of actual AI performance or DORA analytics system.

```bash
cd ai/decision-engineering/scale/accountability-lab
python3 -m unittest -v test_accountability.py test_metrics.py
python3 run_pilot.py
```

Only fixture text files are committed; no generated source or hook executed. Reviewer roles and evidence attestations are controlled teaching inputs; not cryptographic CI attestation, repository permissions or proof of human knowledge. Actual Git reads verify the exact candidate independently of claimed metadata. CI verifies local contracts. Human acceptance and real-team measurement remain manual. Existing ACT/CAH, security, cost and model routing labs remain canonical.
