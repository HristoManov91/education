import json
from pathlib import Path
root=Path(__file__).parent
tasks={}
for line in (root/"src/test/resources/fixtures/golden.tsv").read_text().splitlines():
    id,prompt,ids,arms=line.split("\t")
    assert id not in tasks
    tasks[id]=([int(x) for x in ids.split(",")] if ids else [],set(arms.split(",")))
arms={"FLAT","EXTENDED","STRUCTURED","HYBRID"}
rows=json.loads((root/"target/nlq-matrix.json").read_text())
expected={(t,a) for t in tasks for a in arms}
observed=[(r["task"],r["arm"]) for r in rows]
assert len(observed)==len(expected)==40 and set(observed)==expected
counts={}
for r in rows:
    ids,supported=tasks[r["task"]]
    assert r["expected"]==ids
    if r["arm"] in supported:
        assert r["status"]=="PASS" and r["specification"]==r["querydsl"]==ids
        assert r["modelCalls"]==1 and r["toolCalls"]==(0 if r["arm"]=="STRUCTURED" else 1)
        assert r["inputTokens"]==20 and r["outputTokens"]==5
        assert r["schemaBytes"]>0 and r["extractionNanos"]>=0 and r["queryNanos"]>=0
        assert not {6,7}&set(ids)
    else:
        assert r["status"]=="UNSUPPORTED" and r["modelCalls"] is None and not r["specification"] and not r["querydsl"]
    counts[r["status"]]=counts.get(r["status"],0)+1
assert counts=={"PASS":29,"UNSUPPORTED":11},counts
print("NLQ_MATRIX_40_RECORDS_VERIFIED",counts)
