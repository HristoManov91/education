# AS-03 · Chat Memory Integrity & Poisoning (P1)

## Казус
SQL injection, прекомерни DB права или компрометиран writer променят историята на разговор. Дори след поправка на първоначалната уязвимост, агентът може след време да прочете вече манипулирания контекст. Не всяко poisoning изисква storage tampering: напълно легитимен user message може да съдържа вредна инструкция.

Първо поправи SQL injection (parameterized queries), отдели DB writer/read grants, tenant/subject/session ACL и раздели trusted policy от memory. Допълнителният контрол е message authentication. Hash без тайна открива случайна повреда, но атакуващ writer може да го преизчисли. HMAC използва споделен secret и защитава integrity при компрометиран store, ако key и signer остават доверени. Digital signature е вариант при различни signing и verifying authorities; verifier няма private key. Encryption решава confidentiality; AEAD осигурява и authenticated encryption при коректна употреба.

```mermaid
flowchart LR
  W["Trusted memory writer"] --> C["Canonical envelope + HMAC"]
  C --> DB["Untrusted storage"]
  DB --> V["Verify MAC, identity, revision"]
  K["Separate key store"] --> C
  K --> V
  F["Trusted freshness state"] --> V
  V -->|"valid"| M["Untrusted content for model"]
  V -->|"invalid"| Q["Isolate / reset / incident"]
```

[ConversationIntegrity.java](lab/src/main/java/bg/hristomanov/education/aisecurity/ConversationIntegrity.java): HmacSHA256, length-prefixed strict UTF-8, role/order/message count, tenant, subject, conversation, revision, key ID и domain tag. Сравняваме tags с MessageDigest.isEqual. Подменен role, reorder, truncation и transplant се засичат. Валидно старо копие може да се replay-не, затова expected revision трябва да идва от независимо доверен freshness store. Ако и той бъде компрометиран, гаранцията отпада. Rotation: нови записи с active key, временно приемаме старите, migration/re-sign само след успешно verify; retire/revoke по политика. Ключове в KMS/secret manager; никога в DB реда или prompt. При invalid MAC fail closed за affected history, не „поправяй“ чрез подписване на повредения запис.

## Decision cards
HMAC за чувствителна persistent memory, когато trust в store е по-нисък от trust в приложението. Не е достатъчен при компрометиран signer, legit malicious text или ако трябва confidentiality. Печелим tamper evidence; губим key lifecycle, verification CPU и write consistency. Алтернативи: минимална/no memory, append-only audited storage, AEAD, подписи между независими системи. Trusted revision изисква atomic write/freshness protocol (не е реализиран тук); за кратка stateless сесия може да е излишен. Не съхранявай пълна история без retention need.

## Доказателство
[SecurityBoundaryTest.java](lab/src/test/java/bg/hristomanov/education/aisecurity/SecurityBoundaryTest.java): hmacDetectsChangedRoleTextOrderAndTruncation, hmacRejectsTransplantAndRollbackWithTrustedRevision, rotation, malformed tag/Unicode, signedContentCanStillBeUntrusted. Тестовите ключове са фиктивни. Това не е криптографски protocol audit и не реализира KMS, DB, distributed atomicity или encryption. [JDK Mac](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/javax/crypto/Mac.html).

[AI Security index](README.md) · [Sources and evidence](SOURCES-AND-EVIDENCE.md) · [Exercises](EXERCISES.md)


Runtime session events, active view, scoped recall and separate JDBC persistence: [SA-HARNESS-03](../agentic-systems/spring-harness/03-SESSION-COMPACTION-RECALL.md); local long-term memory and AutoDream boundary: [SA-HARNESS-12](../agentic-systems/spring-harness/12-LONGTERM-MEMORY.md).
