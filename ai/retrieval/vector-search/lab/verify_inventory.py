import json
from pathlib import Path
import xml.etree.ElementTree as ET
root=Path(__file__).parent
manifest=json.loads((root/"inventory.json").read_text())
for directory,expected in manifest.items():
    observed={}
    reports=list((root/"target"/directory).glob("TEST-*.xml"))
    if not reports: raise SystemExit(f"missing reports: {directory}")
    for path in reports:
        for case in ET.parse(path).getroot().findall("testcase"):
            if any(case.find(tag) is not None for tag in ("failure","error","skipped")):
                raise SystemExit(f"nonpassing test: {case.attrib}")
            observed.setdefault(case.attrib["classname"],[]).append(case.attrib["name"])
    normalized={k:sorted(v) for k,v in observed.items()}
    if normalized!=expected: raise SystemExit(f"inventory mismatch: {directory}: {normalized!r}")
    print(directory,sum(map(len,normalized.values())),"named VS tests passed")
