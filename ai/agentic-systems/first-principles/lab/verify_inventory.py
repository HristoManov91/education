import json
from pathlib import Path
import xml.etree.ElementTree as ET
root=Path(__file__).parent
expected=json.loads((root/"inventory.json").read_text())
actual={}
for path in (root/"target/surefire-reports").glob("TEST-*.xml"):
    for case in ET.parse(path).getroot().findall("testcase"):
        if any(case.find(tag) is not None for tag in ("failure","error","skipped")):
            raise SystemExit(f"nonpassing test: {case.attrib}")
        actual.setdefault(case.attrib["classname"],[]).append(case.attrib["name"])
actual={k:sorted(v) for k,v in actual.items()}
if actual!=expected: raise SystemExit(f"inventory mismatch: {actual!r}")
print(sum(map(len,actual.values())), "named AFP tests passed")
