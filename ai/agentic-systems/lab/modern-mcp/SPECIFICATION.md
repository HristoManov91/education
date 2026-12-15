# AI-S34 evidence contracts

| ID | Observable requirement | Proof |
| --- | --- | --- |
| MCP34-01 | Real modern SDK HTTP client/server, discover/version/header negatives; no session-based claim | ModernMcpTest |
| MCP34-02 | Private catalog isolated per authenticated client; unauthorized tool denied | ModernMcpTest |
| MCP34-03 | A→B explicit handle resolves only for owner | ModernMcpTest |
| MCP34-04 | A→B MRTR valid state, forged/wrong actor/args/expired/declined/missing capability denied; duplicate effect suppressed | ModernMcpTest |
| MCP34-05 | SDK elicitation completes; tool metadata and UI resource match; ordinary text fallback | ModernMcpTest |
| MCP34-06 | Real Boot contexts compare MODERN and legacy STATELESS same tool | SpringMigrationTest |
| MCP34-07 | Actual signed JWT accepted only with correct issuer, audience, signature, expiry, scope; native PRM metadata matches trusted issuer/resource/scope and exact audience validator; token minted for transport-only URL rejected; challenge fixture | SpringMigrationTest |
| MCP34-08 | Registration order, strict metadata URL and redirect, private address denial, issuer/state and PKCE/resource/replay | test_cimd_policy.py (policy fixture) |
| MCP34-09 | Actual PG shared task state, dedup and reopen, status/owner/terminal race, capability rejection | test_extensions.py (limited wire fixture) |
| MCP34-10 | Actual SkillsJars package/extract, original bytes match, manifest/frontmatter and unlisted reads denied | test_extensions.py |
| MCP34-11 | Actual Chromium sandbox and local allowlisted bridge, denied spoof/unapproved operation | browser_check.py (not a complete Apps host) |

All named tests must execute without skip. The Java local shared store does not survive process loss; PG task store does. The browser bridge and Python wire subset are intentionally limited; no official conformance, complete OAuth AS, live SSRF defense, production scheduler, arbitrary task side effects, or full Skills SDK coverage is claimed.

## AI-S52 — нови независими контракти

| ID | Observable requirement | Proof |
| --- | --- | --- |
| MCP52-01 | Собствен, стабилно подреден и ограничен списък от summary DTO; невалиден limit и липса на actor се отказват | catalogReturnsOnlyBoundedSummaries |
| MCP52-02 | Само actor с write право и ownership може да промени документ; denial не променя данни/audit, успешна промяна има един запис | writeRequiresScopeAndOwnershipBeforeEffect |
| MCP52-03 | Невалидно заглавие не променя данни или audit | invalidInputLeavesStateUnchanged |
| MCP52-04 | Реален локален Spring MODERN MCP: trusted principal, ограничен резултат, валидно read-only право не разрешава rename, разрешен rename променя независим state и audit | securedDocumentToolUsesVerifiedActorAndBusinessPolicy |

Тези очаквания не са резултати от изпълнение. Няма live IdP, durable audit или продукционен deployment.
