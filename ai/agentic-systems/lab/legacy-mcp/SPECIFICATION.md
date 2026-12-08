# AI-S37 independent acceptance contracts

| ID | Contract | Evidence |
| --- | --- | --- |
| LEG-01 | Name-only selection yields two exact owners and zero SOAP calls | FacadeTest |
| LEG-02 | Zone selection resolves both owners in one batched synthetic SOAP call, exact result | FacadeTest |
| LEG-03 | Invalid field fails before backend call | FacadeTest |
| LEG-04 | Actual curated MCP list contains only reviewed reads, not mutation | FacadeTest |
| LEG-05 | Actual MCP tool returns reviewed projection and calls downstream | FacadeTest |
| LEG-06 | Unknown tool or invalid argument cannot execute any write or read | FacadeTest |
| LEG-07 | Dynamic parser rejects mutation, fragment, alias flood, unknown field and over-budget query before dispatch | DynamicPolicyTest |
| LEG-08 | Known allowed query and discovery exact expected coordinate in large synthetic catalog; actual dynamic tool registration with zero dispatch | DynamicPolicyTest, FacadeTest |
| LEG-09 | PG unique request replay has one effect; changed payload conflicts, invalid missing value denied | PostgresEffectTest |
| LEG-10 | Lost response after committed effect reconciles by same key; no duplicate | PostgresEffectTest |
| LEG-11 | No model/provider call; original demo not claimed | POM, fixture and CI review |

Contracts are independent of answer wording. A local policy fixture is not production OAuth, a synthetic SOAP message is not original WSDL, and structural admission is not a cost guarantee. For Oracle compare the DB-specific chapter manually; no runtime claim.
