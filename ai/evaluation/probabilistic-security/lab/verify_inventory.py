import json
from pathlib import Path
import xml.etree.ElementTree as ET

root=Path(__file__).parent
manifest=json.loads((root/"inventory.json").read_text())
for module, expected in manifest.items():
    observed={}
    reports=list((root/module/"target/surefire-reports").glob("TEST-*.xml"))
    if not reports:
        raise SystemExit(f"missing reports: {module}")
    for path in reports:
        suite=ET.parse(path).getroot()
        for case in suite.findall("testcase"):
            if any(case.find(tag) is not None for tag in ("failure","error","skipped")):
                raise SystemExit(f"nonpassing test: {module} {case.attrib}")
            names=observed.setdefault(case.attrib["classname"],[])
            names.append(case.attrib["name"])
    normalized={k:sorted(v) for k,v in observed.items()}
    if normalized!=expected:
        raise SystemExit(f"inventory mismatch: {module}: {normalized!r}")
    print(module, sum(map(len,normalized.values())), "named tests passed")
