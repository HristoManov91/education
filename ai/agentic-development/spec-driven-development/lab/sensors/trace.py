"""Strict teaching-format traceability + actual JUnit evidence; not full AIUP/BPMN parser."""
import argparse, hashlib, json, re
from pathlib import Path
import xml.etree.ElementTree as ET
from governance import acceptance_ok
ROOT=Path(__file__).resolve().parents[1]
UC=re.compile(r"UC-\d{3}")
TC=re.compile(r"TC-\d{3}")
REQ=re.compile(r"(?:FR|NFR|C)-\d{3}")
BR=re.compile(r"BR-\d{3}")
RULE=re.compile(r"UC-\d{3} BR-\d{3}")
STATES={"Draft","Reviewed","Approved","Implemented","Tested","Done","Obsolete"}
TC_STATES={"Draft","Reviewed","Approved","Automated","Obsolete"}
BPMN="{http://www.omg.org/spec/BPMN/20100524/MODEL}"

def need(condition,message):
    if not condition: raise ValueError(message)

def unique(values,label):
    need(len(values)==len(set(values)),f"duplicate {label}: {values}")
    return values

def metadata(text,label):
    values=re.findall(r"^\*\*"+re.escape(label)+r":\*\* (.+)$",text,re.M)
    need(len(values)==1,f"missing/duplicate {label}")
    return values[0].strip()

def split(value,pattern,label,allow_repeat=False):
    if value=="—": return []
    parts=value.split(", ")
    need(all(pattern.fullmatch(x) for x in parts),f"invalid {label}: {value}")
    return parts if allow_repeat else unique(parts,label)

def ident(path,text,pattern):
    m=re.match(r"^# ("+pattern.pattern+r") — .+\n",text)
    need(m and path.name.startswith(m.group(1)+"-"),f"invalid document ID: {path.name}")
    return m.group(1)

def parse_spec(root):
    spec=root/"spec"; requirements={}
    for line in (spec/"requirements.md").read_text().splitlines():
        if not line.startswith("| ") or line.startswith(("| ID ","| ---")): continue
        cells=[x.strip() for x in line.strip("|").split("|")]
        need(len(cells)==3 and REQ.fullmatch(cells[0]) and cells[2],"invalid requirement row")
        rid=cells[0];need(rid not in requirements,f"duplicate requirement {rid}")
        requirements[rid]=split(cells[1],UC,"requirement UC")
        need(not rid.startswith("FR-") or requirements[rid],f"orphan functional requirement {rid}")
    need(requirements,"empty requirements")
    ucs={}
    for path in sorted((spec/"use_cases").glob("UC-*.md")):
        text=path.read_text();uid=ident(path,text,UC);need(uid not in ucs,f"duplicate {uid}")
        state=metadata(text,"Status");need(state in STATES,f"unknown UC status {uid}")
        reqs=split(metadata(text,"Requirements"),REQ,"UC requirements")
        refs=split(metadata(text,"Uses rules"),RULE,"rule citation")
        for heading in ("Actor","Preconditions","Main Success Scenario","Postconditions"):
            need(len(re.findall(r"^## "+heading+r"$",text,re.M))==1,f"missing/duplicate {uid} {heading}")
        alts=unique(re.findall(r"^### (A\d+): .+$",text,re.M),"alternative")
        rules=unique(re.findall(r"^### (BR-\d{3}): .+$",text,re.M),"local rule")
        # Reject any malformed/unrecognized level-3 heading instead of silently ignoring it.
        need(len(alts)+len(rules)==len(re.findall(r"^### .+$",text,re.M)),f"unrecognized heading {uid}")
        need(reqs and rules,f"empty trace contract {uid}")
        ucs[uid]={"status":state,"reqs":reqs,"scenarios":["MSS",*alts],"own":[uid+" "+r for r in rules],"refs":refs}
    need(ucs,"no use cases")
    for rid,ids in requirements.items():
        need(all(u in ucs for u in ids),f"unknown UC in requirement {rid}")
        observed=sorted(u for u,c in ucs.items() if rid in c["reqs"] and c["status"]!="Obsolete")
        need(sorted(ids)==observed,f"requirement mirror mismatch {rid}")
    all_rules={r for c in ucs.values() for r in c["own"]}
    for uid,c in ucs.items():
        need(set(c["reqs"])<=requirements.keys(),f"unknown requirement {uid}")
        need(set(c["refs"])<=all_rules and not set(c["refs"])&set(c["own"]),f"invalid rule citation {uid}")
    processes={}
    for path in sorted((spec/"processes").glob("BP-*.bpmn")):
        text=path.read_text();need("<!DOCTYPE" not in text.upper() and "<!ENTITY" not in text.upper(),"DTD denied")
        p=ET.fromstring(text).find(BPMN+"process")
        need(p is not None,"missing process")
        pid=p.attrib.get("id","");need(re.fullmatch(r"BP-\d{3}",pid) and path.name.startswith(pid+"-") and pid not in processes,"invalid process id")
        nodes={};edges=[];edge_ids=[]
        for el in p:
            tag=el.tag.removeprefix(BPMN);nid=el.attrib.get("id","")
            need(nid,"missing node ID")
            if tag=="sequenceFlow":
                edge_ids.append(nid);edges.append((el.attrib.get("sourceRef"),el.attrib.get("targetRef")));continue
            need(tag in {"startEvent","endEvent","task","exclusiveGateway"} and nid not in nodes,"invalid BPMN node")
            if tag=="task":need(el.attrib.get("name") in ucs,"unknown task UC")
            nodes[nid]=(tag,el.attrib.get("name"))
        unique(edge_ids,"flow");need(not set(edge_ids)&nodes.keys(),"flow/node collision")
        need(len(edges)==len(set(edges)) and all(a in nodes and b in nodes for a,b in edges),"invalid edges")
        starts=[n for n,(tag,_) in nodes.items() if tag=="startEvent"];need(len(starts)==1,"one start required")
        adj={n:[b for a,b in edges if a==n] for n in nodes}
        incoming={n:sum(b==n for a,b in edges) for n in nodes}
        for n,(tag,_) in nodes.items():
            need((incoming[n]==0)==(tag=="startEvent"),"invalid incoming edges")
            need((len(adj[n])==0 if tag=="endEvent" else len(adj[n])>=2 if tag=="exclusiveGateway" else len(adj[n])==1),"invalid outgoing edges")
        result=[];visited=set()
        def visit(n,seen,steps,uses):
            need(n not in seen and len(seen)<64,"cyclic/oversize process")
            visited.add(n);tag,uc=nodes[n]
            if tag=="task":steps=steps+[n];uses=uses+[uc]
            if tag=="endEvent":
                need(steps and len(result)<100,"empty/oversize paths");result.append((tuple(steps),tuple(uses)));return
            for b in adj[n]:visit(b,seen|{n},steps,uses)
        visit(starts[0],set(),[],[])
        need(visited==nodes.keys(),"unreachable process node");unique(result,"process path")
        processes[pid]=set(result)
    need(processes,"no processes")
    tcs={}
    for path in sorted((spec/"test_cases").glob("TC-*.md")):
        text=path.read_text();tid=ident(path,text,TC);need(tid not in tcs,f"duplicate {tid}")
        state=metadata(text,"Status");need(state in TC_STATES,"invalid TC status")
        pid=metadata(text,"Process");steps=split(metadata(text,"Path"),re.compile(r"[a-z][a-z0-9_]*"),"path",True)
        uses=split(metadata(text,"Use cases"),UC,"journey UC",True)
        need(pid in processes and (tuple(steps),tuple(uses)) in processes[pid],f"unknown journey path {tid}")
        tcs[tid]={"status":state,"process":pid,"path":steps,"uses":uses}
    for pid,paths in processes.items():
        actual=[(tuple(c["path"]),tuple(c["uses"])) for c in tcs.values() if c["process"]==pid and c["status"]!="Obsolete"]
        unique(actual,"journey path");need(set(actual)==paths,f"missing process path {pid}")
    plan=json.loads((spec/"release-plan.json").read_text())
    need(set(unique(plan["useCases"],"planned UC"))=={u for u,c in ucs.items() if c["status"]!="Obsolete"},"release UC scope mismatch")
    need(set(unique(plan["testCases"],"planned TC"))=={t for t,c in tcs.items() if c["status"]!="Obsolete"},"release TC scope mismatch")
    need(set(plan)=={"useCases","testCases","scope"},"invalid release plan fields")
    questions=(spec/"open_questions.md").read_text()
    headings=re.findall(r"^## (OQ-\d{3}): .+$",questions,re.M)
    unique(headings,"open question");need(len(headings)==len(re.findall(r"^## .+$",questions,re.M)),"malformed open question")
    blocks=[]
    for section in re.split(r"^## OQ-\d{3}: .+$",questions,flags=re.M)[1:]:
        scope=metadata(section,"Scope");state=metadata(section,"State")
        need(state in {"Blocking","Resolved","Deferred"},"invalid open question state")
        if state=="Blocking":blocks.append(scope)
    need(plan["scope"] not in blocks and not set(plan["useCases"])&set(blocks) and not set(plan["testCases"])&set(blocks),"blocking open question in release scope")
    return ucs,tcs,plan

def snapshot(root):
    paths=[]
    for folder in ("spec","src","sensors","skills","oracle"):
        paths.extend(p for p in (root/folder).rglob("*") if p.is_file() and "__pycache__" not in p.parts)
    paths.extend([root/"pom.xml",root/"inventory.json"])
    manifest={str(p.relative_to(root)):hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(paths)}
    return {"files":manifest,"digest":hashlib.sha256(json.dumps(manifest,sort_keys=True,separators=(",",":")).encode()).hexdigest()}

def actual_reports(root):
    inventory=json.loads((root/"inventory.json").read_text());passed=set()
    for folder,expected in inventory.items():
        observed={}
        reports=sorted((root/"target"/folder).glob("TEST-*.xml"));need(reports,f"missing reports {folder}")
        for path in reports:
            suite=ET.parse(path).getroot()
            cases=suite.findall("testcase")
            need(cases and int(suite.attrib["tests"])==len(cases),"invalid report count")
            need(all(int(suite.attrib.get(key,"0"))==0 for key in ("failures","errors","skipped")),"nonpassing suite")
            for c in cases:
                need(not any(c.find(t) is not None for t in ("failure","error","skipped")),"nonpassing test")
                cls,name=c.attrib["classname"],c.attrib["name"];key=(cls,name)
                need(key not in passed,"duplicate executed test")
                passed.add(key);observed.setdefault(cls,[]).append(name)
        need({k:sorted(v) for k,v in observed.items()}==expected,f"inventory mismatch {folder}")
    return passed

def coverage(ucs,tcs,plan,mappings,passed,digest,acceptance=None):
    scenarios=set();rules=set();journeys=set();seen=set()
    for m in mappings:
        key=(m["className"],m["method"])
        need(key not in seen,"duplicate mapping");seen.add(key)
        need(key in passed,"mapped test not executed")
        uid=m["id"]
        if m["kind"]=="UC":
            need(uid in ucs and uid in plan["useCases"],"unknown use case annotation")
            c=ucs[uid]
            need(m["scenario"] in c["scenarios"],"unknown scenario")
            cited=unique(m["rules"],"test rule")
            need(set(cited)<=set(c["own"]+c["refs"]),"unknown or unrelated rule")
            scenarios.add((uid,m["scenario"]))
            rules.update((uid,r) for r in cited)
        elif m["kind"]=="TC":
            need(uid in tcs and uid in plan["testCases"] and uid not in journeys,"unknown/duplicate journey")
            need(m["path"]==tcs[uid]["path"] and m["useCases"]==tcs[uid]["uses"],"journey path mismatch")
            journeys.add(uid)
        else: raise ValueError("unknown mapping kind")
    want_s={(u,s) for u in plan["useCases"] for s in ucs[u]["scenarios"]}
    want_r={(u,r) for u in plan["useCases"] for r in ucs[u]["own"]+ucs[u]["refs"]}
    need(scenarios==want_s,f"scenario coverage missing {want_s-scenarios}")
    need(rules==want_r,f"rule coverage missing {want_r-rules}")
    need(journeys==set(plan["testCases"]),"journey coverage missing")
    need(all(ucs[u]["status"] in {"Approved","Implemented","Tested","Done"} for u in plan["useCases"]),"unapproved UC")
    need(all(tcs[t]["status"] in {"Approved","Automated"} for t in plan["testCases"]),"unapproved TC")
    accepted=acceptance_ok(acceptance,digest,plan["useCases"])
    if any(ucs[u]["status"]=="Done" for u in plan["useCases"]):
        need(accepted,"Done without independent snapshot acceptance")
    if acceptance is not None:need(accepted,"invalid external acceptance record")
    return {"snapshot":digest,"scenarioCoverage":[len(scenarios),len(want_s)],"ruleCoverage":[len(rules),len(want_r)],
            "journeyCoverage":[len(journeys),len(plan["testCases"])],"executedTests":len(passed),"recommendation":"Tested / Automated",
            "businessAcceptance":"FIXTURE RECORD VALIDATED; NO REAL HUMAN ACCEPTANCE" if accepted else "NOT PERFORMED"}

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("command",choices=["lint","snapshot","verify"]);parser.add_argument("evidence",nargs="?")
    parser.add_argument("--acceptance",type=Path,help="external independently reviewed fixture record; never included in snapshot")
    args=parser.parse_args()
    u,t,p=parse_spec(ROOT)
    if args.command=="lint":print("SDD_SPEC_LINT_PASS",len(u),len(t));return
    snap=snapshot(ROOT)
    path=Path(args.evidence)
    if args.command=="snapshot":path.write_text(json.dumps(snap,indent=2));print("SDD_SNAPSHOT",snap["digest"]);return
    need(json.loads(path.read_text())==snap,"source/spec/test snapshot drift")
    mappings=json.loads((ROOT/"target/test-mapping.json").read_text())
    acceptance=json.loads(args.acceptance.read_text()) if args.acceptance else None
    result=coverage(u,t,p,mappings,actual_reports(ROOT),snap["digest"],acceptance)
    (ROOT/"target/spec-coverage.json").write_text(json.dumps(result,indent=2))
    print("SDD_TRACE_COVERAGE_PASS",json.dumps(result,sort_keys=True))
if __name__=="__main__":main()
