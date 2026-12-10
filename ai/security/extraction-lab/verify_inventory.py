"""Require exact fresh named JUnit receipts, not only Maven's exit code."""
from pathlib import Path
import xml.etree.ElementTree as ET

EXPECTED = {
    "InvoiceValidationTest": {
        "exactStructuralContractAndRealJakartaProviderAcceptReviewedInvoice",
        "duplicateMissingUnknownAndTrailingFieldsAreRejected",
        "malformedTypesNumericLexemesAndImpossibleDatesAreRejected",
        "boundedSizeDepthAndNumericTokenAreNotRepairByCoercion",
        "nestedConstraintsAndFixedClockRejectFutureAndInvalidLine",
        "approvedNormalizationPreservesValueNotRounding",
        "exactNetTaxTotalAndDuplicateLineRulesAreIndependent",
        "taxRoundingAndIndependentAmountLimitUseExactDecimalPolicy",
        "fixedCalculatorHasExplicitRoundingAndBoundedOperands",
    },
    "GuardrailPipelineTest": {
        "actualAiServicesAndBothGuardsAcceptVerifiedExtraction",
        "boundedInputAndSyntheticRestrictedMarkerBlockBeforeAnyModel",
        "actualFrameworkInputGuardPrecedesExtractorCall",
        "classifierDenialUnknownAndMalformedNeverReachExtraction",
        "classifierErrorDoesNotExposeRawExceptionOrCallExtractor",
        "actualCanaryGuardBlocksAfterClassifierFalseNegativeWithoutRetry",
        "actualFrameworkOutputGuardIsNotGlobalModelProtection",
        "oversizedAndRestrictedOutputAreTerminal",
        "repairableFormatThenArithmeticFailureUseExactBoundedBudget",
        "exhaustedRetriesHoldWithoutUnverifiedPayload",
        "domainConstraintFailureDoesNotInviteInventedCorrection",
        "mathematicallyValidButWrongOrIncompleteSourceIsHeld",
        "missingOrStaleSourceEvidenceCannotAccept",
        "modelFailureAndUnexpectedToolProposalNeverRetry",
    },
    "ConsensusMirrorTest": {
        "majorityIsWholeNormalizedRecordWithFullDenominator",
        "independentlyVotedFieldsDoNotEstablishWholeRecordQuorum",
        "errorsMissingDeniedAndInvalidCannotShrinkDenominator",
        "tiesAndNoValidProposalsAbstain",
        "duplicateOrUnknownParticipantCannotVote",
        "unanimousWrongProposalIsStableButNotSourceFaithful",
        "quorumMustStillPassIndependentSourceGateBeforeExtractionAcceptance",
        "stabilityRequiresFrozenIdentityAndUsesPlannedTrialRoster",
        "independentSourceFactsAndExactRoundTripAreBothRequired",
        "omittedLineAndUnsupportedFactsAreSeparatelyReported",
        "staleReviewAndInvalidAdvisoryScoresCannotAuthorize",
    },
}
want = {("edu.extraction." + cls, test) for cls, tests in EXPECTED.items() for test in tests}
observed = set()
reports = sorted(Path(__file__).resolve().parent.joinpath("target/surefire-reports").glob("TEST-*.xml"))
if len(reports) != len(EXPECTED):
    raise SystemExit("missing or extra report")
for report in reports:
    suite = ET.parse(report).getroot()
    if any(int(suite.attrib.get(key, "-1")) != 0 for key in ("errors", "failures", "skipped")):
        raise SystemExit("failed or skipped suite: " + report.name)
    cases = suite.findall("testcase")
    if len(cases) != int(suite.attrib["tests"]):
        raise SystemExit("suite count mismatch")
    for case in cases:
        key = (case.attrib["classname"], case.attrib["name"])
        if key in observed or any(case.find(tag) is not None for tag in ("error", "failure", "skipped")):
            raise SystemExit("invalid receipt: " + str(key))
        observed.add(key)
if observed != want:
    raise SystemExit(f"missing={want-observed}; unexpected={observed-want}")
print("AI_S45_NAMED_CONTRACTS_PASS", len(observed))
