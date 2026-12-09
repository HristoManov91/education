# AI-S41 — Residual boundary evidence

[AS-SBX-08](../08-HOSTILE-AGENT-THREAT-MODEL.md) · [AS-SBX-09](../09-RESIDUAL-ATTACK-PATHS.md) · [Sources](SOURCES-AND-EVIDENCE.md) · [Contracts](SPECIFICATION.md) · [Taxonomy worksheet](TAXONOMY-WORKSHEET.md) · [Recall](NOTEBOOKLM.md).

Java 25 / JUnit 5.11.4 isolated lab, no global dependency upgrades. Independent capability/policy assessment and local HTTP route/redirect controls. Python 3 actual Git with trusted synthetic text files, inert hook metadata, exact immutable blob promotion; actual Chromium via Playwright Python 1.56.0 with markdown-it-py 3.0.0 (historical pinned fixture versions, not latest). Existing Docker and credential proof reused. Run only on a disposable runner with no production credentials. No arbitrary untrusted code, malware, exploit reproduction, model, Codex or paid calls.

```bash
mvn -B -ntp -f ai/security/sandbox/residual-lab/java/pom.xml clean test
cd ai/security/sandbox/residual-lab
python3 -m unittest -v test_promotion.py
python3 -m pip install -r requirements.txt
python3 -m playwright install --with-deps chromium
python3 -m unittest -v browser_probe.py
```

Dependency/browser/image installation may access registries; runtime fixture network is loopback-only for browser/HTTP and private network for existing Docker runner. Playwright Chromium uses its test launch defaults, not a proof of Chromium OS isolation. No live vendor sandbox, production-grade Git object importer, universal HTML sanitizer, DNS/TLS gateway, secret vault, PG/Oracle runtime or performance claims. Evidence means successful named checks, not complete security.
