from pathlib import Path
import xml.etree.ElementTree as ET

expected = {
    "distinctProviderGrantShapesAndNoStaticCredential",
    "rejectsWrongIssuerSubjectAudienceSignatureExpiryAndTimeClaims",
    "wrongGrantMappingAndAccountCannotMint",
    "unknownKidRefreshBoundedAndRetiredKeyRejectedAfterTtl",
    "fileIsRereadAtRenewalAndAbsoluteExpiryHonored",
    "hundredConcurrentCallersSingleExchangePerWave",
    "refreshFailureIsFailClosedAndCooldownPreventsStorm",
    "timeoutMalformedWrongScopeAndMissingFileCannotFallback",
    "cacheBindingSeparatesAccountsAndProviderAndRejectsOtherRoute",
    "actualSpringAiCallsWithFreshBearerWithoutIdentityOrApiKey",
    "resource401InvalidatesObservedTokenWithoutExplicitReplay",
    "disabledMappingBlocksRenewalAndAuditAndErrorsAreRedacted",
}
seen=set()
for report in Path(__file__).resolve().parent.joinpath("target/surefire-reports").glob("TEST-*.xml"):
    for case in ET.parse(report).getroot().findall("testcase"):
        name=case.attrib["name"]
        assert case.attrib["classname"]=="edu.wif.FederationTest"
        assert name not in seen and all(case.find(tag) is None for tag in ("error","failure","skipped"))
        seen.add(name)
assert seen==expected, (expected-seen, seen-expected)
print("AI_S40_JAVA_CONTRACTS_PASS",len(seen))
