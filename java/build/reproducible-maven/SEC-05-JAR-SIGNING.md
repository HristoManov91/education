# P1 · SEC-05 — Java Artifact Signing & Verification

> [Лекция](https://www.youtube.com/watch?v=Upd5ZqUn1qY), ~2:31–2:33 и 2:39–2:46, artifact signing. JDK 25 standard CLI; toy JAR, not a full Spring Boot deployment.

## Вход
Reproducible build produces an approved JAR. Distribution accepts unsigned or changed bytes because it trusts the filename. A checksum downloaded from the same untrusted location proves neither publisher nor trusted build. Bad: run with any certificate or ignore verification warning. Good: trusted public certificate/identity anchored independently, strict signature verification before promotion, exact digest, provenance and deploy gate. Signing after packaging; if repackaging changes contents, verify the final artifact.

| Property | Mechanism | Limit |
| --- | --- | --- |
| Byte identity | SHA-256 of exact file | Trusted expected digest needed |
| Integrity and signer | JAR signature, signed entry digests | Need trust policy, strict verification, coverage |
| Provenance | Trusted signed builder attestation | Does not prove business correctness |
| Runtime image | Image signature/digest, admission | Different artifact from JAR |
 
## README → real CLI proof
[Script](../../../spring/security/engineering-labs/jar-signature-proof.sh) creates two ephemeral PKCS12 signing keys, exports approved public certificate to independent truststore, signs a harmless archive, uses `jarsigner -verify -strict ... approved`. No keys are committed. 
```bash
bash spring/security/engineering-labs/jar-signature-proof.sh
```
Expected: approved accepted; unsigned, other signer, modified signed content, appended unsigned entry all rejected. Strict exit status matters, not text “jar verified” alone. Production verifier must consider entry coverage, approved signers, expiry, timestamp authority, revocation and algorithm policy; signers/keys under KMS/HSM or protected release environment, not this demo passphrase. Signing isn't encryption, SBOM, malware scanning or proof of trust in code. Spring Boot nested JAR loading and application startup do not automatically enforce this external trust policy. Verify at build promotion/deploy boundary, include exact deployed artifact digest. 
   
## Decision contract
When: distribution of JAR/plugins or high-value release; when not: toy module does not require long-lived PKI; use an ephemeral lab instead. Gain: origin/integrity assurance under trust policy; cost: rotation, certificate/TSA, key custody, failed deployments, signatures may change bytes after reproducible build. Simpler: independently authenticated digest in controlled artifact registry, with threat model; no authenticity claim for bare checksum. Proof: real CLI 1 accept/4 reject; no PKI/HSM/TSA or signed OCI image claim. Exit: prove signer, coverage, digest, provenance and key lifecycle before execution, not just “signed”.
   
## Оригинални източници
- [Soroosh Khodami — Devoxx 2026](https://www.youtube.com/watch?v=Upd5ZqUn1qY).
- [JDK 25 jarsigner](https://docs.oracle.com/en/java/javase/25/docs/specs/man/jarsigner.html), [keytool](https://docs.oracle.com/en/java/javase/25/docs/specs/man/keytool.html), [JAR specification](https://docs.oracle.com/en/java/javase/25/docs/specs/jar/jar.html).
- [SLSA provenance](https://slsa.dev/spec/), [Reproducible Builds](README.md), [Image signing](../../../spring/testing/testcontainers/JAVA-IMAGE-HARDENING.md).
