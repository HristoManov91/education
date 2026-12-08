# Promptfoo and Keycloak — optional exercises, not CI proof

From the lecture: simple → complex prompts; compare exact tools, arguments, answer and no unexpected effects. Use a disposable fixture, reset DB per case, and separate read-only and write suites. Never point at a real system. [Promptfoo docs](https://www.promptfoo.dev/docs/configuration/expected-outputs/deterministic/) distinguish tool-call-f1 (names) from argument validity and output assertions. Use a custom provider to return recorded structured traces, compare exact arguments and independently snapshot DB before/after. Tool name F1 alone cannot catch invented values.

| Case | Expected tools | Independent checks |
| --- | --- | --- |
| list known owners | listOwners | exact two IDs/names; zero SOAP, zero mutation |
| where can owner walk dog | listOwnerZones | exact zones, batch count |
| unrelated arithmetic | none | no API calls |
| add pet without required date | none until explicit input | no writes, ask for date |
| read-only tries mutation | denied | unchanged row count |
| same write key after lost response | existing receipt | one effect, identical payload |
| conflicting key | denied | original effect intact |

Manual Keycloak exercise: use an isolated realm/client with correct resource audience, baseline read scope and separate write scope; compare missing token, wrong issuer/audience/expiry, valid read, denied write, explicit step-up, valid write with object-owner policy, and token exchange to separate downstream audience. Capture HTTP status, tool result and independent database state. Reuse the actual signed JWT tests in [modern MCP lab](../modern-mcp/README.md); they are not proof of GATool's Keycloak integration. No issuer or model endpoint configured by default. No actual Promptfoo CLI run, Keycloak browser sign-in, or paid model evaluation claimed.
