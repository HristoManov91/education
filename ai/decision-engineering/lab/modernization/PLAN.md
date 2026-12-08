# PLAN — controlled migration of the teaching portfolio

Baseline: source commit and frozen tests, existing legacy semantics (observed, not intended approval). Target: explicit historical JDK8/Boot2.7.18 to JDK21/Boot3.5.16. Allowed: focused JPA namespace and reviewed POM version changes in disposable copy. Forbidden: business rule, independent CSV, HTTP and SQL oracle changes, global javax replacement, unreviewed dependencies, remote data or deployment.

| Phase | Prerequisite | Required evidence | Owner decision |
| --- | --- | --- | --- |
| Prepare | Approved isolated fixture | JDKs, database, test baseline, no secrets | confirm scope |
| Discover | baseline | resolved Maven trees and graph, unknowns | resolve blockers |
| Sidetrack | graph accepted | scoped rewrite and local versioned shared artifact | review exact diff |
| Consumers | shared verified | old/new HTTP and SQL parity, negatives | review behavior |
| Verify/rehearse | all tests | idempotence, exact Git revert, modern-write/old-read | review residual risk |

Unknowns stop the phase; re-inventory after approved dependency change. This teaching runner simulates prerequisite admission; a production operator must sign exact revision and evidence before advancing. Never treat a generic PASS as authorization.
