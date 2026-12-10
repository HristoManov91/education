"""Build the rule JAR and independently resolve/test it in a separate consumer.

Run only on trusted, reviewed teaching fixtures. No generated candidate is executed.
An infrastructure/build failure is not counted as a killed architectural mutant.
"""
from pathlib import Path
import os
import subprocess
import tempfile
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
EXPECTED = {
    "ArchitectureMutationTest": {
        "approvedBaselineAndUnitHandlerTestPass",
        "renameSurvivesNameOnlyRuleButOwnershipRuleDetects",
        "mediatorPresenceSurvivesDirectRepositoryButBoundaryDetects",
        "unapprovedIntermediateGatewayIsNotAllowed",
        "domainInversionCaughtByExactRule",
        "missingMediatorFailsButEmptySelectionAlsoFails",
        "validHandlerRenamePassesStrongRules",
        "uncompilableMutationIsInvalidNotKilled",
        "fullWiringMarkerAndDirectHandlerScopeAreSeparate",
    },
    "FrozenBaselineTest": {
        "reviewedBootstrapKnownDebtAndNewDebtOnActualStore",
        "reviewedShrinkAndReintroductionActuallyFail",
        "readOnlyCannotBootstrapOrSilentlyUpdate",
        "reviewedStoreRejectsWideningAndUnknownRuleThenAllowsOnlyShrink",
        "equalCountReplacementCannotWidenReviewedBaseline",
    },
    "CompilerRulesTest": {
        "systemTimeCallsFailWithResolvedDiagnostic",
        "explicitClockAndUnrelatedNowMethodAreAllowed",
        "systemTimeInInfrastructureIsOutsideSelectedScope",
        "aggregateLocalDecisionProducesNonblockingWarning",
        "externalDependencyAndDelegatedAggregateBehaviorAreAllowed",
        "nonAggregateOrNonPrivateOrNonHandlerMethodsAreNotClassified",
    },
    "CommentRuleTest": {
        "realLineAndBlockCommentsRequireReasonWithExactLocations",
        "explicitReasonsAndCommentLookingStringsAreAllowed",
        "noCommentsIsAValidControl",
    },
    "PackagingTest": {"allRulesComeFromSeparateVersionedJar"},
}


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def verify_reports(directory):
    want = {("edu.drift.consumer." + name, method)
            for name, methods in EXPECTED.items() for method in methods}
    observed = set()
    reports = sorted(directory.glob("TEST-*.xml"))
    require(len(reports) == len(EXPECTED), "missing or extra Surefire reports")
    for report in reports:
        suite = ET.parse(report).getroot()
        for key in ("errors", "failures", "skipped"):
            require(int(suite.attrib.get(key, "-1")) == 0, f"invalid {key}: {report.name}")
        cases = suite.findall("testcase")
        require(int(suite.attrib["tests"]) == len(cases), "suite count mismatch")
        for case in cases:
            key = (case.attrib["classname"], case.attrib["name"])
            require(key not in observed, f"duplicate receipt: {key}")
            require(not any(case.find(tag) is not None for tag in ("error", "failure", "skipped")),
                    f"failed/aborted receipt: {key}")
            observed.add(key)
    require(observed == want, f"missing={want-observed}; unexpected={observed-want}")
    print("AI_S44_NAMED_CONTRACTS_PASS", len(observed))


def main():
    with tempfile.TemporaryDirectory(prefix="education-drift-maven-") as directory:
        repo = Path(directory)
        common = ["mvn", "-B", "-ntp", "-Dmaven.repo.local=" + str(repo),
                  "-DskipTests=false", "-Dmaven.test.skip=false",
                  "-Dmaven.test.failure.ignore=false"]
        subprocess.run(common + ["-f", str(HERE / "rules/pom.xml"), "clean", "install"],
                       check=True, timeout=600)
        installed = repo / "edu/drift/guardrail-rules/1.0.0/guardrail-rules-1.0.0.jar"
        built = HERE / "rules/target/guardrail-rules-1.0.0.jar"
        require(installed.is_file() and built.is_file() and installed.read_bytes() == built.read_bytes(),
                "separate rule artifact missing or different")
        subprocess.run(common + ["-f", str(HERE / "consumer/pom.xml"), "clean", "test"],
                       check=True, timeout=600)
        verify_reports(HERE / "consumer/target/surefire-reports")


if __name__ == "__main__":
    main()
