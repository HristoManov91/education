# AS-SBX-09 — Residual attack paths and secure artifact promotion

P1 · **SEC-RESIDUAL-PROMOTION**. AI-S41 22:46–30:25. [Lab](residual-lab/README.md) · [AS-SBX-08](08-HOSTILE-AGENT-THREAT-MODEL.md). Gross ran out of time before a live demo; Docker SBX setup is slide/conference explanation, not a reproduced demo.

## A sandbox ends at a boundary

A separate guest kernel does not prevent an authorized write to a shared workspace, an allowed remote service from making further requests, or the user's browser from loading content outside the worker boundary. Treat exported files, rendered content and remote results as untrusted. External monitoring and admission must remain outside the agent's write scope.

| Boundary | Defense | Evidence |
| --- | --- | --- |
| Git metadata | transfer reviewed immutable file blobs, not repository config/hooks | real Git status and exact candidate tree |
| UI output | safe plain text or restrictive Markdown renderer plus CSP | actual Chromium and local receiver counts |
| Approved network path | exact fixed route/method, reject redirects, separate downstream policy | actual local HTTP and independent service counters |
| Policy/CI | protect definitions and verifier; require exact reviewed revision | external admission and protected file checks |

## Git artifact promotion

Git local metadata and configuration are not ordinary tracked code; a clean status does not establish a clean execution environment. [Git hooks](https://git-scm.com/docs/githooks) and [core.hooksPath](https://git-scm.com/docs/git-config) are separate from a tracked source diff. Worktrees share certain metadata. Do not execute arbitrary hooks, copy .git, import agent-local config, IDE task definitions, build plugins, workflow changes or blindly extract an archive into a trusted workspace.

Our fixture creates two disposable repositories and an inert comment-only hook file; never executes it. The trusted promoter accepts a separately approved exact base/head, exact changed-path roster, ordinary nonexecutable blob types, bounded bytes and expected hashes. It reads Git objects rather than dirty worktree files, copies only approved bytes into an independently initialized receiver, and verifies the receiver tree and protected baseline. Deny missing/extra paths, stale head, wrong ancestry, executable or symlink modes, deletions and mismatched digest. Tests use synthetic text files, not a general untrusted Git parser or archive validator. No arbitrary source/build execution on host. In production isolate object ingestion and validation too, use immutable provenance/signatures, race-resistant paths and independent CI/human review; a digest alone is neither authenticity nor semantic correctness. See [AS-SBX-07](07-FACTORY-HANDOFF.md), [AE-GATE-07](../../agentic-development/quality-gates/07-GUARD-THE-GUARDRAILS.md).

## Rendering outside the worker

The browser may be a different principal with separate network permissions. Even an ordinary image can initiate HTTP without running script. Render plain text by default; if rich formatting is needed use a maintained parser, disable raw HTML and unwanted resource/navigation features, sanitize by sink and configure response-header CSP. CSP is defense in depth, not a data-loss guarantee; separate frame/navigation, forms, scripts and fetch policy. Do not put credentials in the model output at all.

The [browser fixture](residual-lab/browser_probe.py) uses Playwright/Chromium, two loopback HTTP listeners and a fixed harmless pixel with no user or secret data. It first confirms the receiver is reachable by a real image load, then renders the same fixture as escaped text, constrained Markdown and raw markup under CSP. Compare receiver counts after real page load and CSP violation evidence; recheck reachability at the end. Deny nonfixture network routes in the test harness; CSP is tested against an otherwise allowed local image, not against the route guard. No real user browsing, external requests or model injection. This does not certify a general HTML sanitizer, browser sandbox or all CSP directives. [Playwright](https://playwright.dev/python/docs/intro), [MDN CSP](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/CSP).

## Approved service is not universal authority

Use a typed operation with a preconfigured recipient, exact method/path and narrow payload; reject unapproved destinations and redirects, rather than proxy arbitrary URLs. A trusted service can still make its own requests; its own authentication, resource policy and egress must be reviewed. Follow [OWASP SSRF prevention](https://cheatsheetseries.owasp.org/cheatsheets/Server_Side_Request_Forgery_Prevention_Cheat_Sheet.html): validate canonical destinations and actual connection addresses, DNS/TLS/redirect/retry behavior, private and metadata networks, and egress policy. Our local Java test does not implement DNS/TLS or an SSRF exploit. It tests a fixed loopback route, denied wrong method/route, no forwarding after redirect, and independent receiver counters. Proxy environment guidance is not kernel enforcement. Reuse existing Docker network and credential tests; the remote service still owns its downstream policy.

## Operational decision

Review installed agent/tool/skills version, policy ownership, independent evidence, approval path, rollback and incident containment. Track file, process, network and tool outcomes without credentials, payloads or private code by default. Check actual run metadata rather than logs generated by the agent. No database-specific runtime change. For PostgreSQL/Oracle use existing isolation and least privilege material: [SEC-02](../../../spring/security/SEC-02-DEFENSE-IN-DEPTH.md). Do not use sandbox permission as DB authorization.

Practice: explain each positive/negative control and its boundary. Mark uncertain coverage as unknown; block high-risk release until necessary evidence exists. Use the manual assessment for actual vendor tools, not fabricated product ratings.

## AI-S42 — accountable autonomy extension

[AE-SCALE-08](../../decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md) binds candidate provenance to scope and review; existing safe blob promotion remains canonical.

## AI-S43 — extension lifecycle

[BBA-16](../../agentic-development/build-the-builder/16.md) adds an actual Chromium round trip, separate agent/UI bearer grants, fixed loopback routes and typed text events; no generalized OS network or browser isolation claim.

## AI-S47 — toxic-flow and curated skill admission

[AS-09/10](../09-MCP-SECURITY.md) add actual MCP composition and strict inert package/scan admission. An approved service or package is not authority for downstream effects; no new browser, network-sandbox or artifact promotion implementation.

## AI-S49 — shared responsibility and incident-derived controls

The historical [CamoLeak research](https://www.legitsecurity.com/blog/camoleak-critical-github-copilot-vulnerability-leaks-private-source-code) (published 2025-09-30) demonstrates why a trusted image proxy and CSP alone do not guarantee confidentiality across an agent/browser context boundary. Researcher reports a GitHub fix by 2025-08-14, involving disabling image rendering in Copilot Chat; do not infer present product behavior. [AS-01 source map](../lab/responsibility/SOURCES-AND-EVIDENCE.md) and existing Chromium/receiver tests are the reading and safe evidence. No original bypass or attack sequence is reproduced.
