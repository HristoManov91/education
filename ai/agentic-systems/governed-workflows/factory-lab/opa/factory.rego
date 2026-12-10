package education.factory

import rego.v1

default decision := {"allowed": false, "code": "DENY", "policyRevision": "factory-v1"}

common if {
    input.policyRevision == "factory-v1"
    input.projectAuthorized == true
    is_string(input.project)
    regex.match("^[A-Za-z0-9][A-Za-z0-9_.-]{0,63}$", input.project)
    is_string(input.actor)
    regex.match("^[A-Za-z0-9][A-Za-z0-9_.-]{0,63}$", input.actor)
    is_string(input.item)
    regex.match("^[A-Za-z0-9][A-Za-z0-9_.-]{0,63}$", input.item)
    is_string(input.specDigest)
    regex.match("^[0-9a-f]{64}$", input.specDigest)
    is_string(input.configDigest)
    regex.match("^[0-9a-f]{64}$", input.configDigest)
    input.risk in {"LOW", "MEDIUM"}
    input.ready == true
    input.independentReview == true
}

permitted if {
    common
    input.action == "spec.approve"
    input.role == "approver"
    is_string(input.creator)
    input.creator != ""
    input.actor != input.creator
}

permitted if {
    common
    input.action == "queue.dispatch"
    input.role == "operator"
}

permitted if {
    common
    input.action == "tool.read"
    input.role == "runtime"
    input.runScoped == true
    input.tool == "read-reviewed-spec"
}

permitted if {
    common
    input.action == "integration.eligible"
    input.role == "approver"
    input.risk == "LOW"
    is_string(input.creator)
    input.creator != ""
    input.actor != input.creator
    input.projectOptIn == true
    input.taskOptIn == true
    input.exactEvidence == true
}

permitted if {
    common
    input.action == "integration.record"
    input.role == "approver"
    is_string(input.creator)
    input.creator != ""
    input.actor != input.creator
    input.exactEvidence == true
}

decision := {"allowed": true, "code": "ALLOW", "policyRevision": "factory-v1"} if permitted
