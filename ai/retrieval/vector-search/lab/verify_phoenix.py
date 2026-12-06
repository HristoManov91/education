"""Read the actual exported trace from isolated Phoenix 17.5.0; no provider APIs."""
import json
import pathlib
import time
import urllib.request
import urllib.error
import re

trace=pathlib.Path("target/phoenix-trace-id.txt").read_text().strip()
assert re.fullmatch(r"[a-f0-9]{32}",trace)
url="http://127.0.0.1:6006/v1/projects/education-vs/spans?trace_id="+trace
rows=[]
for _ in range(30):
    try:
        with urllib.request.urlopen(url,timeout=3) as r:
            rows=json.load(r)["data"]
        if len(rows)>=3: break
    except urllib.error.HTTPError as e:
        if e.code!=404: raise
    time.sleep(1)
assert len(rows)==3,rows
by={s["name"]:s for s in rows}
assert set(by)=={"vs.agent","vs.tool","vs.retrieve"},by.keys()
a,t,r=(by[name] for name in ("vs.agent","vs.tool","vs.retrieve"))
assert all(s["context"]["trace_id"]==trace for s in rows)
assert t["parent_id"]==a["context"]["span_id"] and r["parent_id"]==t["context"]["span_id"],rows
assert (a["span_kind"],t["span_kind"],r["span_kind"])==("AGENT","TOOL","RETRIEVER"),rows
# Phoenix may unflatten dotted attributes to nested objects/lists; normalize both shapes.
def flatten(obj,prefix=""):
    if isinstance(obj,dict):
        result={}
        for k,v in obj.items(): result.update(flatten(v,prefix+str(k)+"."))
        return result
    if isinstance(obj,list):
        result={}
        for i,v in enumerate(obj): result.update(flatten(v,prefix+str(i)+"."))
        return result
    return {prefix[:-1]:obj}
attrs=flatten(r["attributes"])
assert attrs["vs.result_count"]==3,attrs
for i,id in enumerate(("3","4","5")):
    assert attrs[f"retrieval.documents.{i}.document.id"]==id,attrs
    assert isinstance(attrs[f"retrieval.documents.{i}.document.score"],(int,float))
    assert abs(attrs[f"retrieval.documents.{i}.document.score"]+attrs[f"vs.distance.{i}"]-1)<1e-6
for span in rows:
    fields=flatten(span["attributes"])
    assert not any(any(term in key.lower() for term in ("prompt","embedding.vector","document.content","input.value","output.value","authorization","api_key","password")) for key in fields),fields
print("VS_PHOENIX_TRACE_PERSISTED_PASS",trace)
