# AA-19 · Dynamic API schema discovery and governed execution

P1 · **NEW GRAPHQL-SCHEMA-DISCOVERY**; AI-S37 ~33:18–44:31. Extends [SA-HARNESS-06](spring-harness/06-PROGRESSIVE-TOOL-DISCOVERY.md), not another explanation of generic tool indexing or vector similarity. [Lab](lab/legacy-mcp/README.md).

The speaker expanded a five-root-field PetClinic schema using public REST and SOAP APIs to roughly 274 operations, ~13k SDL lines and ~111k tokens. These are reported demo observations, not our measured token budget or a performance claim. Some models succeeded on simple questions and struggled on cross-index requests; schema quality and model capabilities matter. He suggested using curated operations for most users and restricted dynamic access for exceptional exploration.

## Three-step protocol

1. `searchSchema`: rank schema coordinates, their descriptions, input/output paths; return a bounded set.
2. `introspectType`: inspect exact authorized types, fields, nested input definitions, enum values and nullability.
3. `executeGraphql`: parse, validate and enforce policy before dispatch; optional validate-only result. A prompt asking the model to use steps 1/2 is not a security guard.

GATool v0.1.0 implements opt-in `dynamic-three-step`, BM25 via optional Lucene core/analysis-common 10.3.2, or a provided embedding model/search bean. Embedding and BM25 are different retrieval approaches; benchmark on independent question→coordinate labels, top-k recall, noise and latency. Character-count token estimates are not exact tokenization. A schema retrieval index built from all fields may leak names even if execution denies them; build it from principal-approved schema and key cache by schema version and grant. Hidden deprecated fields are not an execution denylist.

## Server execution contract

An allowlisted destination; approved resource/actor; exact single operation and permitted root fields; reject mutations by default, introspection or federation SDL leakage if forbidden; validate types with real GraphQL parser/validator. Count expanded fragment depth, fields and aliases (or reject fragments in a limited policy); constrain variables, list size, per-resolver costs and deadlines. Bound output and log a redacted correlation ID, schema digest, actor, selected field coordinates and actual effect. Structural limits alone do not measure backend work. Never substitute regex for a GraphQL AST in production. Do not put an arbitrary executeGraphql tool on a write-capable credential. Validate-only is not an approval or guarantee that later execution has the same schema/policy.

The lab uses real GraphQL Java parsing/validation in the facade, a bounded independent allowlist policy for a small subset, and a synthetic large schema index; GATool's actual dynamic engine is enabled in a separate validate-only context; the current wire test checks registration, not actual dynamic search accuracy or generated query execution. BM25/embeddings, Keycloak and Promptfoo integration claims must distinguish actual runtime from manual exercise. Read [tagged GATool docs](https://github.com/api-agent-bridge/gatool/blob/v0.1.0/README.md) for exact experimental keys, [GraphQL security](https://cheatsheetseries.owasp.org/cheatsheets/GraphQL_Cheat_Sheet.html), [GraphQL Java instrumentation](https://www.graphql-java.com/documentation/instrumentation/).

## Exercises

- Evaluate same set of questions against reviewed curated tools, generated roots and dynamic search; compare exact expected tool/path, no-tool cases, missing values, unknown fields, wrong tenant, result and effect.
- Try a nested expensive query, aliased duplicates, a mutation, multiple operations, fragments and a hidden field. Denied queries must generate zero downstream calls.
- Turn on validate-only, inspect the document, then explain why actual execution still needs reauthorization and current policy.

## AI-S51 — Agent-ready API contracts

[AA-21](21-AGENT-READY-API.md) — Distinguish authorized discovery from bounded typed read-plan admission and generated-code Code Mode. Smaller upfront schema does not imply smaller authority or total task cost.
