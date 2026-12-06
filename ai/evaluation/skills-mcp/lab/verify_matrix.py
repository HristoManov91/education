"""Validate saved actual run records without another model call."""
import json
from pathlib import Path
rows=json.loads(Path("target/sme-matrix.json").read_text())
arms={"BASE","SKILL","MCP","MCP_DISCOVERY","SKILL_MCP"}
expected={(t,i,a) for t in ("stable","preview","trap") for i in (1,2) for a in arms}
observed=[(r["key"]["task"],r["key"]["trial"],r["key"]["arm"]) for r in rows]
assert len(observed)==len(expected) and set(observed)==expected,observed
assert {r["snapshot"] for r in rows}=={"9e677567ac7d3dbe55cece1072f20d195df810e1db9bcfd790b8cd18c196035e"}
for r in rows:
    a=r["key"]["arm"]
    assert not r["error"] and r["rounds"]
    assert all(x["input"] is not None and x["output"] is not None for x in r["rounds"])
    assert [x["index"] for x in r["rounds"]]==list(range(1,len(r["rounds"])+1))
    assert len({o["id"] for o in r["observed"]})==len(r["observed"])
    lookup=[x for x in r["receipts"] if x["name"]=="lookup_api"]
    seen=[o for o in r["observed"] if o["name"]=="lookup_api"]
    if a in {"MCP","MCP_DISCOVERY","SKILL_MCP"}:
        assert len(lookup)==len(seen)==1 and lookup[0]["success"]
        assert lookup[0]["result"]==seen[0]["result"]
        assert json.loads(lookup[0]["result"])==[{"text":r["answer"]}]
    else:
        assert r["answer"]=="UNKNOWN" and not lookup
    if a=="MCP_DISCOVERY":
        assert r["rounds"][0]["offered"]==["toolSearchTool"]
        assert any(o["name"]=="toolSearchTool" for o in r["observed"])
print("SME_MATRIX_30_RECORDS_VERIFIED")
