---
name: sdd-implementation
description: Implement one approved synthetic use case without changing approved intent or acceptance evidence.
---
Read spec/README.md, the approved use case and its scoped BR citations, stack and ADR. Stop on blocking open question or unapproved rule; propose an owner-reviewed spec delta separately. Allowed changes in an implementation-only run: src/main/java and src/main/resources/db/migration for authorized UC. Never change specs, tests, inventory, sensors, build/CI or this skill to make tests pass. Use existing independent acceptance or request separate review of missing cases. Run exact build and sensors, report actual failures and snapshot. Maximum two candidate fix rounds; if not ready escalate. Recommend Tested only with actual full evidence; never claim Done, merge, deploy, invoke paid models or access external system. This is a portable instructional skill, not installed or executed by an agent in CI.
