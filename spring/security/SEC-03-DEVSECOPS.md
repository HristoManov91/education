# P1 · SEC-03 — Secure CI/CD, DevSecOps и security gates

> [Лекция](https://www.youtube.com/watch?v=Upd5ZqUn1qY), ~32–51 min: four-eyes review, shift left, scanning, reachability. Допълнение: GitHub Actions trust boundaries и наш synthetic evidence gate.

## Реален казус
PR е зелен, но scanner е пропуснат по условие; после е публикуван друг image. Security е свойство на точния release, не на badge. Разделяме проверки по вход и момент.

| Контрол | Какво проверява | Кога / инструменти | Какво НЕ доказва |
| --- | --- | --- | --- |
| Threat modeling | Design/trust boundaries | Преди код, STRIDE | Реално enforcement |
| Secret scanning | Изтекли secrets | Pre-commit/PR, Gitleaks | Липса на всички secrets; rotate/revoke при leak |
| SAST | Source/data-flow patterns | PR, CodeQL/SonarQube | Runtime correctness |
| SCA | Dependency inventory/advisories | Build, OWASP Dependency-Check/Dependency-Track | Exploitability |
| DAST | Работещо приложение в authorized test env | Test deployment, ZAP | Всички code paths |
| IaC/image scan | Policy misconfig и OS/runtime packages | Build/deploy, Checkov/Trivy | Business authorization |
| SBOM/signature | Component identity/authenticity | Release, CycloneDX/Syft, signing | Zero vulnerabilities |

## Bad → good
Bad: scanner exit ignored, missing report treated as pass, scanner checks tag while deploy changes it. Good: source commit and immutable release digest, expected checks, verified attestations, explicit review policy, fail-closed when evidence is unavailable. [ci_gate.py](engineering-labs/ci_gate.py) + [8 offline tests](engineering-labs/test_ci_gate.py) enforce missing/duplicate/stale/failed evidence rejection. Synthetic normalized PASS fields are **not trusted scanner data**, no automatic attestation verification. Production needs authenticated builder identity, provenance, independent reviewer and signed release evidence; severity exceptions with scope, owner, evidence and expiry (SEC-07).

```bash
python3 -m unittest discover -s spring/security/engineering-labs -p 'test_*.py'
```

## GitHub Actions
- Untrusted PR: `pull_request`, read-only contents, no privileged secrets or deploy, ephemeral runner. Do not execute untrusted PR head in privileged `pull_request_target` context. Keep release workflow separate, protected branch/environment, explicit approvals.
- Do not interpolate untrusted issue/PR text into shell. Pass structured input as data. Avoid persistent checkout credentials; `persist-credentials: false`. Use least privilege for token/runner/service accounts; pin external actions to reviewed immutable SHAs and review update diffs. Caches/artifacts from untrusted jobs are not release evidence by themselves.
- [Targeted security workflow](../../.github/workflows/security-engineering.yml) runs our local lab controls; **does not run commercial tools, DAST, SAST or real SCA**. Tool selection is a manual decision, no scanner silently enabled across repository. Existing workflows are not audited as a whole by this lesson.

## Decision contract
Problem: unsafe release despite green CI. When: every build/release with external input/artifacts; not every small PR needs slow DAST, but release evidence must be complete. Gain: auditable risk reduction; cost: latency, triage, false positives, maintenance. Simpler: scoped token, mandatory review, build/test and one well-understood scanner, then add coverage. Proof: reject mismatched/absent/duplicate findings; real scanner execution is separate. Exit checklist: required check actually ran? subject matches? trusted report? exceptions bounded? separate privileges? immutable deploy?

## Оригинални източници
- [Soroosh Khodami — Devoxx 2026](https://www.youtube.com/watch?v=Upd5ZqUn1qY).
- [GitHub Actions secure use](https://docs.github.com/en/actions/reference/security/secure-use), [OWASP DevSecOps Guideline](https://owasp.org/www-project-devsecops-guideline/).
- [SLSA](https://slsa.dev/spec/), [OWASP ZAP](https://www.zaproxy.org/docs/), [CodeQL](https://codeql.github.com/docs/).
- [Image hardening](../testing/testcontainers/JAVA-IMAGE-HARDENING.md), [SBOM accuracy](../testing/testcontainers/SBOM-ACCURACY.md), [CI efficiency](../../java/build/reproducible-maven/CI-EFFICIENCY.md).

## AE-GATE-07 — Protect the guardrails themselves

[Scope drift, baseline inventory and negative controls](../../ai/agentic-development/quality-gates/07-GUARD-THE-GUARDRAILS.md). Candidate CI is not its own authority; external review/permissions and provenance remain necessary.
