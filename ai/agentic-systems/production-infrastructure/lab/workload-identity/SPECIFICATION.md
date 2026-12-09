# Independent contracts — AI-S40

| ID | Contract | Evidence |
| --- | --- | --- |
| WIF-01 | Anthropic and OpenAI JSON grants are distinct; exact mapping and service account | FederationTest |
| WIF-02 | Signed JWT issuer/audience/subject/signature/time checks and invalid grant denied | FederationTest |
| WIF-03 | Cached JWKS rotation and retirement, unknown kid bounded refresh | FederationTest |
| WIF-04 | File source reread on renewal, access expiry and refresh margin independent | FederationTest |
| WIF-05 | 100 concurrent callers share one successful exchange per refresh wave | FederationTest |
| WIF-06 | Provider timeout/error/malformed response fail closed; cooldown, no fallback | FederationTest |
| WIF-07 | Isolated account/provider caches and exact allowed route | FederationTest |
| WIF-08 | Spring AI actual HTTP bearer injection, exact endpoint, no static key or assertion downstream | FederationTest |
| WIF-09 | Audit metadata and exceptions do not expose credentials; mapping disabled prevents renewal | FederationTest |
| WIF-10 | Real kind pod has projected bound SA JWT; TokenReview verifies target audience/subject and rejects wrong audience | platform/kind_probe.py |
| WIF-11 | Actual SPIRE node bootstrap and Unix workload registration; JWT-SVID fetch and validation plus negative controls | platform/spire_probe.py |
| WIF-12 | External provider/Quarkus/OpenShift migration checklist is manual | PLATFORM / MIGRATION |

An issued token may survive mapping revocation; no claim of immediate revocation. CI evidence is local and synthetic; no production security certification.
