# AE-GATE-03 · Named test inventory and anti-tampering

P1 · [Ed Burns — 10 boring reasons why Java is the best ecosystem for agentic development](https://www.youtube.com/watch?v=Qg7Uu_XBvpI), 16–19 and 44–45 min. Baseline four tests checked by name; the inventory caught missing tests before review, but a newly specified test was never registered. No deleted/weakened/skipped test was actually observed in the small experiment. Don't turn a possible risk into an observed incident.

## Why count is not enough?
Required alpha,beta; report alpha,gamma still has count 2. A skipped case can appear in a report; missing suite can make a build look clean. Guard named cases and check actual report identities/counters. Positive assertions independently implement acceptance criteria. Report names alone cannot prove assertions meaningful, prevent forged reports, or authenticate runner.

```mermaid
flowchart LR
  A[Approved test IDs] --> D[Evidence verifier]
  B[Fresh Surefire/Failsafe reports] --> D
  C[Baseline inventory] --> D
  D --> E[Fail on missing or relaxed evidence]
```

[Verifier](evidence/verify_test_inventory.py) checks explicit relative XML paths, suite class, exact counts, required names, duplicates, zero skipped/errors/failures, flaky/rerun status and malformed XML. Manifest allows additional tests only by explicit flag. It rejects path escape and DTD. Baseline comparison forbids removing required names, suites, or relaxing an exact inventory. [17 Python test methods](evidence/test_verify_test_inventory.py) include same-count replacement, skipped/flaky case, count mismatch, wrong class, baseline weakening and Failsafe fixture.

- [Surefire manifest](evidence/inventory-unit.json): initial 48 names (10 date, 23 AI budget/routing, 15 design debt), extended by 28 AE-FLEET cases (76 names after AI-S11). Root Verify runs the corresponding reactor tests and checks their actual reports.
- [Failsafe manifest](evidence/inventory-postgres.json): five existing real PG integration cases; dedicated SQL CI, not a fake Oracle or in-memory test.
- On change: add contract name alongside implementation, review inventory diff, register new suite before merging. Parameterized/display-name cases need stable explicit identity including invocation name; this initial inventory intentionally covers simple named JUnit methods. A legitimate rename/removal needs reviewed policy migration rather than silent relaxation.

```bash
python3 -m unittest discover -s ai/agentic-development/quality-gates/evidence -p 'test_*.py'
# After fresh reactor verify:
python3 ai/agentic-development/quality-gates/evidence/verify_test_inventory.py --manifest ai/agentic-development/quality-gates/evidence/inventory-unit.json
```

## Decision contract
Кога: critical regression suites and agent-heavy changes. Кога НЕ: don't turn every dynamic test name into a brittle global exact inventory without a lifecycle plan. Gain: detects missing/renamed/skipped required tests; cost: explicit registration/maintenance. Alternative: suite-level count guard for lower-risk smoke tests. Proof: synthetic parser negatives + actual reports in CI; trust runner/head and protected policy separately. See [guard the guardrails](07-GUARD-THE-GUARDRAILS.md), [mutation tests](../../../spring/testing/ai-assisted-testing/03-AI-GUARDRAILS.md).

[Surefire reports](https://maven.apache.org/surefire/maven-surefire-plugin/); [Failsafe](https://maven.apache.org/surefire/maven-failsafe-plugin/).

[AE-FLEET-09 BootUI](../fleet/09-BOOTUI-DIAGNOSTICS.md) adds a separate inventory for five local HTTP/MCP tests; the normal reactor manifest remains scoped to reactor tests.

[AS-SBX](../../security/sandbox/README.md) adds 22 Java cases to the reactor inventory (98 named unit contracts after AI-S12). Separate Docker runtime job verifies actual containment fixtures; no fake XML for non-JUnit controls.

[AA-01–11](../../agentic-systems/README.md) adds 33 named unit contracts (131 reactor names after AI-S13), with separate manifests for six real PostgreSQL Failsafe and two isolated Quarkus adapter tests.
