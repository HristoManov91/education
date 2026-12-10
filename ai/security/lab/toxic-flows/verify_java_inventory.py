"""Require all independently named Java cases and no failures/skips."""
from pathlib import Path
import xml.etree.ElementTree as ET

EXPECTED = {
    "actualQualifiedCatalogAndPublicReceiptDispatch",
    "restrictedReadBlocksPublicReceiptBeforeActualDispatch",
    "independentSessionDoesNotInheritOrEraseOtherSessionLabel",
    "readOnlyHintNeverGrantsWriteCapability",
    "serverQualifiedNamePreventsShadowing",
    "wrongTenantDestinationAndUnknownLineageFailClosed",
    "foreignOrClosedSessionCannotDispatch",
    "changedDescriptionForSameToolNeedsFreshReview",
    "changedInputOutputSchemaOrAnnotationsCannotReuseApproval",
    "addedRemovedOrDuplicateToolRosterDenied",
    "exactArtifactBytesAndLauncherDriftDeniedBeforeDiscoveryOrDispatch",
    "revocationStopsExistingGrantWithoutAutomaticReapproval",
}
reports = sorted(Path(__file__).resolve().parent.joinpath(
    "java/target/surefire-reports").glob("TEST-*.xml"))
if len(reports) != 1:
    raise SystemExit("missing or unexpected Java report")
suite = ET.parse(reports[0]).getroot()
if any(int(suite.attrib.get(key, "-1")) != 0 for key in ("errors", "failures", "skipped")):
    raise SystemExit("failed/skipped Java suite")
cases = suite.findall("testcase")
names = {case.attrib["name"] for case in cases}
if (int(suite.attrib["tests"]) != len(EXPECTED) or len(cases) != len(EXPECTED)
        or names != EXPECTED
        or any(case.attrib["classname"] != "edu.toxic.ToxicFlowTest"
               or any(case.find(tag) is not None for tag in ("error", "failure", "skipped"))
               for case in cases)):
    raise SystemExit("Java named evidence missing or unexpected")
print("AI_S47_MCP_CONTRACTS_PASS", len(cases))
