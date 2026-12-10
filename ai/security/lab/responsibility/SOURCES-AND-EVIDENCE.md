# AI-S49 — source, advisory and evidence map

[Makan Sepehrifar — Who to blame? The AI, The Programmer, or The Prompt?](https://www.youtube.com/watch?v=VmPMUGImB-M), Devoxx Belgium 2026 recording published October 9, 2026. Exact supplied English auto-generated SRT reopened 2026-12-10: 66,551 UTF-8 bytes/characters, 1,004 cues, 00:00:03.274–39:52.520, SHA-256 a7d7c7d2e12bc0d82b66f02e839e92bfc0597b4b6a932ff0d02914d753d190d9. Transcription variants include CamoLeak, Ollama, AWS, Claude, CVSS and IDE. Approximate time ranges.

| Time | Conference observation (not an independent vulnerability test) | Placement |
| --- | --- | --- |
| 00:03–06:00 | Courtroom format, three stakeholder roles, no blame culture | AS-01 |
| 06:00–12:13 | CamoLeak: mixed PR context, browser and trusted intermediary boundaries | AS-SBX-09 |
| 12:13–17:10 | Ollama: local service exposure, artifact validation and responsibility | BBA-14, AS-SBX-03 |
| 17:10–23:12 | AWS MCP: classic command injection in tool implementation | AS-05, AS-09 |
| 23:12–28:11 | IDE settings and self-modification of safeguards | AE-GATE-07 |
| 28:11–31:43 | Invisible collaborator, shared repository context and model-poisoning discussion | AS-02/04, Instruction Layers |
| 31:43–35:05 | Mental model gap | AS-SBX-08 |
| 35:05–39:52 | Shared responsibility, safe consumption and community reporting | AS-01, AE-SCALE-08 |

## Primary sources checked 2026-12-10

| Topic | Verified scope and correction |
| --- | --- |
| [Legit Security CamoLeak research](https://www.legitsecurity.com/blog/camoleak-critical-github-copilot-vulnerability-leaks-private-source-code) | Omer Mayraz reports a June 2025 discovery; published September 30, 2025. Researcher-reported CVSS 9.6; GitHub reported a fix by August 14, 2025, described as disabling image rendering in Copilot Chat. Do not infer the current rendering behavior, universal attack success or that no other mitigation was possible. |
| [Ollama CVE-2024-37032 / GHSA-8hqg-whrw-pv92](https://github.com/advisories/GHSA-8hqg-whrw-pv92) | Affected before 0.1.34; patched in 0.1.34; advisory documents invalid digest-format handling during model path resolution. Do not interpret digest validation as a cryptographic signature or treat a historical fixed release as a current safe deployment. [Official local API authentication](https://docs.ollama.com/api/authentication) states local API needs no authentication; [FAQ](https://docs.ollama.com/faq) documents configuration. Binding inside a container and publishing a host port are different decisions. |
| [CVE-2025-5277 CNA record](https://github.com/CVEProject/cvelistV5/blob/main/cves/2025/5xxx/CVE-2025-5277.json) | Vendor alexei-led, product aws-mcp-server, affected before 1.3.0; CNA Snyk, CVSS 3.1 9.6, CVSS 4.0 9.4. This is a community project, not verified official Amazon AWS MCP. No actual AWS or shell operation is performed. |
| [CVE-2025-53773 Microsoft advisory](https://msrc.microsoft.com/update-guide/vulnerability/CVE-2025-53773) / [CNA record](https://github.com/CVEProject/cvelistV5/blob/main/cves/2025/53xxx/CVE-2025-53773.json) | GitHub Copilot and Visual Studio, Microsoft Visual Studio 2022 17.14.0 to before 17.14.12, published August 12, 2025. CNA CVSS 3.1 7.8, CWE-77. The talk mixes VS Code and Visual Studio, and generalizes IDE settings behavior; do not treat its settings details or patch narrative as independently established for every IDE. |
| [CVE-2025-59145 advisory](https://github.com/advisories/GHSA-5fvm-p68v-5wmh) | This identifier belongs to the color-name npm package incident, not CamoLeak. Do not attach this CVE to CamoLeak. |
| [Anthropic et al., small samples and poisoning](https://www.anthropic.com/research/small-samples-poison), October 9, 2025 | Joint experimental study: roughly 250 documents produced a narrow low-stakes backdoor in studied 600M–13B parameter models. Larger frontier models and more harmful behaviors were not established by this study. Not the same mechanism as inference-time prompt injection or RAG poisoning. |

No independent CVSS reassessment or current vulnerable deployment is inferred. Score/version/source distinctions matter. Lecture-reported audience votes, PR-size growth, other plugin incidents and generalized statements about inevitability are not reproduced statistics. No exploit steps, payloads, original vulnerable code, scripts, live attack or training-data backdoor exercise. The new fixtures are independently authored defensive exercises, with synthetic trusted policy/identity/receipt inputs. Runtime only via local tests and CI. Existing AS-SBX-09 browser/egress, AI-S47 MCP gateway, AI-S48 OPA, protected test/Git and Docker isolation evidence are linked instead of recreated.
