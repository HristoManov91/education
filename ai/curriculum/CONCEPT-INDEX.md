# AI Concept Index

Generated from [catalog.json](catalog.json). One canonical reading location per concept; additional chapters are specialized evidence, not mandatory duplicate readings. GAP = canonical material still missing.

## T01 — AI & LLM Fundamentals

### LLM-CAPABILITIES

**LLM capability continuum**

Основен материал: [first-principles/01.md](../../ai/agentic-systems/first-principles/01.md).

- [agentic-systems/01-AI-SERVICES.md](../../ai/agentic-systems/01-AI-SERVICES.md) — AI service example
- [build-the-builder/14.md](../../ai/agentic-development/build-the-builder/14.md) — Local serving and model capability trade-offs

### LLM-FOUNDATIONS

**Tokenization, attention, sampling, inference**

**GAP — няма основен материал.**

### LLM-LOCAL-SERVING

**Local model serving and small-model constraints**

Основен материал: [build-the-builder/14.md](../../ai/agentic-development/build-the-builder/14.md).

- [scale/06-MODEL-ROUTING.md](../../ai/decision-engineering/scale/06-MODEL-ROUTING.md) — Capability and budget-aware routing

## T02 — Prompt & Context Engineering

### CONTEXT-INSTRUCTIONS

**Instruction layers, precedence and source of truth**

Основен материал: [agentic-development/INSTRUCTION-LAYERS.md](../../ai/agentic-development/INSTRUCTION-LAYERS.md).

- [agentic-development/PROJECT-SETUP-GUIDE.md](../../ai/agentic-development/PROJECT-SETUP-GUIDE.md) — Project setup
- [regulated-harness/03.md](../../ai/agentic-development/regulated-harness/03.md) — External documentation
- [documentation-engineering/06-AI-READY-DOCUMENTATION.md](../../docs/documentation-engineering/06-AI-READY-DOCUMENTATION.md) — AI-ready docs
- [build-the-builder/15.md](../../ai/agentic-development/build-the-builder/15.md) — Instruction rot and version-bound revalidation
- [security/01-THREAT-MODELING.md](../../ai/security/01-THREAT-MODELING.md) — Approved Git blob context and immutable agent configuration

### CONTEXT-MEMORY

**Session memory, compaction and recall**

Основен материал: [spring-harness/03-SESSION-COMPACTION-RECALL.md](../../ai/agentic-systems/spring-harness/03-SESSION-COMPACTION-RECALL.md).

- [first-principles/07.md](../../ai/agentic-systems/first-principles/07.md) — Preferences and isolation
- [spring-harness/12-LONGTERM-MEMORY.md](../../ai/agentic-systems/spring-harness/12-LONGTERM-MEMORY.md) — Long-term memory
- [security/03-MEMORY-INTEGRITY.md](../../ai/security/03-MEMORY-INTEGRITY.md) — Poisoning

### CONTEXT-QUALITY

**Context locality, freshness and negative transfer**

Основен материал: [governed-workflows/02-NEGATIVE-TRANSFER.md](../../ai/agentic-systems/governed-workflows/02-NEGATIVE-TRANSFER.md).

- [regulated-harness/06.md](../../ai/agentic-development/regulated-harness/06.md) — RTK and context economy
- [coding-harness/05.md](../../ai/agentic-development/coding-harness/05.md) — Fresh repair context
- [extreme-programming/09.md](../../ai/agentic-development/extreme-programming/09.md) — Code-as-context defaults and boundary contracts
- [build-the-builder/15.md](../../ai/agentic-development/build-the-builder/15.md) — Version drift distinct from context rot

### PROMPT-CONTEXT

**Prompt and structured context contracts**

Основен материал: [spring-harness/01-CHATCLIENT-CONTEXT.md](../../ai/agentic-systems/spring-harness/01-CHATCLIENT-CONTEXT.md).

- [first-principles/02.md](../../ai/agentic-systems/first-principles/02.md) — Structured intent

### CONTEXT-ARTIFACT-HANDOFF

**Immutable artifact handoff and source verification**

Основен материал: [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md).

## T03 — Embeddings & Vector Databases

### VECTOR-MATH

**Vector math, metrics, normalization and numerical precision**

Основен материал: [vector-internals/01.md](../../ai/retrieval/vector-internals/01.md).

- [vector-search/01.md](../../ai/retrieval/vector-search/01.md) — Production compatibility contract
- [vector-internals/02.md](../../ai/retrieval/vector-internals/02.md) — Java store
- [vector-internals/08.md](../../ai/retrieval/vector-internals/08.md) — Elasticsearch score precision

### EMBEDDING-LIFECYCLE

**Model compatibility, revision and backfill**

Основен материал: [vector-search/02.md](../../ai/retrieval/vector-search/02.md).

- [vector-internals/04.md](../../ai/retrieval/vector-internals/04.md) — Local Word2Vec
- [vector-internals/09.md](../../ai/retrieval/vector-internals/09.md) — Image encoder identity
- [vector-internals/10.md](../../ai/retrieval/vector-internals/10.md) — CLIP conceptual

### VECTOR-EXACT

**Exact top-K and vector storage**

Основен материал: [vector-internals/02.md](../../ai/retrieval/vector-internals/02.md).

- [vector-internals/03.md](../../ai/retrieval/vector-internals/03.md) — SIMD consumer
- [vector-search/04.md](../../ai/retrieval/vector-search/04.md) — Real SQL ranking

### VECTOR-ANN

**HNSW graph internals and approximate nearest-neighbor search**

Основен материал: [vector-internals/06.md](../../ai/retrieval/vector-internals/06.md).

- [vector-internals/07.md](../../ai/retrieval/vector-internals/07.md) — Oracle and PG index syntax
- [vector-internals/08.md](../../ai/retrieval/vector-internals/08.md) — ES HNSW configured
- [vector-internals/09.md](../../ai/retrieval/vector-internals/09.md) — Weaviate HNSW configured

### VECTOR-INDEX-FAMILIES

**KD-tree, R-tree, Annoy, LSH, IVF and ScaNN**

Основен материал: [vector-internals/05.md](../../ai/retrieval/vector-internals/05.md).

- [vector-search/06.md](../../ai/retrieval/vector-search/06.md) — Actual IVFFlat and pgvector probe limits
- [vector-internals/06.md](../../ai/retrieval/vector-internals/06.md) — HNSW graph alternative

### VECTOR-FILTERED-ANN

**Constrained top-K, pre/post-filtering and ANN result coverage**

Основен материал: [vector-search/06.md](../../ai/retrieval/vector-search/06.md).

- [vector-search/04.md](../../ai/retrieval/vector-search/04.md) — PostgreSQL pgvector query/index
- [vector-internals/07.md](../../ai/retrieval/vector-internals/07.md) — PG/Oracle index and query syntax
- [vector-internals/08.md](../../ai/retrieval/vector-internals/08.md) — Actual Elasticsearch tenant filter
- [vector-internals/09.md](../../ai/retrieval/vector-internals/09.md) — Actual Weaviate filter
- [evaluation/05-RAG-EVALUATION.md](../../ai/evaluation/05-RAG-EVALUATION.md) — Canonical recall and hard-filter metrics

### VECTOR-ENGINES

**Vector database selection and SQL dialects**

Основен материал: [vector-internals/11.md](../../ai/retrieval/vector-internals/11.md).

- [vector-search/03.md](../../ai/retrieval/vector-search/03.md) — Oracle manual
- [vector-search/04.md](../../ai/retrieval/vector-search/04.md) — Real pgvector
- [vector-search/05.md](../../ai/retrieval/vector-search/05.md) — Spatial differences
- [vector-internals/07.md](../../ai/retrieval/vector-internals/07.md) — Oracle 19c and newer

### VECTOR-MODELS

**Word, image and multimodal embedding spaces**

Основен материал: [vector-internals/04.md](../../ai/retrieval/vector-internals/04.md).

- [vector-internals/09.md](../../ai/retrieval/vector-internals/09.md) — Actual MobileNet
- [vector-internals/10.md](../../ai/retrieval/vector-internals/10.md) — CLIP conceptual and manual

## T04 — RAG & Knowledge Retrieval

### RAG-PIPELINE

**Modular RAG and grounded retrieval**

Основен материал: [spring-harness/04-MODULAR-RAG.md](../../ai/agentic-systems/spring-harness/04-MODULAR-RAG.md).

- [vector-search/08.md](../../ai/retrieval/vector-search/08.md) — Authorization and grounding
- [vector-internals/08.md](../../ai/retrieval/vector-internals/08.md) — Synthetic FAQ retrieval
- [evaluation/05-RAG-EVALUATION.md](../../ai/evaluation/05-RAG-EVALUATION.md) — Retrieval vs generation eval

### RAG-INGESTION

**Full ingestion, chunking and end-to-end reranking**

**GAP — няма основен материал.**

- [vector-search/02.md](../../ai/retrieval/vector-search/02.md) — Existing lifecycle
- [spring-harness/04-MODULAR-RAG.md](../../ai/agentic-systems/spring-harness/04-MODULAR-RAG.md) — Existing filter and reranker components

### RAG-FUSION

**Hybrid retrieval and reciprocal rank fusion**

Основен материал: [04-searching-sorting/HYBRID-RANK-FUSION.md](../../java/algorithms/04-searching-sorting/HYBRID-RANK-FUSION.md).

- [vector-search/06.md](../../ai/retrieval/vector-search/06.md) — Constrained search differs from fusion

### RAG-GRAPH

**Context graphs and deterministic retrieval**

Основен материал: [governed-workflows/01-CONTEXT-GRAPHS.md](../../ai/agentic-systems/governed-workflows/01-CONTEXT-GRAPHS.md).

- [governed-workflows/04-DETERMINISTIC-RETRIEVAL.md](../../ai/agentic-systems/governed-workflows/04-DETERMINISTIC-RETRIEVAL.md) — DecisionModel
- [governed-workflows/05-NEO4J-CYPHER.md](../../ai/agentic-systems/governed-workflows/05-NEO4J-CYPHER.md) — Real graph and SQL comparisons

### NLQ-FILTER

**Natural-language queries and typed filter DSL**

Основен материал: [natural-language-query/04.md](../../ai/retrieval/natural-language-query/04.md).

- [natural-language-query/01.md](../../ai/retrieval/natural-language-query/01.md) — Architecture
- [natural-language-query/05.md](../../ai/retrieval/natural-language-query/05.md) — Dates
- [natural-language-query/06.md](../../ai/retrieval/natural-language-query/06.md) — Specification and QueryDSL
- [natural-language-query/07.md](../../ai/retrieval/natural-language-query/07.md) — Oracle and PG semantics
- [natural-language-query/08.md](../../ai/retrieval/natural-language-query/08.md) — Authorization

## T05 — Tool Calling, Skills, MCP, ACP & A2A

### TOOLS-LOOP

**Tool calling and application-owned loop**

Основен материал: [first-principles/04.md](../../ai/agentic-systems/first-principles/04.md).

- [spring-harness/05-TOOL-LOOP-LIMITS.md](../../ai/agentic-systems/spring-harness/05-TOOL-LOOP-LIMITS.md) — Actual manager/advisor API
- [spring-harness/06-PROGRESSIVE-TOOL-DISCOVERY.md](../../ai/agentic-systems/spring-harness/06-PROGRESSIVE-TOOL-DISCOVERY.md) — Discovery
- [natural-language-query/02.md](../../ai/retrieval/natural-language-query/02.md) — Flat and extended calls
- [agentic-systems/13-MCP-MRTR.md](../../ai/agentic-systems/13-MCP-MRTR.md) — Explicit MRTR continuation versus model/tool loop
- [build-the-builder/13.md](../../ai/agentic-development/build-the-builder/13.md) — Actual bounded Java SSE/tool implementation
- [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Application-owned read-only model adapter; no effect authority.

### TOOLS-STRUCTURED

**Structured output and intent validation**

Основен материал: [first-principles/02.md](../../ai/agentic-systems/first-principles/02.md).

- [natural-language-query/03.md](../../ai/retrieval/natural-language-query/03.md) — Hybrid extraction
- [security/06-STRUCTURED-OUTPUT.md](../../ai/security/06-STRUCTURED-OUTPUT.md) — Security
- [spring-harness/01-CHATCLIENT-CONTEXT.md](../../ai/agentic-systems/spring-harness/01-CHATCLIENT-CONTEXT.md) — Actual schema API

### TOOLS-SKILLS

**Skills versus tools and MCP**

Основен материал: [agentic-development/SKILLS-TOOLS-AND-MCP.md](../../ai/agentic-development/SKILLS-TOOLS-AND-MCP.md).

- [spring-harness/09-RUNTIME-SKILLS.md](../../ai/agentic-systems/spring-harness/09-RUNTIME-SKILLS.md) — SkillsTool
- [design-patterns-extension/05.md](../../ai/agentic-systems/design-patterns-extension/05.md) — LC4j skills
- [governed-workflows/08-VERSIONED-SKILLS.md](../../ai/agentic-systems/governed-workflows/08-VERSIONED-SKILLS.md) — Verified manifest
- [fleet/07-RELEASE-SKILLS.md](../../ai/agentic-development/fleet/07-RELEASE-SKILLS.md) — Release skill
- [agentic-systems/16-MCP-SKILLS.md](../../ai/agentic-systems/16-MCP-SKILLS.md) — Beta Skills transport and local SkillsJars delivery
- [decision-engineering/08-AI-MIGRATION-ENGINEERING.md](../../ai/decision-engineering/08-AI-MIGRATION-ENGINEERING.md) — Reusable migration skill with scoped evidence gates
- [build-the-builder/15.md](../../ai/agentic-development/build-the-builder/15.md) — Catalog approval, JIT activation and plugin packaging
- [security/10-SKILLS-SUPPLY-CHAIN.md](../../ai/security/10-SKILLS-SUPPLY-CHAIN.md) — Complete inert file review and explicit reapproval

### TOOLS-PROTOCOLS

**Protocol selection: MCP vs ACP vs A2A**

Основен материал: [agentic-systems/10-MCP-A2A.md](../../ai/agentic-systems/10-MCP-A2A.md).

- [build-the-builder/05.md](../../ai/agentic-development/build-the-builder/05.md) — ACP lifecycle
- [security/09-MCP-SECURITY.md](../../ai/security/09-MCP-SECURITY.md) — Trust
- [agentic-systems/12-MCP-MODERN.md](../../ai/agentic-systems/12-MCP-MODERN.md) — Dated modern protocol and actual isolated SDK/Spring migration
- [agentic-systems/18-CURATED-GRAPHQL-MCP.md](../../ai/agentic-systems/18-CURATED-GRAPHQL-MCP.md) — Released GATool legacy stateless protocol and reviewed contracts

### TOOLS-ACP

**Agent Client Protocol: session, permissions, updates, cancellation**

Основен материал: [build-the-builder/05.md](../../ai/agentic-development/build-the-builder/05.md).

- [build-the-builder/06.md](../../ai/agentic-development/build-the-builder/06.md) — Actual ACP SDK
- [build-the-builder/07.md](../../ai/agentic-development/build-the-builder/07.md) — TCK and wire proof
- [build-the-builder/08.md](../../ai/agentic-development/build-the-builder/08.md) — Multi-agent ACP orchestration
- [agent-control-theory/07.md](../../ai/agentic-development/agent-control-theory/07.md) — Agent Client portability; source study

### TOOLS-MRTR

**Multi Round-Trip Requests and signed continuation**

Основен материал: [agentic-systems/13-MCP-MRTR.md](../../ai/agentic-systems/13-MCP-MRTR.md).

- [security/07-GUARDRAILS-APPROVAL.md](../../ai/security/07-GUARDRAILS-APPROVAL.md) — Independent human approval and authorization

### TOOLS-MCP-APPS

**MCP Apps UI resources and host boundary**

Основен материал: [agentic-systems/14-MCP-APPS.md](../../ai/agentic-systems/14-MCP-APPS.md).

- [security/09-MCP-SECURITY.md](../../ai/security/09-MCP-SECURITY.md) — Host and tool security

### GRAPHQL-CURATED-TOOLS

**Reviewed GraphQL operations as MCP tools**

Основен материал: [agentic-systems/18-CURATED-GRAPHQL-MCP.md](../../ai/agentic-systems/18-CURATED-GRAPHQL-MCP.md).

- [security/05-TOOL-AUTHORIZATION.md](../../ai/security/05-TOOL-AUTHORIZATION.md) — Independent authorization
- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — Intent-specific composed operation, complete semantic contract.

### GRAPHQL-SCHEMA-DISCOVERY

**Bounded dynamic API schema discovery**

Основен материал: [agentic-systems/19-DYNAMIC-API-SCHEMA-DISCOVERY.md](../../ai/agentic-systems/19-DYNAMIC-API-SCHEMA-DISCOVERY.md).

- [spring-harness/06-PROGRESSIVE-TOOL-DISCOVERY.md](../../ai/agentic-systems/spring-harness/06-PROGRESSIVE-TOOL-DISCOVERY.md) — Canonical progressive disclosure
- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — Code Mode vs authorized discovery vs typed read-plan admission.

### TOOLS-JIT-PLUGINS

**JIT skill catalogs, Agent Plugins packaging and version-bound activation**

Основен материал: [build-the-builder/15.md](../../ai/agentic-development/build-the-builder/15.md).

- [agentic-systems/16-MCP-SKILLS.md](../../ai/agentic-systems/16-MCP-SKILLS.md) — MCP Skills transport and SkillsJars delivery
- [governed-workflows/08-VERSIONED-SKILLS.md](../../ai/agentic-systems/governed-workflows/08-VERSIONED-SKILLS.md) — Reviewed skill release
- [security/10-SKILLS-SUPPLY-CHAIN.md](../../ai/security/10-SKILLS-SUPPLY-CHAIN.md) — Separate scan freshness, exact coverage and execution policy

### TOOLS-SESSION-SIDECARS

**Agent sidecar lifecycle and session-bound developer UI**

Основен материал: [build-the-builder/16.md](../../ai/agentic-development/build-the-builder/16.md).

- [agentic-systems/14-MCP-APPS.md](../../ai/agentic-systems/14-MCP-APPS.md) — Separate MCP Apps host boundary
- [build-the-builder/05.md](../../ai/agentic-development/build-the-builder/05.md) — Distinct ACP session protocol
- [build-the-builder/11.md](../../ai/agentic-development/build-the-builder/11.md) — Owned JVM session and event lifecycle

### TOOLS-RUNTIME-DEBUGGER

**Evidence-driven runtime debugging with owned JVM sessions**

Основен материал: [build-the-builder/11.md](../../ai/agentic-development/build-the-builder/11.md).

- [coding-harness/02.md](../../ai/agentic-development/coding-harness/02.md) — Debugger events as runtime sensors
- [coding-harness/05.md](../../ai/agentic-development/coding-harness/05.md) — Independent regression before accepting repair
- [build-the-builder/16.md](../../ai/agentic-development/build-the-builder/16.md) — Owned session boundary and cleanup
- [jfr-troubleshooting/INTELLIJ-DEBUGGER-PLAYBOOK.md](../../java/jvm/jfr-troubleshooting/INTELLIJ-DEBUGGER-PLAYBOOK.md) — Version-specific manual IDE workflow

## T06 — AI Agents & Design Patterns

### AGENT-CHOICE

**Choosing agent versus fixed program**

Основен материал: [design-patterns-extension/01.md](../../ai/agentic-systems/design-patterns-extension/01.md).

- [first-principles/01.md](../../ai/agentic-systems/first-principles/01.md) — Capability continuum
- [agent-control-theory/05.md](../../ai/agentic-development/agent-control-theory/05.md) — Least intelligence

### AGENT-PLANNER

**Planner, supervisor and bounded delegation**

Основен материал: [agentic-systems/03-PLANNER-SUPERVISOR.md](../../ai/agentic-systems/03-PLANNER-SUPERVISOR.md).

- [langchain4j-runtime/05.md](../../ai/agentic-systems/langchain4j-runtime/05.md) — Actual supervisor
- [spring-harness/11-SUBAGENTS.md](../../ai/agentic-systems/spring-harness/11-SUBAGENTS.md) — Child context
- [build-the-builder/09.md](../../ai/agentic-development/build-the-builder/09.md) — Coding agent isolation

### AGENT-GOAP

**GOAP, P2P and Blackboard**

Основен материал: [agentic-systems/04-GOAP-P2P-BLACKBOARD.md](../../ai/agentic-systems/04-GOAP-P2P-BLACKBOARD.md).

- [design-patterns-extension/03.md](../../ai/agentic-systems/design-patterns-extension/03.md) — Actual GOAP
- [langchain4j-runtime/06.md](../../ai/agentic-systems/langchain4j-runtime/06.md) — Actual P2P

### AGENT-DEBATE

**Voting, debate and BDI**

Основен материал: [agentic-systems/05-VOTING-DEBATE-BDI.md](../../ai/agentic-systems/05-VOTING-DEBATE-BDI.md).

- [langchain4j-runtime/07.md](../../ai/agentic-systems/langchain4j-runtime/07.md) — Voting
- [langchain4j-runtime/08.md](../../ai/agentic-systems/langchain4j-runtime/08.md) — BDI
- [design-patterns-extension/04.md](../../ai/agentic-systems/design-patterns-extension/04.md) — Best-of-N
- [fleet/04-RUBBER-DUCKING.md](../../ai/agentic-development/fleet/04-RUBBER-DUCKING.md) — Independent critics

### AGENT-DECISION

**Decision models and validated routing**

Основен материал: [agentic-systems/07-DECISION-MODELS.md](../../ai/agentic-systems/07-DECISION-MODELS.md).

- [first-principles/06.md](../../ai/agentic-systems/first-principles/06.md) — Evaluated planning
- [governed-workflows/04-DETERMINISTIC-RETRIEVAL.md](../../ai/agentic-systems/governed-workflows/04-DETERMINISTIC-RETRIEVAL.md) — DecisionModel

## T07 — Agent Orchestration & Workflows

### FLOW-PATTERNS

**Sequence, parallel, conditional and bounded loop**

Основен материал: [agentic-systems/02-WORKFLOW-PATTERNS.md](../../ai/agentic-systems/02-WORKFLOW-PATTERNS.md).

- [design-patterns-extension/02.md](../../ai/agentic-systems/design-patterns-extension/02.md) — ADK
- [langchain4j-runtime/02.md](../../ai/agentic-systems/langchain4j-runtime/02.md) — LC4j
- [build-the-builder/03.md](../../ai/agentic-development/build-the-builder/03.md) — Koog
- [agent-control-theory/06.md](../../ai/agentic-development/agent-control-theory/06.md) — Workflow local H2
- [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Deterministic parser first; bounded fallback and verified publication.
- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — Actual HTTP diagnostics, root dependency then independent reads.

### FLOW-DURABLE

**Durable business approval, local effects, idempotency and recovery**

Основен материал: [agentic-systems/08-DURABLE-WORKFLOWS.md](../../ai/agentic-systems/08-DURABLE-WORKFLOWS.md).

- [first-principles/03.md](../../ai/agentic-systems/first-principles/03.md) — Requirements state
- [spring-harness/13-DURABLE-CONFIRMATION.md](../../ai/agentic-systems/spring-harness/13-DURABLE-CONFIRMATION.md) — Tool replay
- [langchain4j-runtime/09.md](../../ai/agentic-systems/langchain4j-runtime/09.md) — Scope recovery
- [agent-control-theory/06.md](../../ai/agentic-development/agent-control-theory/06.md) — Workflow reopen
- [agentic-systems/15-MCP-TASKS.md](../../ai/agentic-systems/15-MCP-TASKS.md) — Task wire state, real PG persistence; business effect boundary
- [governed-workflows/10-SOFTWARE-FACTORY.md](../../ai/agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) — Separate queue lifecycle and exact integration observation
- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — Exact impact roster and parent locking, separate observed async completion.

### FLOW-COMPILED

**Exploration to deterministic executable procedure**

Основен материал: [governed-workflows/06-WORKFLOW-COMPILER.md](../../ai/agentic-systems/governed-workflows/06-WORKFLOW-COMPILER.md).

- [governed-workflows/03-TRAJECTORY-MINING.md](../../ai/agentic-systems/governed-workflows/03-TRAJECTORY-MINING.md) — Discovery
- [governed-workflows/07-DRIFT-GOVERNANCE.md](../../ai/agentic-systems/governed-workflows/07-DRIFT-GOVERNANCE.md) — Capability drift

### FLOW-FLEET

**Task DAG, leases and parallel integration**

Основен материал: [fleet/02-TASK-DAG.md](../../ai/agentic-development/fleet/02-TASK-DAG.md).

- [fleet/03-WORKTREE-ISOLATION.md](../../ai/agentic-development/fleet/03-WORKTREE-ISOLATION.md) — Real Git
- [fleet/08-DELIVERY-LOOP.md](../../ai/agentic-development/fleet/08-DELIVERY-LOOP.md) — Reconciliation
- [build-the-builder/08.md](../../ai/agentic-development/build-the-builder/08.md) — ACP orchestration
- [build-the-builder/16.md](../../ai/agentic-development/build-the-builder/16.md) — Bounded dynamic plan admission
- [governed-workflows/10-SOFTWARE-FACTORY.md](../../ai/agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) — Project-row locking, persistent queue and unknown start reconciliation

### TOOLS-MCP-TASKS

**MCP Tasks deferred wire lifecycle and persistent status**

Основен материал: [agentic-systems/15-MCP-TASKS.md](../../ai/agentic-systems/15-MCP-TASKS.md).

- [agentic-systems/08-DURABLE-WORKFLOWS.md](../../ai/agentic-systems/08-DURABLE-WORKFLOWS.md) — Independent transactional business effects
- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — HTTP 202 and independent completion; distinct from dated MCP Tasks wire.

### FLOW-SPEC-QUEUE

**Governed software factory, spec readiness and durable project queue**

Основен материал: [governed-workflows/10-SOFTWARE-FACTORY.md](../../ai/agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md).

- [fleet/02-TASK-DAG.md](../../ai/agentic-development/fleet/02-TASK-DAG.md) — Independent task DAG and leases
- [agentic-systems/08-DURABLE-WORKFLOWS.md](../../ai/agentic-systems/08-DURABLE-WORKFLOWS.md) — Durable local effects and transactional recovery
- [spec-driven-development/08.md](../../ai/agentic-development/spec-driven-development/08.md) — Specification evidence and status gates

### FLOW-EMBEDDED-AI

**Application-owned embedded AI and verified publication**

Основен материал: [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md).

- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — Agent-ready API design complements host-owned orchestration.

### FLOW-INTENT-DIAGNOSTICS

**Intent-oriented composite API with partial and inconsistent evidence**

Основен материал: [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md).

- [agentic-systems/09-RELIABILITY-OBSERVABILITY.md](../../ai/agentic-systems/09-RELIABILITY-OBSERVABILITY.md) — Fault policy and observed outcomes

### FLOW-OBSERVED-COMPLETION

**Asynchronous API operation and independently observed business completion**

Основен материал: [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md).

- [agentic-systems/15-MCP-TASKS.md](../../ai/agentic-systems/15-MCP-TASKS.md) — Separate versioned MCP Tasks wire lifecycle
- [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Unknown outcomes and reconciliation

## T08 — Spring AI

### SA-RUNTIME

**Spring AI runtime, advisors and version boundaries**

Основен материал: [spring-harness/README.md](../../ai/agentic-systems/spring-harness/README.md).

- [spring-harness/00-DEPENDENCY-SECURITY.md](../../ai/agentic-systems/spring-harness/00-DEPENDENCY-SECURITY.md) — Dependencies
- [spring-harness/02-RECURSIVE-ADVISORS.md](../../ai/agentic-systems/spring-harness/02-RECURSIVE-ADVISORS.md) — Recursion
- [spring-harness/08-OBSERVABILITY-ARGUMENT-AUGMENTATION.md](../../ai/agentic-systems/spring-harness/08-OBSERVABILITY-ARGUMENT-AUGMENTATION.md) — Telemetry
- [spring-harness/14-PROTOCOLS-AGENT-PREVIEW.md](../../ai/agentic-systems/spring-harness/14-PROTOCOLS-AGENT-PREVIEW.md) — Experimental API
- [agentic-systems/12-MCP-MODERN.md](../../ai/agentic-systems/12-MCP-MODERN.md) — Spring AI 2.1.0 MODERN vs STATELESS

### SA-EVALUATOR

**Spring AI evaluator–optimizer**

Основен материал: [spring-harness/07-EVALUATOR-OPTIMIZER.md](../../ai/agentic-systems/spring-harness/07-EVALUATOR-OPTIMIZER.md).

- [skills-mcp/04.md](../../ai/evaluation/skills-mcp/04.md) — Decision Extensions
- [live/README.md](../../ai/evaluation/live/README.md) — Opt-in live

## T09 — LangChain4j

### LC4J-RUNTIME

**LangChain4j typed services and AgenticScope**

Основен материал: [langchain4j-runtime/01.md](../../ai/agentic-systems/langchain4j-runtime/01.md).

- [agentic-systems/01-AI-SERVICES.md](../../ai/agentic-systems/01-AI-SERVICES.md) — Foundations
- [langchain4j-runtime/03.md](../../ai/agentic-systems/langchain4j-runtime/03.md) — Async and error recovery
- [langchain4j-runtime/04.md](../../ai/agentic-systems/langchain4j-runtime/04.md) — Model selection
- [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Framework-independent execution and admission contract.

### LC4J-MONITOR

**LangChain4j pattern composition and monitor**

Основен материал: [langchain4j-runtime/11.md](../../ai/agentic-systems/langchain4j-runtime/11.md).

- [langchain4j-runtime/10.md](../../ai/agentic-systems/langchain4j-runtime/10.md) — Actual listeners and reports
- [design-patterns-extension/06.md](../../ai/agentic-systems/design-patterns-extension/06.md) — Interaction boundaries

## T10 — AI-assisted Software Development

### DEV-PROJECT

**Coding-agent project architecture**

Основен материал: [agentic-development/README.md](../../ai/agentic-development/README.md).

- [agentic-development/PROJECT-SETUP-GUIDE.md](../../ai/agentic-development/PROJECT-SETUP-GUIDE.md) — Setup
- [agentic-development/VENDOR-MAPPING.md](../../ai/agentic-development/VENDOR-MAPPING.md) — Adapters
- [build-the-builder/01.md](../../ai/agentic-development/build-the-builder/01.md) — Custom agent

### DEV-HANDOFF

**Handoff, checkpoint and resume**

Основен материал: [agentic-development/HANDOFF-AND-RESUME.md](../../ai/agentic-development/HANDOFF-AND-RESUME.md).

- [fleet/08-DELIVERY-LOOP.md](../../ai/agentic-development/fleet/08-DELIVERY-LOOP.md) — Reconciliation
- [sandbox/07-FACTORY-HANDOFF.md](../../ai/security/sandbox/07-FACTORY-HANDOFF.md) — Trusted receipts
- [decision-engineering/08-AI-MIGRATION-ENGINEERING.md](../../ai/decision-engineering/08-AI-MIGRATION-ENGINEERING.md) — Migration progress and audit receipt templates

### DEV-REFACTOR

**AI refactoring and legacy archaeology**

Основен материал: [decision-engineering/03-AI-REFACTORING.md](../../ai/decision-engineering/03-AI-REFACTORING.md).

- [decision-engineering/04-AI-ARCHAEOLOGY.md](../../ai/decision-engineering/04-AI-ARCHAEOLOGY.md) — Legacy discovery
- [regulated-harness/05.md](../../ai/agentic-development/regulated-harness/05.md) — OpenRewrite
- [extreme-programming/03.md](../../ai/agentic-development/extreme-programming/03.md) — Git churn
- [design-patterns/REFACTORING-KATAS.md](../../design-patterns/REFACTORING-KATAS.md) — Katas
- [build-the-builder/10.md](../../ai/agentic-development/build-the-builder/10.md) — IDE intelligence
- [decision-engineering/08-AI-MIGRATION-ENGINEERING.md](../../ai/decision-engineering/08-AI-MIGRATION-ENGINEERING.md) — Dependency-first multi-artifact migration and bounded legacy parity

### DEV-REVIEW

**Modern Java review contract**

Основен материал: [agentic-development/MODERN-JAVA-REVIEW-CONTRACT.md](../../ai/agentic-development/MODERN-JAVA-REVIEW-CONTRACT.md).

- [fleet/05-JAVA-LSP.md](../../ai/agentic-development/fleet/05-JAVA-LSP.md) — LSP proof
- [case-studies/005-hardwood-ai-parquet-engineering.md](../../docs/case-studies/005-hardwood-ai-parquet-engineering.md) — Case study
- [extreme-programming/09.md](../../ai/agentic-development/extreme-programming/09.md) — Actual Java async false-positive and negative controls

### DEV-MIGRATION-PORTFOLIO

**Dependency-first portfolio modernization and migration sidetrack**

Основен материал: [decision-engineering/08-AI-MIGRATION-ENGINEERING.md](../../ai/decision-engineering/08-AI-MIGRATION-ENGINEERING.md).

- [decision-engineering/04-AI-ARCHAEOLOGY.md](../../ai/decision-engineering/04-AI-ARCHAEOLOGY.md) — Observed behavior and legacy source discovery
- [decision-engineering/02-REVERSIBLE-DECISIONS.md](../../ai/decision-engineering/02-REVERSIBLE-DECISIONS.md) — Rollback and irreversible effects
- [regulated-harness/05.md](../../ai/agentic-development/regulated-harness/05.md) — Deterministic OpenRewrite recipe discipline
- [quality-gates/05-DEPENDENCY-API-COMPATIBILITY.md](../../ai/agentic-development/quality-gates/05-DEPENDENCY-API-COMPATIBILITY.md) — Canonical API compatibility and dependency controls
- [boot4/01-MIGRATION-AND-COMPATIBILITY.md](../../spring/boot4/01-MIGRATION-AND-COMPATIBILITY.md) — Separate Boot 3.5 → 4.x migration and historical bridge

### DEV-MINIMAL-AGENT

**Minimal coding-agent runtime and shell capability**

Основен материал: [build-the-builder/13.md](../../ai/agentic-development/build-the-builder/13.md).

- [first-principles/04.md](../../ai/agentic-systems/first-principles/04.md) — Canonical framework-neutral loop
- [build-the-builder/04.md](../../ai/agentic-development/build-the-builder/04.md) — Workspace trust boundary

## T11 — Spec-Driven Development

### SPEC-INTENT

**Spec-first, spec-anchored and AIUP**

Основен материал: [spec-driven-development/01.md](../../ai/agentic-development/spec-driven-development/01.md).

- [spec-driven-development/02.md](../../ai/agentic-development/spec-driven-development/02.md) — Iterative AIUP
- [regulated-harness/02.md](../../ai/agentic-development/regulated-harness/02.md) — Requirements grilling
- [documentation-engineering/02-SPECIFICATION-FIRST.md](../../docs/documentation-engineering/02-SPECIFICATION-FIRST.md) — Docs contract

### SPEC-REQUIREMENTS

**Requirements, EARS and normative rules**

Основен материал: [spec-driven-development/03.md](../../ai/agentic-development/spec-driven-development/03.md).

- [agent-control-theory/02.md](../../ai/agentic-development/agent-control-theory/02.md) — EARS and RFC2119
- [spec-driven-development/04.md](../../ai/agentic-development/spec-driven-development/04.md) — Use cases
- [spec-driven-development/05.md](../../ai/agentic-development/spec-driven-development/05.md) — Domain/process
- [decision-engineering/05-AI-DISCOVERY.md](../../ai/decision-engineering/05-AI-DISCOVERY.md) — EventStorming
- [governed-workflows/10-SOFTWARE-FACTORY.md](../../ai/agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) — Independent interview/readiness obligations

### SPEC-TRACE

**Traceability and independent acceptance**

Основен материал: [spec-driven-development/07.md](../../ai/agentic-development/spec-driven-development/07.md).

- [spec-driven-development/08.md](../../ai/agentic-development/spec-driven-development/08.md) — Status gates
- [spec-driven-development/09.md](../../ai/agentic-development/spec-driven-development/09.md) — Use-case acceptance
- [architecture-observability/09.md](../../ai/agentic-development/architecture-observability/09.md) — Architecture traceability
- [agent-control-theory/03.md](../../ai/agentic-development/agent-control-theory/03.md) — Jury roster
- [evaluation/12-PRODUCT-QUALITY-RUBRICS.md](../../ai/evaluation/12-PRODUCT-QUALITY-RUBRICS.md) — Business expectations through versioned free-text references
- [decision-engineering/08-AI-MIGRATION-ENGINEERING.md](../../ai/decision-engineering/08-AI-MIGRATION-ENGINEERING.md) — Phased migration acceptance and independent frozen fixtures

## T12 — Harness Engineering

### HARNESS-CORE

**Inner/outer coding harness and independent verification**

Основен материал: [coding-harness/01.md](../../ai/agentic-development/coding-harness/01.md).

- [coding-harness/02.md](../../ai/agentic-development/coding-harness/02.md) — Sensor types
- [coding-harness/03.md](../../ai/agentic-development/coding-harness/03.md) — Ordered sensor bank
- [regulated-harness/01.md](../../ai/agentic-development/regulated-harness/01.md) — Regulated delivery

### HARNESS-SENSORS

**Compiler, analyzer, architecture and test inventory**

Основен материал: [quality-gates/README.md](../../ai/agentic-development/quality-gates/README.md).

- [quality-gates/03-TEST-INVENTORY.md](../../ai/agentic-development/quality-gates/03-TEST-INVENTORY.md) — Exact inventory
- [quality-gates/04-COMPILER-STATIC-ANALYSIS.md](../../ai/agentic-development/quality-gates/04-COMPILER-STATIC-ANALYSIS.md) — Compiler/analyzers
- [quality-gates/05-DEPENDENCY-API-COMPATIBILITY.md](../../ai/agentic-development/quality-gates/05-DEPENDENCY-API-COMPATIBILITY.md) — Dependencies
- [quality-gates/06-FORMATTING-DUPLICATION.md](../../ai/agentic-development/quality-gates/06-FORMATTING-DUPLICATION.md) — Style
- [coding-harness/03.md](../../ai/agentic-development/coding-harness/03.md) — Integrated bank
- [decision-engineering/08-AI-MIGRATION-ENGINEERING.md](../../ai/decision-engineering/08-AI-MIGRATION-ENGINEERING.md) — Actual resolved Maven graph, namespace and runtime compatibility evidence
- [architecture-observability/13.md](../../ai/agentic-development/architecture-observability/13.md) — Custom compiler/source rules and actual frozen store
- [build-the-builder/11.md](../../ai/agentic-development/build-the-builder/11.md) — Actual bounded JDI observations

### HARNESS-PROTECT

**Protected tests, migrations, independent policy and exact-candidate evidence**

Основен материал: [quality-gates/07-GUARD-THE-GUARDRAILS.md](../../ai/agentic-development/quality-gates/07-GUARD-THE-GUARDRAILS.md).

- [coding-harness/07.md](../../ai/agentic-development/coding-harness/07.md) — Bytecode and path admission
- [clean-architecture/07-PROTECTED-TESTS-MIGRATIONS.md](../../ai/agentic-systems/clean-architecture/07-PROTECTED-TESTS-MIGRATIONS.md) — Git proof
- [architecture-observability/12.md](../../ai/agentic-development/architecture-observability/12.md) — Architecture CI
- [sandbox/09-RESIDUAL-ATTACK-PATHS.md](../../ai/security/sandbox/09-RESIDUAL-ATTACK-PATHS.md) — Exact Git artifact promotion
- [architecture-observability/13.md](../../ai/agentic-development/architecture-observability/13.md) — Separate bootstrap and shrink-only violation store
- [security/01-THREAT-MODELING.md](../../ai/security/01-THREAT-MODELING.md) — Exact base/head agent and IDE configuration gate

### HARNESS-REPAIR

**Bounded repair, fresh context and ablation**

Основен материал: [coding-harness/05.md](../../ai/agentic-development/coding-harness/05.md).

- [coding-harness/06.md](../../ai/agentic-development/coding-harness/06.md) — No-op ablation
- [regulated-harness/09.md](../../ai/agentic-development/regulated-harness/09.md) — Scorecard
- [quality-gates/08-EXPERIMENTS-EVIDENCE.md](../../ai/agentic-development/quality-gates/08-EXPERIMENTS-EVIDENCE.md) — Experiments
- [build-the-builder/14.md](../../ai/agentic-development/build-the-builder/14.md) — Inactivity and repeat-without-progress guards
- [build-the-builder/11.md](../../ai/agentic-development/build-the-builder/11.md) — Evidence-first debugging and ordinary no-debug regression

## T13 — Testing & Eval-Driven Development

### TEST-TDD

**Behavior-first RED–GREEN–REFACTOR**

Основен материал: [extreme-programming/02.md](../../ai/agentic-development/extreme-programming/02.md).

- [coding-harness/04.md](../../ai/agentic-development/coding-harness/04.md) — BDD library invariants
- [regulated-harness/07.md](../../ai/agentic-development/regulated-harness/07.md) — Outside-in TDD
- [ai-assisted-testing/03-AI-GUARDRAILS.md](../../spring/testing/ai-assisted-testing/03-AI-GUARDRAILS.md) — Test-quality gates

### TEST-LAYERS

**Java/Spring test layers and mutation**

Основен материал: [ai-assisted-testing/01-TEST-SELECTION.md](../../spring/testing/ai-assisted-testing/01-TEST-SELECTION.md).

- [ai-assisted-testing/02-CONTEXT-CACHING-CI.md](../../spring/testing/ai-assisted-testing/02-CONTEXT-CACHING-CI.md) — Context caching
- [ai-assisted-testing/05-MUTATION-TESTING-DEEP-DIVE.md](../../spring/testing/ai-assisted-testing/05-MUTATION-TESTING-DEEP-DIVE.md) — PIT
- [ai-assisted-testing/06-ARCHITECTURE-TESTING-TAIKAI.md](../../spring/testing/ai-assisted-testing/06-ARCHITECTURE-TESTING-TAIKAI.md) — ArchUnit/Taikai
- [architecture-observability/14.md](../../ai/agentic-development/architecture-observability/14.md) — Architectural mutations distinct from behavioral mutation

### EVAL-DATASETS

**Eval-driven development and independent datasets**

Основен материал: [evaluation/01-EVAL-DRIVEN-DEVELOPMENT.md](../../ai/evaluation/01-EVAL-DRIVEN-DEVELOPMENT.md).

- [evaluation/02-GOLDEN-DATASETS.md](../../ai/evaluation/02-GOLDEN-DATASETS.md) — Frozen split
- [evaluation/03-DETERMINISTIC-DOKIMOS.md](../../ai/evaluation/03-DETERMINISTIC-DOKIMOS.md) — Actual Dokimos
- [evaluation/12-PRODUCT-QUALITY-RUBRICS.md](../../ai/evaluation/12-PRODUCT-QUALITY-RUBRICS.md) — Product-specific ideal/realistic/adversarial dataset and acceptance applicability

### EVAL-JUDGE

**Judge calibration, independent labels and uncertainty**

Основен материал: [evaluation/04-LLM-JUDGE-CALIBRATION.md](../../ai/evaluation/04-LLM-JUDGE-CALIBRATION.md).

- [skills-mcp/04.md](../../ai/evaluation/skills-mcp/04.md) — DecisionJudge statuses
- [agent-control-theory/04.md](../../ai/agentic-development/agent-control-theory/04.md) — Evidence packets
- [agent-control-theory/03.md](../../ai/agentic-development/agent-control-theory/03.md) — Actual named jury
- [probabilistic-security/07.md](../../ai/evaluation/probabilistic-security/07.md) — Guardrail confusion matrix
- [evaluation/12-PRODUCT-QUALITY-RUBRICS.md](../../ai/evaluation/12-PRODUCT-QUALITY-RUBRICS.md) — Narrow criterion calibration and separate synthetic reviewer/receipt fixtures

### EVAL-RETRIEVAL

**Recall, precision and faithfulness**

Основен материал: [evaluation/05-RAG-EVALUATION.md](../../ai/evaluation/05-RAG-EVALUATION.md).

- [vector-search/06.md](../../ai/retrieval/vector-search/06.md) — Filtered ANN
- [vector-internals/06.md](../../ai/retrieval/vector-internals/06.md) — Toy graph
- [vector-internals/08.md](../../ai/retrieval/vector-internals/08.md) — ES scores
- [vector-internals/09.md](../../ai/retrieval/vector-internals/09.md) — Weaviate
- [evaluation/11-TEXT-SIMILARITY-METRICS.md](../../ai/evaluation/11-TEXT-SIMILARITY-METRICS.md) — Text similarity versus grounded correctness
- [evaluation/12-PRODUCT-QUALITY-RUBRICS.md](../../ai/evaluation/12-PRODUCT-QUALITY-RUBRICS.md) — Separate triage, retrieval and answer-stage contract

### EVAL-TRAJECTORY

**Tool trajectories and multi-turn evaluation**

Основен материал: [evaluation/06-TOOL-TRAJECTORY.md](../../ai/evaluation/06-TOOL-TRAJECTORY.md).

- [evaluation/07-MULTI-TURN.md](../../ai/evaluation/07-MULTI-TURN.md) — State
- [skills-mcp/07.md](../../ai/evaluation/skills-mcp/07.md) — Replay
- [agent-control-theory/08.md](../../ai/agentic-development/agent-control-theory/08.md) — Persisted ledger
- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — Scripted golden intent, observed calls, forbidden effects and final state.

### EVAL-STATISTICS

**Probabilistic evaluation, confidence and fairness**

Основен материал: [probabilistic-security/02.md](../../ai/evaluation/probabilistic-security/02.md).

- [probabilistic-security/01.md](../../ai/evaluation/probabilistic-security/01.md) — Deterministic vs probabilistic
- [probabilistic-security/03.md](../../ai/evaluation/probabilistic-security/03.md) — PUnit
- [probabilistic-security/10.md](../../ai/evaluation/probabilistic-security/10.md) — Paired fairness
- [probabilistic-security/05.md](../../ai/evaluation/probabilistic-security/05.md) — Scan–fixture–validate
- [evaluation/13-CONSENSUS-STABILITY-MIRROR.md](../../ai/evaluation/13-CONSENSUS-STABILITY-MIRROR.md) — Full planned trial denominator and stable wrong results

### EVAL-RELEASE

**Continuous evaluation, paired regression and budget**

Основен материал: [evaluation/10-CONTINUOUS-EVAL.md](../../ai/evaluation/10-CONTINUOUS-EVAL.md).

- [skills-mcp/01.md](../../ai/evaluation/skills-mcp/01.md) — Task–arm matrix
- [skills-mcp/06.md](../../ai/evaluation/skills-mcp/06.md) — Hill climbing
- [agent-control-theory/10.md](../../ai/agentic-development/agent-control-theory/10.md) — One-factor experiment
- [agent-control-theory/11.md](../../ai/agentic-development/agent-control-theory/11.md) — Graduation
- [evaluation/12-PRODUCT-QUALITY-RUBRICS.md](../../ai/evaluation/12-PRODUCT-QUALITY-RUBRICS.md) — Exact mandatory rubric adapter to existing ReleaseGate

### EVAL-SKILLS

**Skills and MCP evaluation implementation**

Основен материал: [skills-mcp/03.md](../../ai/evaluation/skills-mcp/03.md).

- [skills-mcp/02.md](../../ai/evaluation/skills-mcp/02.md) — Version references
- [skills-mcp/05.md](../../ai/evaluation/skills-mcp/05.md) — Accounting
- [agentic-systems/16-MCP-SKILLS.md](../../ai/agentic-systems/16-MCP-SKILLS.md) — Separate wire and packaged resource evidence
- [security/10-SKILLS-SUPPLY-CHAIN.md](../../ai/security/10-SKILLS-SUPPLY-CHAIN.md) — Separate security inventory and scan admission

### EVAL-TEXT-METRICS

**Text similarity: BLEU, ROUGE and BERTScore**

Основен материал: [evaluation/11-TEXT-SIMILARITY-METRICS.md](../../ai/evaluation/11-TEXT-SIMILARITY-METRICS.md).

- [evaluation/03-DETERMINISTIC-DOKIMOS.md](../../ai/evaluation/03-DETERMINISTIC-DOKIMOS.md) — Exact and structured deterministic checks
- [evaluation/05-RAG-EVALUATION.md](../../ai/evaluation/05-RAG-EVALUATION.md) — Grounding and factual correctness are distinct

### EVAL-PRODUCT-RUBRIC

**Product quality rubric and case-specific business acceptance**

Основен материал: [evaluation/12-PRODUCT-QUALITY-RUBRICS.md](../../ai/evaluation/12-PRODUCT-QUALITY-RUBRICS.md).

- [evaluation/02-GOLDEN-DATASETS.md](../../ai/evaluation/02-GOLDEN-DATASETS.md) — Frozen scenario family and dataset lifecycle
- [evaluation/04-LLM-JUDGE-CALIBRATION.md](../../ai/evaluation/04-LLM-JUDGE-CALIBRATION.md) — Independent judge qualification
- [evaluation/10-CONTINUOUS-EVAL.md](../../ai/evaluation/10-CONTINUOUS-EVAL.md) — Canonical ReleaseGate and budget
- [evaluation/13-CONSENSUS-STABILITY-MIRROR.md](../../ai/evaluation/13-CONSENSUS-STABILITY-MIRROR.md) — Mandatory source-fact gate and advisory semantic score

### EVAL-CONSENSUS-FIDELITY

**Whole-record consensus, stability and independent round-trip fidelity**

Основен материал: [evaluation/13-CONSENSUS-STABILITY-MIRROR.md](../../ai/evaluation/13-CONSENSUS-STABILITY-MIRROR.md).

- [evaluation/05-RAG-EVALUATION.md](../../ai/evaluation/05-RAG-EVALUATION.md) — Independent correctness, completeness and faithfulness
- [agentic-systems/05-VOTING-DEBATE-BDI.md](../../ai/agentic-systems/05-VOTING-DEBATE-BDI.md) — Bounded voting and independent oracle

## T14 — Agent Control Theory & Optimization

### CONTROL-LOOP

**Agent Control Theory feedback**

Основен материал: [agent-control-theory/01.md](../../ai/agentic-development/agent-control-theory/01.md).

- [agent-control-theory/05.md](../../ai/agentic-development/agent-control-theory/05.md) — Least intelligence
- [agent-control-theory/06.md](../../ai/agentic-development/agent-control-theory/06.md) — Workflow
- [agent-control-theory/12.md](../../ai/agentic-development/agent-control-theory/12.md) — Steward binding

### CONTROL-JURY

**Jury, verdict and exact mandatory roster**

Основен материал: [agent-control-theory/03.md](../../ai/agentic-development/agent-control-theory/03.md).

- [skills-mcp/04.md](../../ai/evaluation/skills-mcp/04.md) — Different SDK statuses
- [agent-control-theory/02.md](../../ai/agentic-development/agent-control-theory/02.md) — Normative criterion
- [evaluation/13-CONSENSUS-STABILITY-MIRROR.md](../../ai/evaluation/13-CONSENSUS-STABILITY-MIRROR.md) — Whole-record quorum remains a proposal

### CONTROL-JOURNAL

**Execution journal and Markov diagnostics**

Основен материал: [agent-control-theory/08.md](../../ai/agentic-development/agent-control-theory/08.md).

- [agent-control-theory/09.md](../../ai/agentic-development/agent-control-theory/09.md) — Empirical transitions
- [governed-workflows/03-TRAJECTORY-MINING.md](../../ai/agentic-systems/governed-workflows/03-TRAJECTORY-MINING.md) — Procedure mining

### CONTROL-GRADUATION

**Controlled interventions and graduation**

Основен материал: [agent-control-theory/11.md](../../ai/agentic-development/agent-control-theory/11.md).

- [agent-control-theory/10.md](../../ai/agentic-development/agent-control-theory/10.md) — One-factor costs
- [evaluation/10-CONTINUOUS-EVAL.md](../../ai/evaluation/10-CONTINUOUS-EVAL.md) — Common gate
- [agent-control-theory/12.md](../../ai/agentic-development/agent-control-theory/12.md) — Steward

## T15 — AI Architecture & System Design

### ARCH-CLEAN

**Clean architecture, ports and adapters**

Основен материал: [clean-architecture/README.md](../../ai/agentic-systems/clean-architecture/README.md).

- [clean-architecture/03-MODULE-BOUNDARIES.md](../../ai/agentic-systems/clean-architecture/03-MODULE-BOUNDARIES.md) — ArchUnit
- [clean-architecture/04-AI-PORTS-ADAPTERS.md](../../ai/agentic-systems/clean-architecture/04-AI-PORTS-ADAPTERS.md) — Spring/LC4j
- [clean-architecture/05-BEHAVIORAL-COMPATIBILITY.md](../../ai/agentic-systems/clean-architecture/05-BEHAVIORAL-COMPATIBILITY.md) — Semantics
- [system-design/03-STYLES-BOUNDARIES.md](../../system-design/03-STYLES-BOUNDARIES.md) — General architecture
- [architecture-observability/14.md](../../ai/agentic-development/architecture-observability/14.md) — Compiled boundary mutation and valid alternatives
- [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Typed proposal, independent fact and explicit application effect.

### ARCH-LIVING

**Living architecture, C4 and drift**

Основен материал: [architecture-observability/04.md](../../ai/agentic-development/architecture-observability/04.md).

- [architecture-observability/06.md](../../ai/agentic-development/architecture-observability/06.md) — C4 tools
- [living-architecture/04.md](../../ai/agentic-development/living-architecture/04.md) — Scanning
- [living-architecture/05.md](../../ai/agentic-development/living-architecture/05.md) — Groma
- [living-architecture/06.md](../../ai/agentic-development/living-architecture/06.md) — Git delta
- [system-design/06-C4-ADR-REVIEWS.md](../../system-design/06-C4-ADR-REVIEWS.md) — General ADR
- [architecture-observability/13.md](../../ai/agentic-development/architecture-observability/13.md) — Prevent structural drift via executable intent

### ARCH-CONTRACT

**API, schema and domain compatibility**

Основен материал: [architecture-observability/03.md](../../ai/agentic-development/architecture-observability/03.md).

- [architecture-observability/05.md](../../ai/agentic-development/architecture-observability/05.md) — Schema drift
- [spec-driven-development/10.md](../../ai/agentic-development/spec-driven-development/10.md) — jOOQ/Hibernate
- [regulated-harness/04.md](../../ai/agentic-development/regulated-harness/04.md) — Regulated policies
- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — Dependencies, reversibility, blast radius and completion as semantic contract.

### ARCH-DECISION

**Reversible architecture and ADRs**

Основен материал: [decision-engineering/02-REVERSIBLE-DECISIONS.md](../../ai/decision-engineering/02-REVERSIBLE-DECISIONS.md).

- [decision-engineering/01-DECISION-HYPOTHESES.md](../../ai/decision-engineering/01-DECISION-HYPOTHESES.md) — Hypotheses
- [living-architecture/03.md](../../ai/agentic-development/living-architecture/03.md) — Incremental architecture
- [architecture-observability/10.md](../../ai/agentic-development/architecture-observability/10.md) — Metrics

### LEGACY-API-FACADE

**Legacy API facade and GraphQL demand control**

Основен материал: [agentic-systems/17-LEGACY-GRAPHQL-FACADE.md](../../ai/agentic-systems/17-LEGACY-GRAPHQL-FACADE.md).

- [decision-engineering/08-AI-MIGRATION-ENGINEERING.md](../../ai/decision-engineering/08-AI-MIGRATION-ENGINEERING.md) — Migration versus wrapping
- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — Per-capability wrap/reshape/redesign and semantic gap.

### ARCH-RATCHET

**Deterministic architecture guardrails and legacy baseline ratcheting**

Основен материал: [architecture-observability/13.md](../../ai/agentic-development/architecture-observability/13.md).

- [quality-gates/04-COMPILER-STATIC-ANALYSIS.md](../../ai/agentic-development/quality-gates/04-COMPILER-STATIC-ANALYSIS.md) — Compiler and static analysis baseline
- [quality-gates/07-GUARD-THE-GUARDRAILS.md](../../ai/agentic-development/quality-gates/07-GUARD-THE-GUARDRAILS.md) — Independent policy ownership

### ARCH-MUTATION

**Architectural mutation testing and independent rule-quality evidence**

Основен материал: [architecture-observability/14.md](../../ai/agentic-development/architecture-observability/14.md).

- [ai-assisted-testing/06-ARCHITECTURE-TESTING-TAIKAI.md](../../spring/testing/ai-assisted-testing/06-ARCHITECTURE-TESTING-TAIKAI.md) — ArchUnit and Taikai negative controls
- [ai-assisted-testing/05-MUTATION-TESTING-DEEP-DIVE.md](../../spring/testing/ai-assisted-testing/05-MUTATION-TESTING-DEEP-DIVE.md) — Distinct behavioral mutation testing

### ARCH-SEMANTIC-API

**Agent-ready semantic API contracts and per-capability adaptation**

Основен материал: [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md).

- [agentic-systems/17-LEGACY-GRAPHQL-FACADE.md](../../ai/agentic-systems/17-LEGACY-GRAPHQL-FACADE.md) — Legacy facade and transport decisions
- [documentation-engineering/06-AI-READY-DOCUMENTATION.md](../../docs/documentation-engineering/06-AI-READY-DOCUMENTATION.md) — Explicit semantics as documentation contract

## T16 — Security & Governance

### SEC-THREATS

**Threat modeling and prompt injection**

Основен материал: [security/01-THREAT-MODELING.md](../../ai/security/01-THREAT-MODELING.md).

- [security/02-PROMPT-INJECTION.md](../../ai/security/02-PROMPT-INJECTION.md) — Injection
- [security/04-RAG-SECURITY.md](../../ai/security/04-RAG-SECURITY.md) — Poisoning
- [security/13-OWASP-PRODUCTION.md](../../ai/security/13-OWASP-PRODUCTION.md) — Versioned checklist
- [sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md](../../ai/security/sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md) — Lethal Trifecta and taxonomy
- [security/15-SECURE-EXTRACTION.md](../../ai/security/15-SECURE-EXTRACTION.md) — Layered input/output guardrails and canary limits

### SEC-AUTH

**Tool authorization and trusted actor/resource scope**

Основен материал: [security/05-TOOL-AUTHORIZATION.md](../../ai/security/05-TOOL-AUTHORIZATION.md).

- [security/08-SECURE-ORCHESTRATION.md](../../ai/security/08-SECURE-ORCHESTRATION.md) — Trust
- [natural-language-query/08.md](../../ai/retrieval/natural-language-query/08.md) — Query budget
- [production-infrastructure/08.md](../../ai/agentic-systems/production-infrastructure/08.md) — Delegation
- [security/14-MCP-CIMD.md](../../ai/security/14-MCP-CIMD.md) — Signed JWT audience/issuer/resource contract
- [production-infrastructure/13.md](../../ai/agentic-systems/production-infrastructure/13.md) — Workload vs user authority
- [security/09-MCP-SECURITY.md](../../ai/security/09-MCP-SECURITY.md) — Actual qualified MCP dispatch and independent effect counts
- [build-the-builder/14.md](../../ai/agentic-development/build-the-builder/14.md) — Independent inference and artifact management capabilities
- [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Exact host-issued actor/tenant/run/item scope.
- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — Discovery is not an authorization grant; exact item scope.
- [modern-mcp/SECURE-SERVER.md](../../ai/agentic-systems/lab/modern-mcp/SECURE-SERVER.md) — Actual Spring MCP resource-server adapter and independent document service contracts

### SEC-CONSENT

**Human confirmation, exact pending operation and re-authorization**

Основен материал: [security/07-GUARDRAILS-APPROVAL.md](../../ai/security/07-GUARDRAILS-APPROVAL.md).

- [security/05-TOOL-AUTHORIZATION.md](../../ai/security/05-TOOL-AUTHORIZATION.md) — Authorization precedes consent
- [agentic-systems/08-DURABLE-WORKFLOWS.md](../../ai/agentic-systems/08-DURABLE-WORKFLOWS.md) — Durable domain approval and actual PG transaction
- [spring-harness/13-DURABLE-CONFIRMATION.md](../../ai/agentic-systems/spring-harness/13-DURABLE-CONFIRMATION.md) — Actual Spring AI pending call and replay
- [langchain4j-runtime/09.md](../../ai/agentic-systems/langchain4j-runtime/09.md) — Persisted framework scope; not business commit
- [agentic-systems/13-MCP-MRTR.md](../../ai/agentic-systems/13-MCP-MRTR.md) — Request-state integrity versus actual consent
- [security/15-SECURE-EXTRACTION.md](../../ai/security/15-SECURE-EXTRACTION.md) — Accepted extraction is not authorization
- [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md) — Immutable impact plan, independent approval and version/dependency revalidation.

### SEC-MCP

**MCP and skills supply chain**

Основен материал: [security/09-MCP-SECURITY.md](../../ai/security/09-MCP-SECURITY.md).

- [security/10-SKILLS-SUPPLY-CHAIN.md](../../ai/security/10-SKILLS-SUPPLY-CHAIN.md) — Provenance
- [sandbox/05-MCP-CAPABILITIES.md](../../ai/security/sandbox/05-MCP-CAPABILITIES.md) — Capability gateway
- [bootiful-security/OAUTH2-BFF-MCP.md](../../spring/security/bootiful-security/OAUTH2-BFF-MCP.md) — OAuth2
- [security/14-MCP-CIMD.md](../../ai/security/14-MCP-CIMD.md) — OAuth metadata identity and resource binding
- [build-the-builder/15.md](../../ai/agentic-development/build-the-builder/15.md) — Package format validation is not authorization

### SEC-ISOLATION

**Isolation, credentials and execution policy**

Основен материал: [sandbox/01-TRUST-BOUNDARIES.md](../../ai/security/sandbox/01-TRUST-BOUNDARIES.md).

- [sandbox/02-CREDENTIAL-BROKER.md](../../ai/security/sandbox/02-CREDENTIAL-BROKER.md) — Credentials
- [sandbox/03-RUNTIME-POLICIES.md](../../ai/security/sandbox/03-RUNTIME-POLICIES.md) — Docker
- [sandbox/04-REPRODUCIBLE-KITS.md](../../ai/security/sandbox/04-REPRODUCIBLE-KITS.md) — Digest
- [sandbox/06-LOCAL-CLOUD-LIFECYCLE.md](../../ai/security/sandbox/06-LOCAL-CLOUD-LIFECYCLE.md) — Manual lifecycle
- [production-infrastructure/09.md](../../ai/agentic-systems/production-infrastructure/09.md) — Egress
- [production-infrastructure/14.md](../../ai/agentic-systems/production-infrastructure/14.md) — Credential cache and trusted route
- [sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md](../../ai/security/sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md) — Independent evidence and fail-closed admission
- [build-the-builder/11.md](../../ai/agentic-development/build-the-builder/11.md) — Narrow owned debugger authority, no external attach
- [security/09-MCP-SECURITY.md](../../ai/security/09-MCP-SECURITY.md) — Composition across independently approved MCP processes
- [build-the-builder/14.md](../../ai/agentic-development/build-the-builder/14.md) — Secure local serving and bounded model artifact lifecycle

### SEC-TESTING

**Security evaluation and red teaming**

Основен материал: [security/12-SECURITY-TESTING.md](../../ai/security/12-SECURITY-TESTING.md).

- [evaluation/08-SECURITY-RED-TEAMING.md](../../ai/evaluation/08-SECURITY-RED-TEAMING.md) — Replay
- [probabilistic-security/04.md](../../ai/evaluation/probabilistic-security/04.md) — Tiberius
- [probabilistic-security/06.md](../../ai/evaluation/probabilistic-security/06.md) — Probes
- [probabilistic-security/09.md](../../ai/evaluation/probabilistic-security/09.md) — Multi-turn
- [probabilistic-security/11.md](../../ai/evaluation/probabilistic-security/11.md) — Leakage
- [security/10-SKILLS-SUPPLY-CHAIN.md](../../ai/security/10-SKILLS-SUPPLY-CHAIN.md) — Synthetic scan evidence is not a scanner certification
- [security/01-THREAT-MODELING.md](../../ai/security/01-THREAT-MODELING.md) — Exact owner and current independent control receipt roster

### SEC-GOVERNANCE

**Regulated promotion and contribution governance**

Основен материал: [regulated-harness/01.md](../../ai/agentic-development/regulated-harness/01.md).

- [scale/04-CONTRIBUTION-GOVERNANCE.md](../../ai/decision-engineering/scale/04-CONTRIBUTION-GOVERNANCE.md) — Cross-team rules
- [production-infrastructure/06.md](../../ai/agentic-systems/production-infrastructure/06.md) — Registry
- [production-infrastructure/12.md](../../ai/agentic-systems/production-infrastructure/12.md) — Checklist
- [scale/08-RISK-TIERED-AUTONOMY.md](../../ai/decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md) — Tiered authority and immutable review evidence
- [governed-workflows/10-SOFTWARE-FACTORY.md](../../ai/agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) — Actual external policy decisions and audited admission

### SEC-CIMD

**CIMD OAuth client identity and issuer/resource binding**

Основен материал: [security/14-MCP-CIMD.md](../../ai/security/14-MCP-CIMD.md).

- [security/09-MCP-SECURITY.md](../../ai/security/09-MCP-SECURITY.md) — Canonical general MCP security

### SEC-WORKLOAD-FEDERATION

**Workload identity federation and provider trust mapping**

Основен материал: [production-infrastructure/13.md](../../ai/agentic-systems/production-infrastructure/13.md).

- [production-infrastructure/07.md](../../ai/agentic-systems/production-infrastructure/07.md) — SPIFFE and attestation
- [production-infrastructure/08.md](../../ai/agentic-systems/production-infrastructure/08.md) — Distinct delegated exchange

### SEC-CREDENTIAL-LIFECYCLE

**Keyless Java credentials, rotation and single-flight renewal**

Основен материал: [production-infrastructure/14.md](../../ai/agentic-systems/production-infrastructure/14.md).

- [sandbox/02-CREDENTIAL-BROKER.md](../../ai/security/sandbox/02-CREDENTIAL-BROKER.md) — Credential isolation
- [production-infrastructure/11.md](../../ai/agentic-systems/production-infrastructure/11.md) — Sanitized audit

### SEC-SANDBOX-TAXONOMY

**Hostile agent threat and independent defense-layer assessment**

Основен материал: [sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md](../../ai/security/sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md).

- [sandbox/01-TRUST-BOUNDARIES.md](../../ai/security/sandbox/01-TRUST-BOUNDARIES.md) — Compute boundary comparison
- [security/02-PROMPT-INJECTION.md](../../ai/security/02-PROMPT-INJECTION.md) — Untrusted input

### SEC-RESIDUAL-PROMOTION

**Residual artifact, rendering and intermediary trust boundaries**

Основен материал: [sandbox/09-RESIDUAL-ATTACK-PATHS.md](../../ai/security/sandbox/09-RESIDUAL-ATTACK-PATHS.md).

- [security/06-STRUCTURED-OUTPUT.md](../../ai/security/06-STRUCTURED-OUTPUT.md) — Safe rendering
- [sandbox/07-FACTORY-HANDOFF.md](../../ai/security/sandbox/07-FACTORY-HANDOFF.md) — Artifact handoff
- [build-the-builder/16.md](../../ai/agentic-development/build-the-builder/16.md) — Local UI and session-bound message isolation

### SEC-EXTRACTION

**Secure LLM extraction, deterministic financial validation and typed outcomes**

Основен материал: [security/15-SECURE-EXTRACTION.md](../../ai/security/15-SECURE-EXTRACTION.md).

- [security/06-STRUCTURED-OUTPUT.md](../../ai/security/06-STRUCTURED-OUTPUT.md) — Syntax, domain and authorization boundaries
- [clean-architecture/06-GUARDRAILS-TRANSACTIONS.md](../../ai/agentic-systems/clean-architecture/06-GUARDRAILS-TRANSACTIONS.md) — Separate preview and transactional publication
- [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Verified fact and immutable source reference.

### SEC-SCAN-ADMISSION

**Curated skill inventory and version-bound scanner evidence admission**

Основен материал: [security/10-SKILLS-SUPPLY-CHAIN.md](../../ai/security/10-SKILLS-SUPPLY-CHAIN.md).

- [build-the-builder/15.md](../../ai/agentic-development/build-the-builder/15.md) — Version-bound package/discovery admission
- [governed-workflows/08-VERSIONED-SKILLS.md](../../ai/agentic-systems/governed-workflows/08-VERSIONED-SKILLS.md) — Independent owning-team approval and revocation
- [security/09-MCP-SECURITY.md](../../ai/security/09-MCP-SECURITY.md) — Runtime composition gate remains mandatory

### SEC-OPA-POLICY

**External OPA policy decisions and fail-closed enforcement**

Основен материал: [governed-workflows/10-SOFTWARE-FACTORY.md](../../ai/agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md).

- [agent-control-theory/06.md](../../ai/agentic-development/agent-control-theory/06.md) — Deterministic orchestration and independent decision
- [security/09-MCP-SECURITY.md](../../ai/security/09-MCP-SECURITY.md) — Independent tool scope and composition gate
- [scale/08-RISK-TIERED-AUTONOMY.md](../../ai/decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md) — Independent risk classification and exact-head eligibility

### SEC-SHARED-RESPONSIBILITY

**Shared responsibility, independent control evidence and incident re-admission**

Основен материал: [security/01-THREAT-MODELING.md](../../ai/security/01-THREAT-MODELING.md).

- [sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md](../../ai/security/sandbox/08-HOSTILE-AGENT-THREAT-MODEL.md) — Mental model gap and independent defense layers
- [scale/08-RISK-TIERED-AUTONOMY.md](../../ai/decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md) — Accountable owner and integration responsibility
- [quality-gates/07-GUARD-THE-GUARDRAILS.md](../../ai/agentic-development/quality-gates/07-GUARD-THE-GUARDRAILS.md) — Protect agent and tool configuration
- [build-the-builder/14.md](../../ai/agentic-development/build-the-builder/14.md) — Local model-serving artifact and management boundaries
- [security/12-SECURITY-TESTING.md](../../ai/security/12-SECURITY-TESTING.md) — Incident-derived positive and negative regression evidence

### SEC-EXECUTION-SCOPE

**Exact execution scope beyond authorization**

Основен материал: [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md).

### SEC-IMPACT-PLAN

**Version-bound impact plan and dependency-writer locking**

Основен материал: [agentic-systems/21-AGENT-READY-API.md](../../ai/agentic-systems/21-AGENT-READY-API.md).

- [security/07-GUARDRAILS-APPROVAL.md](../../ai/security/07-GUARDRAILS-APPROVAL.md) — Consent and reauthorization
- [agentic-systems/08-DURABLE-WORKFLOWS.md](../../ai/agentic-systems/08-DURABLE-WORKFLOWS.md) — Durable local effects and replay

## T17 — Observability & Production Infrastructure

### OBS-TRACING

**Telemetry, tracing and production feedback**

Основен материал: [agentic-systems/09-RELIABILITY-OBSERVABILITY.md](../../ai/agentic-systems/09-RELIABILITY-OBSERVABILITY.md).

- [evaluation/09-PRODUCTION-FEEDBACK.md](../../ai/evaluation/09-PRODUCTION-FEEDBACK.md) — Incident to dataset
- [vector-search/09.md](../../ai/retrieval/vector-search/09.md) — Phoenix
- [architecture-observability/07.md](../../ai/agentic-development/architecture-observability/07.md) — Sequence
- [production-infrastructure/11.md](../../ai/agentic-systems/production-infrastructure/11.md) — OTel
- [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Queue wait, usage, unknown holds and reconciliation.

### OBS-INFRA

**Kubernetes, gateways and workload identity**

Основен материал: [production-infrastructure/README.md](../../ai/agentic-systems/production-infrastructure/README.md).

- [production-infrastructure/02.md](../../ai/agentic-systems/production-infrastructure/02.md) — Gateways
- [production-infrastructure/05.md](../../ai/agentic-systems/production-infrastructure/05.md) — kagent
- [production-infrastructure/07.md](../../ai/agentic-systems/production-infrastructure/07.md) — SPIFFE
- [production-infrastructure/10.md](../../ai/agentic-systems/production-infrastructure/10.md) — Workers
- [vector-search/10.md](../../ai/retrieval/vector-search/10.md) — Native deployment manual
- [production-infrastructure/13.md](../../ai/agentic-systems/production-infrastructure/13.md) — Actual local platform identity probes

### OBS-RECOVERY

**Operational ownership and incident recovery**

Основен материал: [living-architecture/02.md](../../ai/agentic-development/living-architecture/02.md).

- [living-architecture/01.md](../../ai/agentic-development/living-architecture/01.md) — Human ownership
- [architecture-observability/08.md](../../ai/agentic-development/architecture-observability/08.md) — Runtime fitness
- [fleet/09-BOOTUI-DIAGNOSTICS.md](../../ai/agentic-development/fleet/09-BOOTUI-DIAGNOSTICS.md) — BootUI
- [system-design/05-FAILURE-AND-OPERATIONS.md](../../system-design/05-FAILURE-AND-OPERATIONS.md) — General operations

## T18 — Performance & Cost Optimization

### PERF-SIMD

**SIMD and honest performance measurement**

Основен материал: [vector-api/README.md](../../java/jvm/vector-api/README.md).

- [vector-internals/03.md](../../ai/retrieval/vector-internals/03.md) — SIMD consumer
- [performance-evolution/ELASTICSEARCH-SIMD-CASE-STUDY.md](../../java/jvm/performance-evolution/ELASTICSEARCH-SIMD-CASE-STUDY.md) — Elastic quantization

### PERF-COST

**FinOps and cost per verified success**

Основен материал: [decision-engineering/07-AI-FINOPS-GOVERNANCE.md](../../ai/decision-engineering/07-AI-FINOPS-GOVERNANCE.md).

- [scale/05-BUDGET-ENFORCEMENT.md](../../ai/decision-engineering/scale/05-BUDGET-ENFORCEMENT.md) — Atomic budget
- [evaluation/10-CONTINUOUS-EVAL.md](../../ai/evaluation/10-CONTINUOUS-EVAL.md) — Cost per verified result
- [agent-control-theory/10.md](../../ai/agentic-development/agent-control-theory/10.md) — Known/unknown
- [production-infrastructure/03.md](../../ai/agentic-systems/production-infrastructure/03.md) — Token economics
- [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Distinguish financial budget from atomic RPM/TPM/concurrency admission.

### PERF-ROUTING

**Model routing and budgeted retries**

Основен материал: [scale/06-MODEL-ROUTING.md](../../ai/decision-engineering/scale/06-MODEL-ROUTING.md).

- [agentic-systems/06-ADAPTIVE-MODELS.md](../../ai/agentic-systems/06-ADAPTIVE-MODELS.md) — Adaptive models
- [production-infrastructure/04.md](../../ai/agentic-systems/production-infrastructure/04.md) — Residency
- [langchain4j-runtime/04.md](../../ai/agentic-systems/langchain4j-runtime/04.md) — Dynamic selection
- [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md) — Task-specific quality threshold before cost ranking.

### PERF-CACHE

**Token and semantic cache economics**

Основен материал: [fleet/06-CACHE-ECONOMICS.md](../../ai/agentic-development/fleet/06-CACHE-ECONOMICS.md).

- [semantic-caching/README.md](../../spring/ai/semantic-caching/README.md) — Semantic cache
- [regulated-harness/06.md](../../ai/agentic-development/regulated-harness/06.md) — RTK

### PERF-TOKEN-ADMISSION

**Atomic RPM, TPM and concurrency admission**

Основен материал: [agentic-systems/20-EMBEDDED-AI-EXECUTION.md](../../ai/agentic-systems/20-EMBEDDED-AI-EXECUTION.md).

## T19 — Engineering Practices & Team Organization

### TEAM-XP

**XP and sustainable engineering**

Основен материал: [extreme-programming/01.md](../../ai/agentic-development/extreme-programming/01.md).

- [extreme-programming/04.md](../../ai/agentic-development/extreme-programming/04.md) — YAGNI
- [extreme-programming/08.md](../../ai/agentic-development/extreme-programming/08.md) — Small releases

### TEAM-OWNERSHIP

**Product, technical and operational ownership; pairing and bus factor**

Основен материал: [extreme-programming/06.md](../../ai/agentic-development/extreme-programming/06.md).

- [extreme-programming/05.md](../../ai/agentic-development/extreme-programming/05.md) — Teach-back
- [living-architecture/01.md](../../ai/agentic-development/living-architecture/01.md) — Human ownership
- [living-architecture/07.md](../../ai/agentic-development/living-architecture/07.md) — Visibility
- [decision-engineering/08-AI-MIGRATION-ENGINEERING.md](../../ai/decision-engineering/08-AI-MIGRATION-ENGINEERING.md) — Owner-controlled sidetrack, knowledge capture and review
- [extreme-programming/09.md](../../ai/agentic-development/extreme-programming/09.md) — Cognitive ownership and manual diagnostics
- [scale/08-RISK-TIERED-AUTONOMY.md](../../ai/decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md) — Human responsibility and exact-head review

### TEAM-FLOW

**Review capacity, small PR and semantic integration**

Основен материал: [scale/03-REVIEW-CAPACITY.md](../../ai/decision-engineering/scale/03-REVIEW-CAPACITY.md).

- [extreme-programming/07.md](../../ai/agentic-development/extreme-programming/07.md) — Actual semantic merge
- [extreme-programming/08.md](../../ai/agentic-development/extreme-programming/08.md) — Actual revert
- [fleet/08-DELIVERY-LOOP.md](../../ai/agentic-development/fleet/08-DELIVERY-LOOP.md) — Integration
- [extreme-programming/10.md](../../ai/agentic-development/extreme-programming/10.md) — Exact phase checkpoints and guided review
- [scale/08-RISK-TIERED-AUTONOMY.md](../../ai/decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md) — Risk-bound reviewer capacity and provenance
- [governed-workflows/10-SOFTWARE-FACTORY.md](../../ai/agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) — Small ready specs and independent downstream review

### TEAM-ADOPTION

**Team Topologies, enterprise adoption and pilot metrics**

Основен материал: [decision-engineering/06-TEAM-TOPOLOGIES.md](../../ai/decision-engineering/06-TEAM-TOPOLOGIES.md).

- [scale/01-ENTERPRISE-ADOPTION.md](../../ai/decision-engineering/scale/01-ENTERPRISE-ADOPTION.md) — Case study
- [scale/02-FAILURE-PATTERNS.md](../../ai/decision-engineering/scale/02-FAILURE-PATTERNS.md) — Failure patterns
- [scale/07-COMMUNITIES-METRICS.md](../../ai/decision-engineering/scale/07-COMMUNITIES-METRICS.md) — Pilot
- [decision-engineering/01-DECISION-HYPOTHESES.md](../../ai/decision-engineering/01-DECISION-HYPOTHESES.md) — Outcomes

### TEAM-COGNITIVE-OWNERSHIP

**Engineering depth, deliberate practice and cognitive ownership**

Основен материал: [extreme-programming/09.md](../../ai/agentic-development/extreme-programming/09.md).

- [extreme-programming/05.md](../../ai/agentic-development/extreme-programming/05.md) — Independent human teach-back
- [agentic-development/MODERN-JAVA-REVIEW-CONTRACT.md](../../ai/agentic-development/MODERN-JAVA-REVIEW-CONTRACT.md) — Falsifiable review claims

### TEAM-PHASED-REVIEW

**Phased delivery, guided review and revision-bound replay**

Основен материал: [extreme-programming/10.md](../../ai/agentic-development/extreme-programming/10.md).

- [extreme-programming/08.md](../../ai/agentic-development/extreme-programming/08.md) — Small releases and recovery
- [spec-driven-development/02.md](../../ai/agentic-development/spec-driven-development/02.md) — Approved iterative spec

### TEAM-RISK-AUTONOMY

**Risk-tiered autonomy and accountable agent provenance**

Основен материал: [scale/08-RISK-TIERED-AUTONOMY.md](../../ai/decision-engineering/scale/08-RISK-TIERED-AUTONOMY.md).

- [scale/04-CONTRIBUTION-GOVERNANCE.md](../../ai/decision-engineering/scale/04-CONTRIBUTION-GOVERNANCE.md) — Ownership and independent review
- [extreme-programming/10.md](../../ai/agentic-development/extreme-programming/10.md) — Exact-revision guided review
- [governed-workflows/10-SOFTWARE-FACTORY.md](../../ai/agentic-systems/governed-workflows/10-SOFTWARE-FACTORY.md) — Eligibility only, no automatic Git merge
- [security/01-THREAT-MODELING.md](../../ai/security/01-THREAT-MODELING.md) — Shared responsibility and incident owners
