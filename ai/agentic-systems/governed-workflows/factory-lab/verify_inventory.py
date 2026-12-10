"""Independent named receipt roster for actual JUnit and OPA tests."""
from pathlib import Path
import json
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
JAVA = {
    "ReadinessTest": {
        "exactReviewedPlanBindsProjectConfigurationAndSpecDigests",
        "unresolvedQuestionOrExplicitAssumptionStopsReadiness",
        "missingExistingServiceOrAcceptanceCriterionIsNotReady",
        "invalidDependencyGraphsAndDuplicateSpecsAreRejected",
        "planSizeAndExactReviewRosterAreBounded",
        "changedSpecOrAbsentBaseMembershipCannotReuseApproval",
        "wrongReviewerProjectBaseOrConfigurationCannotApprove",
        "highAndUnknownRiskHoldInsteadOfGuessing",
    },
    "PolicyClientTest": {
        "actualOpaAllowsReviewedDispatchAndDeniesForeignActorOrUnknownAction",
        "actualOpaFourEyesAndExactScopedToolPolicy",
        "actualOpaEligibilityRequiresExactEvidenceRiskAndBothOptIns",
        "undefinedMalformedDuplicateOrWrongRevisionIsNeverAllow",
        "unavailableOrTimeoutFailsClosedWithoutRetry",
        "redirectNeverSendsPolicyInputToAnotherReceiver",
    },
    "PostgresQueueTest": {
        "concurrentClaimersReceiveExactlyOneCommittedLease",
        "lockedProjectIsSkippedWhileIndependentProjectCanProgress",
        "dependencyWaitsForExactObservedIntegrationNotOnlyCompletion",
        "expiredStartSurvivesReopenAndHoldsProjectWithoutDuplicateDispatch",
        "acceptedReconciliationRequiresExactEpochIndependentScopedReviewer",
        "authoritativeNoEffectAllowsNewEpochAndFencesLateReceipts",
        "pauseBlocksNewClaimsButDoesNotPretendToCancelActiveWork",
        "specConfigurationAndStaleCandidateDriftDoNotAcquireLease",
        "partialUniqueIndexIndependentlyRejectsSecondHeldItem",
        "journalFailureRollsBackStateAndClaimAtomically",
        "attemptCeilingHoldsInsteadOfReleasingThirdAmbiguousStart",
    },
    "FactoryIntegrationTest": {
        "approvedSpecThroughOpaQueueScopedReadExactReviewAndObservedIntegration",
        "unreadyWrongActorAndUnavailablePolicyNeverEnqueueOrClaim",
        "runtimeGrantBindsActorRunCurrentRevisionAndRevocation",
        "exactHeadIndependentReviewerAndMandatoryNamedChecksCannotBeAveragedAway",
        "mediumRiskNeverAutoEligibleButExactObservedHumanIntegrationCanBeRecorded",
    },
}
OPA = {
    "test_ready_dispatch_allowed",
    "test_unknown_and_missing_action_denied",
    "test_unready_and_unauthorized_project_denied",
    "test_invalid_policy_revision_and_digest_denied",
    "test_four_eyes_for_approval",
    "test_exact_scoped_read_only_tool",
    "test_unknown_and_high_risk_denied",
    "test_integration_requires_low_risk_both_flags_and_review",
    "test_manual_record_is_not_auto_merge_eligibility",
}
want = {("edu.factory." + cls, test) for cls, tests in JAVA.items() for test in tests}
seen = set()
reports = sorted(ROOT.joinpath("target/surefire-reports").glob("TEST-*.xml"))
if len(reports) != len(JAVA):
    raise SystemExit("missing or extra JUnit report")
for report in reports:
    suite = ET.parse(report).getroot()
    if any(int(suite.attrib.get(key, "-1")) != 0 for key in ("errors", "failures", "skipped")):
        raise SystemExit("failed/skipped JUnit suite")
    cases = suite.findall("testcase")
    if len(cases) != int(suite.attrib["tests"]):
        raise SystemExit("suite count mismatch")
    for case in cases:
        key = (case.attrib["classname"], case.attrib["name"])
        if key in seen or any(case.find(tag) is not None for tag in ("error", "failure", "skipped")):
            raise SystemExit("bad JUnit receipt: " + str(key))
        seen.add(key)
if seen != want:
    raise SystemExit(f"missing={want-seen}; unexpected={seen-want}")
print("AI_S48_JAVA_CONTRACTS_PASS", len(seen))
opa = json.loads(ROOT.joinpath("opa-results.json").read_text())
if not isinstance(opa, list) or len(opa) != len(OPA):
    raise SystemExit("missing or extra Rego cases")
if (any(not isinstance(case, dict) or case.get("package") != "data.education.factory"
        or case.get("fail", False) is not False or case.get("skip", False) is not False
        or case.get("error") is not None for case in opa)
        or {case.get("name") for case in opa} != OPA):
    raise SystemExit("bad Rego receipt or named inventory mismatch")
print("AI_S48_REGO_CONTRACTS_PASS", len(opa))
print("AI_S48_NAMED_CONTRACTS_PASS", len(seen) + len(opa))
