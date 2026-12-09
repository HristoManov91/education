# AI-S41 — Sources and evidence

[Richard Gross — Secure Your Coding Agent Like It’s Malware](https://www.youtube.com/watch?v=GLJGhkxMdgU), [Devoxx session](https://m.devoxx.com/events/dvbe26/talks/7011/secure-your-coding-agent-like-it-s-malware). Exact supplied auto-generated SRT reopened 2026-12-09: 45,464 characters, 663 cues, 00:00:03.274–30:25.560. Caption names (MaibornWolff, Claude, OWASP, SBX, Playwright) contain transcription errors. Approximate ranges.

| Time | Source observation | Placement |
| --- | --- | --- |
| 02:56–05:52 | Harness/model/tool execution loop | AS-SBX-08; AFP-04 remains canonical |
| 05:52–09:14 | Training data, poisoning, supply chain, harness vulnerabilities | AS-SBX-08; existing AS threat model |
| 09:14–16:47 | Indirect injection and limits of model defenses | AS-02/AS-SBX-08 |
| 17:04–18:02 | Lethal Trifecta and capability separation | AS-SBX-08 |
| 18:13–22:42 | Built-in sandbox, containers, VM/microVM trade-offs | AS-SBX-01/08 |
| 22:46–25:22 | Hardening, external credential injection, filesystem/network/monitoring | AS-SBX-03/08 |
| 25:55–28:40 | SBX kits, custom environment, credentials, firewall | existing AS-SBX-02/04/06 |
| 28:40–30:25 | Allowed intermediary, Git hooks, UI image loading, normalization of danger | AS-SBX-09 |

Independent supplementary references: [later November 4 slides v1.5](https://speakerdeck.com/richargh/secure-your-coding-agent-2026-11-code-dot-talks-en) are a different revision; [Agent Sandbox Taxonomy](https://github.com/kajogo777/the-agent-sandbox-taxonomy) 7 layers, 7 threats, strength/granularity/portability inspected 2026-12-09; [Lethal Trifecta](https://simonwillison.net/2025/Jun/16/the-lethal-trifecta/); [Claude Code sandbox documentation](https://code.claude.com/docs/en/sandboxing); [Docker isolation](https://docs.docker.com/ai/sandboxes/security/isolation); [Firecracker design](https://github.com/firecracker-microvm/firecracker/blob/main/docs/design.md); [Git hooks](https://git-scm.com/docs/githooks); [OWASP SSRF prevention](https://cheatsheetseries.owasp.org/cheatsheets/Server_Side_Request_Forgery_Prevention_Cheat_Sheet.html); [Playwright Python](https://playwright.dev/python/docs/intro); [MDN CSP](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/CSP). Taxonomy elaboration comes from the supplementary source, not a claim that the SRT exhaustively presents it. Product settings change: verify installed version. Speaker's incidents, reported percentages and escape research not reproduced. No instructions to exploit systems or reuse malicious payloads. Stage demo skipped; no actual Docker SBX/microVM, model or paid request. All new code uses independent fixed harmless local fixtures; CI determines execution evidence.
