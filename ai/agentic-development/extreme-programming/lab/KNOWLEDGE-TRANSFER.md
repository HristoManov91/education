# Human pairing / ownership worksheet

Component: ___; reviewed invariant and counterexample: ___; assessor and date: ___.

Record each capability as demonstrated / not demonstrated / unknown: explain rule; change and test; diagnose failure; recover safely. Include concrete artifacts, not AI summaries. Driver explains what and why; navigator challenges assumptions, then exchange roles. A second developer independently performs a small diagnostic and recovery exercise without model assistance. Keep access rights separate from knowledge.

Synthetic example: A knows all for Orders and Billing; B knows all for Orders; C only explains Billing. Coverage Orders=2, Billing=1; minimum=1. Add demonstrated Billing capability for B and repeat. If nobody demonstrates capability, mark uncovered (0), not assumed competent. Never use as employee performance ranking.

[Metrics](metrics.py) implements the stated simplified coverage count; it cannot measure learning. Owner decides follow-up, e.g. pair on Billing, record decision rationale, run recovery drill and reassess.
