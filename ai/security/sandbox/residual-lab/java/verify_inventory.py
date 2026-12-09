"""Guard actual named Surefire evidence, not merely Maven success."""
from pathlib import Path
import xml.etree.ElementTree as ET

expected = {
    "PolicyTest": {
        "allEightCapabilityCombinationsAreClassifiedAndAdmittedOnlyWhenAllowed",
        "fullGrantNotNarrowRequestDeterminesTriadAndNoPrivilegeExpansion",
        "missingLayerOrNonIndependentEvidenceCannotPass",
        "strongOtherLayersNeverAverageAwayWeakNetworkOrCompute",
        "unavailableSandboxOrChangedRevisionNeverDispatches",
        "trustedPolicyAndEvidenceAreImmutableSnapshots",
    },
    "EgressTest": {
        "exactTrustedRouteReachesActualServiceButWrongOperationNeverDispatches",
        "approvedServiceRedirectIsRejectedWhileOtherReceiverRemainsReachable",
        "rejectedUpstreamStatusIsNotSuccessAndNoOtherReceiverCalled",
    },
}
observed=set()
for report in Path(__file__).resolve().parent.joinpath("target/surefire-reports").glob("TEST-*.xml"):
    for case in ET.parse(report).getroot().findall("testcase"):
        key=(case.attrib["classname"].split(".")[-1],case.attrib["name"])
        if key in observed or any(case.find(tag) is not None for tag in ("error","failure","skipped")):
            raise SystemExit("invalid test receipt: "+str(key))
        observed.add(key)
want={(cls,name) for cls,names in expected.items() for name in names}
if observed!=want:
    raise SystemExit(f"missing={want-observed}; unexpected={observed-want}")
print("AI_S41_JAVA_NAMED_CONTRACTS_PASS",len(observed))
