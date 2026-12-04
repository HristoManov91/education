---
name: release-preflight-example
description: Teaching example for checking a release proposal against approved exact-commit evidence; never publishes.
---

# Release preflight (illustrative, not installed)

Read the canonical release policy, versioning contract, approved PR and exact CI head; do not infer missing approval. Use trusted tag/object identity and source digest. Run the disposable [proof](../verify_release.py) for the learning exercise; production release verification requires protected signing, tag verification, artifact provenance and external enforcement. Report discrepancies and stop. A failed publishing step must be reconciled with the artifact registry before any rerun. Do not move existing tags or reuse published coordinates. No production write or secret handling is authorized by this example.
