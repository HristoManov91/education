"""Offline canonical navigation check and renderer."""
import argparse
import json
import re
from pathlib import Path
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[1]
NAMED={"INSTRUCTION-LAYERS.md","SKILLS-TOOLS-AND-MCP.md","PLANNING-AGENTS-ORCHESTRATION.md","HANDOFF-AND-RESUME.md","HANDS-ON.md","PROJECT-SETUP-GUIDE.md","VENDOR-MAPPING.md","MODERN-JAVA-REVIEW-CONTRACT.md"}
def require(ok,msg):
    if not ok: raise ValueError(msg)
def unique(rows,key,label):
    values=[row[key] for row in rows]
    require(len(values)==len(set(values)),f"duplicate {label}")
    return set(values)
def path(root,p):
    require(isinstance(p,str) and not p.startswith("/") and not any(x in ("",".","..") for x in p.split("/")),f"invalid path {p}")
    require((root/p).is_file(),f"missing path {p}")
def module_roots(root):
    ai=root/"ai"
    return {p.relative_to(root).as_posix() for p in list(ai.glob("*/README.md"))+list(ai.glob("*/*/README.md"))
        if p.parent.name not in {"curriculum","lab","live","example-project"} and p.parent.parent.name!="curriculum"}
def chapters(root,module):
    return {p.relative_to(root).as_posix() for p in (root/module).parent.glob("*.md")
        if re.fullmatch(r"\d{2}(?:-.*)?\.md",p.name) or (module=="ai/agentic-development/README.md" and p.name in NAMED)}
def source_ids(root):
    ids=[m.group(1) for line in (root/"ai/SOURCE-REGISTER.md").read_text().splitlines() if (m:=re.match(r"^\|\s*(AI-S\d+)\s*\|",line))]
    require(len(ids)==len(set(ids)),"duplicate source register ID")
    return set(ids)
def validate(cat,root=ROOT):
    require(cat["schema"]==1,"unsupported schema")
    tracks=unique(cat["tracks"],"id","track")
    by={t["id"]:t for t in cat["tracks"]}
    require(bool(tracks),"empty track roster")
    for t in cat["tracks"]:
        require(re.fullmatch(r"T\d{2}",t["id"]) and t["status"] in {"existing","partial","gap"} and t["title"] and t["description"],"invalid track")
        pre=t["prerequisites"]
        require(set(pre)<=tracks and len(pre)==len(set(pre)) and t["id"] not in pre,"invalid prerequisites")
    seen=set();active=set()
    def visit(i):
        require(i not in active,"prerequisite cycle")
        if i in seen:return
        active.add(i)
        for p in by[i]["prerequisites"]:visit(p)
        active.remove(i);seen.add(i)
    for i in tracks:visit(i)
    mods=unique(cat["modules"],"path","module")
    expected=module_roots(root)
    require(mods==expected,f"module inventory mismatch missing={expected-mods} extra={mods-expected}")
    covered=set()
    for m in cat["modules"]:
        path(root,m["path"]);require(m["primary"] in tracks,"invalid module track")
        lesson=unique(m["chapters"],"path","chapter")
        require(lesson==chapters(root,m["path"]),f"chapter inventory mismatch: {m['path']}")
        require(not covered&lesson,"chapter assigned twice");covered|=lesson
        for c in m["chapters"]:path(root,c["path"]);require(c["track"] in tracks,"invalid chapter track")
    unique(cat["concepts"],"id","concept")
    require({c["track"] for c in cat["concepts"]}==tracks,"track without concepts")
    for c in cat["concepts"]:
        require(re.fullmatch(r"[A-Z][A-Z0-9-]+",c["id"]) and c["title"],"invalid concept")
        if c["owner"] is None:require(by[c["track"]]["status"] in {"partial","gap"},"missing owner outside partial/gap track")
        else:path(root,c["owner"])
        refs=unique(c["extensions"],"path","extension")
        require(c["owner"] not in refs,"owner repeated as extension")
        for x in c["extensions"]:path(root,x["path"]);require(bool(x["note"]),"missing extension note")
    sources=unique(cat["sources"],"id","source");expected=source_ids(root)
    require(sources==expected,f"source coverage mismatch missing={expected-sources} extra={sources-expected}")
    for s in cat["sources"]:require(bool(s["tracks"]) and set(s["tracks"])<=tracks and len(s["tracks"])==len(set(s["tracks"])),"invalid source tracks")
    return {"tracks":len(tracks),"modules":len(mods),"chapters":len(covered),"concepts":len(cat["concepts"]),"sources":len(sources)}
def link(p,label):return f"[{label}](../../{p})"
def short(p):return "/".join(p.split("/")[-2:])
def modname(p):return p.removeprefix("ai/").removesuffix("/README.md")
def tl(t):return f"[{t}](LEARNING-ROADMAP.md#{t.lower()})"
def finish(a):return "\n".join(a).rstrip()+"\n"
def render(cat):
    tracks,modules,concepts,sources=(cat[k] for k in ("tracks","modules","concepts","sources"))
    a=["# AI Concept Index","","Generated from [catalog.json](catalog.json). One canonical reading location per concept; additional chapters are specialized evidence, not mandatory duplicate readings. GAP = canonical material still missing.",""]
    for t in tracks:
        a += [f"## {t['id']} — {t['title']}",""]
        for c in (c for c in concepts if c["track"]==t["id"]):
            a += ["### "+c["id"],"","**"+c["title"]+"**","",
                "Основен материал: "+link(c["owner"],short(c["owner"]))+"." if c["owner"] else "**GAP — няма основен материал.**",""]
            for x in c["extensions"]:a.append("- "+link(x["path"],short(x["path"]))+" — "+x["note"])
            if c["extensions"]:a.append("")
    concept=finish(a)
    a=["# AI Learning Roadmap","","Generated from [catalog.json](catalog.json). Existing = наличен материал, не усвоени знания. Partial = известна непълнота. Следвай prerequisites; gaps не забраняват изучаване на наличните глави.","","| Track | Направление | Статус | Prerequisites |","| --- | --- | --- | --- |"]
    for t in tracks:a.append("| "+tl(t["id"])+" | "+t["title"]+" | "+t["status"]+" | "+(", ".join(t["prerequisites"]) or "—")+" |")
    a.append("")
    for t in tracks:
        a += ["## "+t["id"],"",f"**{t['title']}** — {t['description']}","","Начало: "+" · ".join(f"[{c['id']}](CONCEPT-INDEX.md#{c['id'].lower()})" for c in concepts if c["track"]==t["id"])+".","","Основни модули:"]
        ms=[m for m in modules if m["primary"]==t["id"]]
        for m in ms:a.append("- "+link(m["path"],modname(m["path"])))
        if not ms:a.append("- Използвай основните глави в Concept Index.")
        a.append("")
    roadmap=finish(a)
    a=["# AI Module and Chapter Inventory","","Generated from [catalog.json](catalog.json). One primary track per indexed lesson. Classification is based on module outlines and paths, not a claim that every chapter body was semantically audited. Supporting docs, source maps, NotebookLM, contracts and labs remain in place.","","| Module | Primary track | Lessons |","| --- | --- | ---: |"]
    for m in modules:a.append("| "+link(m["path"],modname(m["path"]))+" | "+tl(m["primary"])+" | "+str(len(m["chapters"]))+" |")
    a += ["",f"Total: {len(modules)} modules; {sum(len(m['chapters']) for m in modules)} indexed lessons.",""]
    for m in modules:
        a += ["## "+modname(m["path"]),"","| Lesson | Primary track |","| --- | --- |"]
        for c in m["chapters"]:a.append("| "+link(c["path"],c["path"].split("/")[-1])+" | "+tl(c["track"])+" |")
        a.append("")
    a += ["## Source to track navigation","","Source provenance and exact original URLs stay in [source register](../SOURCE-REGISTER.md). Associations are editorial navigation, not a claim every source directly teaches every associated track.","","| Source | Tracks |","| --- | --- |"]
    for s in sources:a.append("| "+s["id"]+" | "+", ".join(tl(t) for t in s["tracks"])+" |")
    return {"CONCEPT-INDEX.md":concept,"LEARNING-ROADMAP.md":roadmap,"MODULE-INVENTORY.md":finish(a)}
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("--write",action="store_true");args=parser.parse_args()
    cat=json.loads((HERE/"catalog.json").read_text())
    counts=validate(cat)
    for name,value in render(cat).items():
        p=HERE/name
        if args.write:p.write_text(value)
        else:require(p.read_text()==value,f"stale generated index: {name}; run --write")
    print("AI_CURRICULUM_PASS",json.dumps(counts,sort_keys=True))
if __name__=="__main__":main()
