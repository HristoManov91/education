# AGW · Canonical contracts

Synthetic customer exposure analysis; read-only advisory, not credit underwriting. Four required sources CONTRACTS, INVOICES, INCIDENTS, SERVICES; optional SECURITY on v2. Stable order contracts → incidents → invoices → services → security (when included). Invoice 125000 cents, contract risk 900000 cents, incidents 2, services 3, security 1. Monetary measures are separate, not an additive total.

| ID | Invariant |
| --- | --- |
| AGW-C01 | Graph revision, tenant, owner, source/skill metadata, dependencies canonical; shuffled input produces same artifact. |
| AGW-C02 | Required dimensions, unique ID/source, valid identifiers, no unknown/cross-graph dependency/cycle. |
| AGW-C03 | Generator emits only fixed step calls. JDK compiles canonical source. Tampered source cannot be executed even with recalculated hash. |
| AGW-C04 | Reviewed manifest pins graph digest, compiler version, source digest, versioned skill metadata. Source digest alone misses skill/owner drift. |
| AGW-C05 | Skill owner equals source owner, body matches approved hash, current approved skill exists. |
| AGW-C06 | Caller tenant and approved release match current graph. Missing grant rejects before any source or model call. |
| AGW-C07 | Recheck current grants before each step, assessment, and return. Cannot retract in-flight disclosure. |
| AGW-C08 | Evidence exact tenant/customer/source, nonnegative value, source revision/reference, freshness interval. Missing/ambiguous/stale evidence blocks. |
| AGW-C09 | Exactly ordered reads, then one typed DecisionModel recommendation. No model-selected tools or writes. Refusal/error escalates. |
| AGW-C10 | Recall filters context/expiry/verification before similarity; no incompatible fallback. |
| AGW-C11 | Exact trajectories group by context and operation list, count all labels. Independent case/run IDs; failure/unknown cannot be promoted. |
| AGW-C12 | Candidate from discovery, replay evidence from distinct held-out cases; sufficient successes only yields eligible for human review, never release. |
| AGW-C13 | Neo4j graph read checks direct dependency membership and source metadata, scoped parameterized fact query, uniqueness and rollback. |
| AGW-C14 | Trace reader reconstructs explicit position, retains missing evaluation as UNKNOWN, rejects foreign/ambiguous evaluation. |

[Tests and run commands](README.md) · [Unit manifest](lab/inventory-unit.json) · [Neo4j manifest](lab/inventory-neo4j.json).

Trust boundary: source ports, current graph pointer, grant checks, review manifest and labels supplied by trusted host. Lab does not implement a real IdP, signed release registry, distributed consistent snapshot, transactional grant fencing or remote endpoint auth. All data, model outcomes, approval and evaluation labels are synthetic. CI validates exact named methods and fixtures, not a universal model quality or graph performance claim.
