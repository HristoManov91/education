# Spring Security — learning path

## P1: Application Security & Software Supply Chain (Devoxx 2026)

- [SEC-01–08 curriculum and OWASP Top 10:2025 evidence map](SECURITY-CURRICULUM.md): всички осем глави, източници, граници на доказателствата и учебен ред.
- [SEC-01 — Fail-closed permissions / OWASP A10](threat-modeling/FAIL-CLOSED-PERMISSIONS.md): Java 25 unit lab, explicit allow, null, timeout, cancellation and no-write proofs.

- [SEC-02 — Defense in Depth](SEC-02-DEFENSE-IN-DEPTH.md): PostgreSQL/Oracle grants, Redis ACL, network policy.
- [SEC-03 — Secure CI/CD](SEC-03-DEVSECOPS.md): evidence gate, trust boundaries.
- [SEC-04 — Maven supply chain](../../java/build/reproducible-maven/SEC-04-MAVEN-SUPPLY-CHAIN.md) · [SEC-05 — JAR signing](../../java/build/reproducible-maven/SEC-05-JAR-SIGNING.md).
- [SEC-06 — Security monitoring](SEC-06-DETECTION-ALERTING.md) · [SEC-07 — CVE prioritization](SEC-07-VULNERABILITY-MANAGEMENT.md) · [SEC-08 — AI/cloud posture](SEC-08-AI-CLOUD-POSTURE.md).
- [NotebookLM / упражнения](SECURITY-NOTEBOOKLM.md).

## P1: Bootiful Security (Devoxx 2026)

- [Bootiful Security — practical Spring Security 7 lab](bootiful-security/README.md): AuthN/AuthZ, bcrypt/DelegatingPasswordEncoder, local-only OTT, step-up MFA, secure defaults and HTTP tests.
- [OAuth2/OIDC → BFF/TokenRelay → MCP](bootiful-security/OAUTH2-BFF-MCP.md): доверителни граници и архитектурни модели (документирани, не fake runnable services).
- [Exercises и active recall](bootiful-security/EXERCISES.md): проблеми, отрицателни тестове и Senior review въпроси.

## P2: Post-Quantum Cryptography (Devoxx 2026)

- [Post-Quantum Cryptography — ML-KEM, HKDF, AES-GCM и ML-DSA, Java 25 JUnit lab](post-quantum-cryptography/README.md): HNDL threat model, decision contract и negative tests.
- [Post-Quantum TLS 1.3, Gateway и production migration](post-quantum-cryptography/TLS-AND-MIGRATION.md): negotiated groups, classical fallback, signing/PKI boundaries (manual checklist).
- [Упражнения](post-quantum-cryptography/EXERCISES.md) · [NotebookLM prompt](post-quantum-cryptography/NOTEBOOKLM-PROMPT.md).

**Принцип:** authentication identity, authorization decision и factor strength са отделни concerns. В production предпочитай управляван Identity Provider, когато нямаш добра причина да поддържаш identity инфраструктура сам.

Свързани теми: [Spring Testing](../testing/ai-assisted-testing/README.md), [Spring Reliability](../reliability/idempotency/README.md), [AI Agentic Development](../../ai/agentic-development/README.md).
