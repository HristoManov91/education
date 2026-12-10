# AGW-08 · Versioned skills, provenance и release gates

P1 · [Jeremy Adams — Agents Shouldn't Control Control Flow](https://www.youtube.com/watch?v=oey2TbFvfWE), 06:07–13:00, 36:00–40:24. Всяка интерпретация на бизнес evidence идва от owning team: finance, legal, operations, platform, security. Skills трябва да са versioned и reviewed, а не избрани от неограничено интернет търсене.

В нашата fixture skill metadata съдържа name, version, owner и SHA-256 на точното UTF-8 body. [Finance skill](lab/src/test/resources/approved-skills/invoices-interpretation/v1.md) е прост текст за интерпретация, не executable Agent Skills package. [Release manifest](lab/src/test/resources/reviewed-release-v1.properties) отделно pin-ва graph digest, compiler version, source digest, reviewer и всички четири approved skills. [Golden Java source](lab/src/test/resources/reviewed-exposure-v1.java.txt) се сравнява byte-for-byte като UTF-8 text. Тестът чете manifest, а не преизчислява expected values от новия graph. Runtime проверява body hash, owning team и exact approved metadata; tampered source с нов hash не може да се compile-не чрез този API.

Release contract:
- Discovery labels и candidate validation са input към review, не authority.
- Отговорен team проверява data/source/skill changes и grants.
- CI проверява graph, canonical generated source, named tests и drift. Промяна на golden manifest изисква отделно review на очакванията.
- Доверен release registry съдържа подписан/immutable artifact и approval identity; runtime не приема manifest от client/model.
- Revoke active grants независимо от наличието на одобрен artifact.

Учебният manifest е статична, synthetic approval fixture; няма цифров подпис, действителен team approval workflow или GitHub protected-release attestation. SHA-256 открива несъответствие спрямо доверена стойност, не доказва authenticity на самата стойност. В production bind release към source commit, build/toolchain, artifact digest, environment, approval policy и signer. Не регенерирай golden files автоматично, за да стане CI green.

Свързано: [AS-10 skill supply chain](../../security/10-SKILLS-SUPPLY-CHAIN.md), [release skills](../../agentic-development/fleet/07-RELEASE-SKILLS.md), [documentation gates](../../../docs/documentation-engineering/README.md).

## AI-S43 — extension lifecycle

[BBA-15](../../agentic-development/build-the-builder/15.md) extends reviewed release to catalog refresh, source/digest pinning and version-bound offline activation. A changed artifact needs new approval.

## AI-S47 — toxic-flow and curated skill admission

[AS-10](../../security/10-SKILLS-SUPPLY-CHAIN.md) adds a separate synthetic scanner receipt contract bound to exact origin/version, bytes, full file coverage, policy and freshness. A changed receipt or package requires explicit review; revocation blocks later activation. No live scanner, actual approval service or execution.

## AI-S48 — governed software factory

[AGW-10](10-SOFTWARE-FACTORY.md) distinguishes shared team definitions/skills/guardrails/workflow fingerprints from project-specific approved specs. Configuration drift prevents new execution; it does not cancel in-flight work. Existing reviewed artifacts and AI-S47 scan admission remain canonical.
