package education.factory

import rego.v1

baseline := {
    "action": "queue.dispatch", "actor": "operator-a", "role": "operator",
    "project": "demo", "projectAuthorized": true, "item": "slice-a",
    "specDigest": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
    "configDigest": "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
    "policyRevision": "factory-v1", "risk": "LOW", "creator": "author-a",
    "ready": true, "independentReview": true, "runScoped": false,
    "tool": "", "projectOptIn": false, "taskOptIn": false, "exactEvidence": false,
}

allow(x) if {
    actual := decision with input as x
    actual == {"allowed": true, "code": "ALLOW", "policyRevision": "factory-v1"}
}

deny(x) if {
    actual := decision with input as x
    actual == {"allowed": false, "code": "DENY", "policyRevision": "factory-v1"}
}

test_ready_dispatch_allowed if {
    allow(baseline)
}

test_unknown_and_missing_action_denied if {
    deny(object.union(baseline, {"action": "unknown"}))
    deny(object.remove(baseline, ["action"]))
}

test_unready_and_unauthorized_project_denied if {
    deny(object.union(baseline, {"ready": false}))
    deny(object.union(baseline, {"projectAuthorized": false}))
    deny(object.remove(baseline, ["independentReview"]))
}

test_invalid_policy_revision_and_digest_denied if {
    deny(object.union(baseline, {"policyRevision": "old"}))
    deny(object.union(baseline, {"specDigest": "unknown"}))
}

test_four_eyes_for_approval if {
    request := object.union(baseline, {"action": "spec.approve", "role": "approver", "actor": "reviewer-a"})
    allow(request)
    deny(object.union(request, {"actor": "author-a"}))
    deny(object.union(request, {"role": "operator"}))
}

test_exact_scoped_read_only_tool if {
    request := object.union(baseline, {"action": "tool.read", "role": "runtime", "runScoped": true, "tool": "read-reviewed-spec"})
    allow(request)
    deny(object.union(request, {"tool": "unknown"}))
    deny(object.union(request, {"runScoped": false}))
}

test_unknown_and_high_risk_denied if {
    deny(object.union(baseline, {"risk": "UNKNOWN"}))
    deny(object.union(baseline, {"risk": "HIGH"}))
    allow(object.union(baseline, {"risk": "MEDIUM"}))
}

test_integration_requires_low_risk_both_flags_and_review if {
    request := object.union(baseline, {"action": "integration.eligible", "role": "approver",
        "actor": "reviewer-a", "projectOptIn": true, "taskOptIn": true, "exactEvidence": true})
    allow(request)
    every key in {"projectOptIn", "taskOptIn", "exactEvidence", "independentReview"} {
        deny(object.union(request, {key: false}))
    }
    deny(object.union(request, {"risk": "MEDIUM"}))
    deny(object.union(request, {"actor": "author-a"}))
}

test_manual_record_is_not_auto_merge_eligibility if {
    request := object.union(baseline, {"action": "integration.record", "role": "approver",
        "actor": "reviewer-a", "risk": "MEDIUM", "exactEvidence": true})
    allow(request)
    deny(object.union(request, {"exactEvidence": false}))
    deny(object.union(request, {"actor": "author-a"}))
}
