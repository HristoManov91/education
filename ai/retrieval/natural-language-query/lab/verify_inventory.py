import json
from pathlib import Path
import xml.etree.ElementTree as ET
root=Path(__file__).parent
manifest=json.loads((root/"inventory.json").read_text())
for folder,expected in manifest.items():
    observed={}
    reports=list((root/"target"/folder).glob("TEST-*.xml"))
    assert reports,folder
    for p in reports:
        suite=ET.parse(p).getroot()
        cases=suite.findall("testcase")
        assert cases and int(suite.attrib["tests"])==len(cases),p
        assert all(int(suite.attrib.get(k,"0"))==0 for k in ("failures","errors","skipped")),p
        for c in cases:
            assert not any(c.find(t) is not None for t in ("failure","error","skipped")),c.attrib
            observed.setdefault(c.attrib["classname"],[]).append(c.attrib["name"])
    assert {k:sorted(v) for k,v in observed.items()}==expected,observed
    print(folder,sum(map(len,observed.values())),"named tests passed")
