"""Reject missing, skipped, failing or stale/misidentified test methods."""
from pathlib import Path
import xml.etree.ElementTree as ET

EXPECTED={
    "AsyncReviewTest":{
        "pendingGuardDefersActionAndNormalCompletionRunsOnce",
        "failedGuardRefutesClaimThatDependentActionRecoversFailure",
        "alreadyFailedGuardDoesNotInvokeDependentAction",
        "normalGuardDoesNotHideFailureFromReturnedStage",
        "asyncComposeUsesControlledExecutorOnlyAfterNormalCompletion",
        "handleSeesBothOutcomesAndCanReplaceFailure",
        "exceptionallyOnlyRunsOnFailureAndDoesNotMutateOriginal",
        "whenCompleteObservesWithoutRecoveringOriginalFailure",
        "throwingObserverFailsNormalStageButOriginalFailureTakesPrecedence",
        "recoveringBeforeComposeActuallyViolatesFailClosedContract",
        "eagerInvocationStartsEffectEvenThoughDependentResultStillFails",
    },
    "DomainContextTest":{
        "validExplicitOptionalAndRequiredValuesPreserved",
        "strictDomainRejectsImplicitMissingAndInvalidValues",
        "adapterNormalizesOnlyExplicitlyOptionalLegacyField",
        "copiedDefaultsCompileAndConstructButViolateIndependentContract",
    },
}
observed=set()
root=Path(__file__).resolve().parent/"target"/"surefire-reports"
for p in sorted(root.glob("TEST-*.xml")):
    suite=ET.parse(p).getroot()
    for test in suite.findall("testcase"):
        key=(test.attrib["classname"].split(".")[-1],test.attrib["name"])
        if key in observed or any(test.find(tag) is not None for tag in ("error","failure","skipped")):
            raise SystemExit("invalid test receipt: "+str(key))
        observed.add(key)
expected={(cls,name) for cls,names in EXPECTED.items() for name in names}
if observed!=expected:
    raise SystemExit(f"inventory mismatch: missing={expected-observed} extra={observed-expected}")
print("AI_S39_JAVA_NAMED_CONTRACTS_PASS",len(observed))
