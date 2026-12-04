# AS-SBX · Canonical security contracts

Our teaching adaptation, not Docker's internal implementation. Identities, approved routes, secret IDs, approved artifact metadata and actual manifest measurements originate from trusted host policy, not from sandbox/model inputs.

| ID | Expected |
| --- | --- |
| SBX-01 | Route binds exact server/repository/operation/method/URI; only HTTPS, simple canonical path, no query/userinfo/fragment/other port; only configured exact route admitted. |
| SBX-02 | Session and task must match active grant; at expiry or revocation deny before credential lookup; unauthorized routes never reserve calls. |
| SBX-03 | Reserve one call atomically before lookup/dispatch; no concurrent double use; timeout/failure consumes permit; revocation blocks new admission, not already reserved/in-flight effects. |
| SBX-04 | Host resolves credential and builds header only after admission. Untrusted caller cannot choose secret/header. Status only; no automatic follow-up redirects, raw response or secret-bearing exception. Trusted mock transport; no real TLS/HTTP. |
| SBX-05 | GET has empty body; POST body bounded to 4096 Java chars in this fixture. Actual service schema/field-level auth, data-classification, UTF-8 bytes and idempotency remain external. |
| SBX-06 | Exact SHA-256 digest of fixture bytes; trusted normalized actual manifest must respect approved runtime/mount/route/credential/resource ceiling, non-root/no-new-privileges/default-deny and no host daemon. Host home/SSH/socket forbidden even if mistakenly approved. |
| SBX-07 | Handoff receipt binds expected task, producer, recipient, design revision, head, digest and classification; check received bytes, size and max permitted class. Sender cannot relabel; stale or changed evidence denied. Receipt is not execution permission or authentication. |
| SBX-08 | Real container positive: approved fixture readable, tmpfs writable, nonroot, no effective caps, no-new-privileges. Deny writes to readonly mount/root, no host socket or fixture secret; inspect CPU/memory/pids config. |
| SBX-09 | Private internal network live HTTP fixture reachable by allowed container, same IP unreachable from network-none container; recheck positive to rule out dead service. No public network probe. |

Independent cases: reviewer with only READ cannot CREATE_PR even on same host; wrong task/repo/path → deny before lookup; limit 1 and two competing calls → exactly one dispatch. SHA256("abc") = ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad; changed bytes reject. Receipt T1/design-v2/head-2/INTERNAL → same bytes at head-1 or relabelled PUBLIC reject.

Boundaries: no real JWT/secret store, trusted transport authentication/redirect implementation, DNS/TLS/SSRF protection, sandbox config parser, manifest signature, TOCTOU-free artifact storage or process cancellation. Inputs are small fixtures; real artifacts must be immutable between verify/consume. Model checks logical mount IDs, not real filesystem path/symlink resolution. Non-root/no-new-privileges are our synthetic worker policy, not a claim that SBX microVM prohibits guest sudo. Use real runtime proof and existing [AS-09](../09-MCP-SECURITY.md). No absolute security guarantee.
