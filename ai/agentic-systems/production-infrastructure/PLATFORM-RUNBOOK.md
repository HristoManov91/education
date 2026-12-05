# Manual platform integrations & production release checklist

Default CI runs a standalone agentgateway and a synthetic Java workload, not kagent/SPIRE/Substrate. Use a disposable cluster, no provider keys, no cloud billing, no existing developer/production cluster. Review release notes, immutable tags/digests, dependencies, permissions and resource estimates before running. Never execute instructions against a shared cluster. Capture exact release, manifest diff, logs and negative-control evidence; failed/skipped scenarios are not success.

## kagent version transition (manual)

Earlier 0.x Agent CRD and declarative/BYO configuration are not interchangeable with current [v1alpha3 Harness schema](https://kagent.dev/docs/kagent/latest/agents/agent-harness/). Current docs show Harness with workload image/command and substrate workerPoolRef/snapshotPolicy, AgentTemplate behavior, Agent references both. Inspect installed schemas with `kubectl api-resources --api-group=api.kagent.dev` and `kubectl explain harness.spec --api-version=api.kagent.dev/v1alpha3`. Install matching release and prerequisites only following official release docs. BYO image must implement actual kagent A2A contract, not our HTTP fixture. Before applying YAML, `kubectl apply --dry-run=server -f reviewed.yaml` on dedicated cluster. Use local synthetic backend or no inference; don't claim successful agent execution from API validation. Verify reconciled conditions and exact revision, denied tool and egress, session continuity; delete disposable cluster. No kagent CRDs shipped/faked here.

## SPIRE (manual)

Follow [SPIRE docs](https://spiffe.io/docs/latest/deploying/) for exact pinned server/agent release. Local isolated cluster, own trust domain, register two distinct service accounts/workloads. Verify Workload API X.509/JWT SVID retrieval, expected URI and trust bundle, trust-domain mismatch, rotation and revoked registration. Only log metadata, never export private keys/SVID bearer values. TLS fixture tests are not attestation/rotation proof. Bind OAuth actor authentication to real peer identity; our separate JWT lab receives trusted actor string by assumption.

## Agent Substrate (manual)

See [upstream quickstart](https://github.com/agent-substrate/substrate/blob/main/docs/get-started/quickstart.md). Clone and checkout reviewed immutable release/commit, inspect scripts first. Linux host with Docker, Go, kubectl and enough resources; upstream creates its own kind/registry, PostgreSQL, S3-compatible snapshot storage and telemetry. Follow exact pinned release commands (current docs: hack/create-kind-cluster.sh; ATE_INSTALL_KIND=true; ate-setup deploy ate-system with default-deny k8s credential provider; deploy demo counter; kubectl-ate create/proxy actor). Verify counter increments, worker released when idle, same actor restored with next count; test separate actor, unauthorized namespace and failed restore. Record worker count, time, snapshot storage and evidence; don't assert author latency numbers. No cloud installer or paid resources. Teardown only the lab cluster using reviewed upstream delete script. Our ActorPool has no filesystem/memory snapshots or substrate runtime.

## Release checklist

- Inventory agent owner, subject and workload identities; signed short-lived credentials; scope/audience/tenant/current actor validated; no bearer secrets in prompts.
- Default-deny actual CNI policies with positive/negative tests; gateway L7 and domain auth at execution, no direct bypass; DNS/proxy/metadata review.
- Immutable approved image/agent/tool/policy revision, independent signing/SBOM, controlled rollout, rollback and emergency revocation.
- Data residency/processing/logging/subprocessors verified; classification cannot be downgraded by model; bounded retry/time/token/tenant budgets and distributed reconciliation.
- Worker lease fencing, bounded queue, verified cleanup, protected snapshot retention and recovery; external effects idempotent and transactional/outbox where appropriate.
- Trace identity and denial metadata only; redaction, audit access and retention; independent eval and hard constraints; no legal compliance claim from tools alone.
- Enterprise desktop and advanced CodeSearch modes: verify license, OS/version and organization privacy rules; never silently manage user devices or copy personal tokens. Test with explicit authorized lab device only.

For durable ledger and worker state use reviewed schema (tenant/actor/revision, unique receipt, conditional UPDATE, transactional outbox). PostgreSQL and Oracle both support row locks, constraints and transactions, but UPSERT/MERGE and conflict handling differ; re-read actual receipt after conflicts, no unbounded retry or external call in DB transaction. [AA-08](../08-DURABLE-WORKFLOWS.md) covers existing PostgreSQL restart/approval/outbox evidence, not distributed agent budget or lease proof; Oracle manual-only.
