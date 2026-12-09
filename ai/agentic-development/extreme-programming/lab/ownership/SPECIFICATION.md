# AI-S39 — Independent acceptance contracts

| ID | Contract | Evidence |
| --- | --- | --- |
| OWN-01 | Normal guard invokes dependent action once; incomplete guard invokes none | AsyncReviewTest |
| OWN-02 | Failed guard propagates exact cause, zero dependent effects | AsyncReviewTest |
| OWN-03 | Async variant schedules only after normal completion; controlled executor | AsyncReviewTest |
| OWN-04 | handle and exceptionally recover only under their stated conditions | AsyncReviewTest |
| OWN-05 | whenComplete observes outcome and throwing observer preserves original failure precedence | AsyncReviewTest |
| OWN-06 | Recovery before guard-dependent action and eager start show real counterexamples | AsyncReviewTest |
| OWN-07 | Strict Optional/name/quantity contract, adapter-only defaults, contaminated code negative control | DomainContextTest |
| OWN-08 | Exact phase roster, parent, allowed paths and independent verification of each actual commit | run_ownership.py |
| OWN-09 | Weak implementation test passes wrong behavior; independent frozen oracle rejects | run_ownership.py |
| OWN-10 | Walkthrough references actual commit/blob/line/excerpt and covers changed files in logical order | ownership.py |
| OWN-11 | Stale or forged anchor, missing coverage, scope change, invalid phase order and unresolved blocking inbox rejected | test_ownership.py |
| OWN-12 | Replay against new head requires refreshed evidence; historical replay remains historical | run_ownership.py |
| OWN-13 | Knowledge exercise and owner decision remain human/manual; no CI claim of comprehension | templates, skill |

JDK 8-compatible APIs, real Java matrix. Local phase receipts refer to exact source tested and frozen independent oracle. Fixture tests deliberately assert exact observed effect, not model prose. A structural evidence pass means ready for human review, never automatic approval.
