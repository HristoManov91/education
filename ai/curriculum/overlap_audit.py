"""Deterministic lexical overlap triage; NOT semantic equivalence or an automatic deletion gate."""
import argparse
from collections import defaultdict
from hashlib import sha256
import json
from pathlib import Path
import re
from verify import HERE,ROOT,validate

MIN_WORDS=25
WIDTH=4
MIN_JACCARD=.60
WORD=re.compile(r"[^\W_]+",re.UNICODE)
LINK=re.compile(r"!?\[([^\]]*)\]\([^)\n]*\)")
EXERCISE=re.compile(r"^\*{0,2}(?:упражнение|exercise|checklist)\s*:",re.I)
FENCE=re.compile(r"^\s*("+chr(96)+r"{3,}|~{3,})")

def tokens(text):
    text=LINK.sub(r"\1",text)
    text=re.sub(r"https?://\S+","",text)
    return tuple(WORD.findall(text.casefold()))

def blocks(text):
    """Paragraph prose, exact 1-based inclusive source line ranges."""
    current=[];start=None;fence=None
    def flush(end):
        nonlocal current,start
        if not current:return None
        raw=" ".join(current)
        words=tokens(raw)
        result=(start,end,words) if len(words)>=MIN_WORDS and not EXERCISE.match(raw.lstrip()) else None
        current=[];start=None
        return result
    lines=text.splitlines()
    for i,line in enumerate(lines,1):
        m=FENCE.match(line)
        if m:
            result=flush(i-1)
            if result:yield result
            if fence is None:fence=m.group(1)[0]
            elif m.group(1)[0]==fence:fence=None
            continue
        if fence:continue
        s=line.strip()
        if (not s or s.startswith(("#","|","<!--",">","---","* * *")) or
            re.fullmatch(r"(?:\[.*?\]\(.*?\)\s*[·,;]?\s*)+",s)):
            result=flush(i-1)
            if result:yield result
            continue
        if start is None:start=i
        current.append(s)
    result=flush(len(lines))
    if result:yield result

def shingles(words):
    return frozenset(tuple(words[i:i+WIDTH]) for i in range(len(words)-WIDTH+1))

def compare(documents):
    entries=[]
    for path,text in sorted(documents):
        for start,end,words in blocks(text):
            entries.append({"path":path,"start":start,"end":end,"words":words,"shingles":shingles(words)})
    index=defaultdict(list)
    candidates=[]
    exact_count=0;near_count=0
    for i,e in enumerate(entries):
        others=set()
        for gram in e["shingles"]:others.update(index[gram])
        for j in sorted(others):
            b=entries[j]
            if b["path"]==e["path"]:continue
            equal=e["words"]==b["words"]
            agrams,bgrams=e["shingles"],b["shingles"]
            score=len(agrams&bgrams)/len(agrams|bgrams)
            if not equal and score<MIN_JACCARD:continue
            kind="exact" if equal else "near"
            if equal:exact_count+=1
            else:near_count+=1
            def loc(x):return {"path":x["path"],"line_start":x["start"],"line_end":x["end"]}
            candidates.append({"kind":kind,"jaccard":round(score,6),"a":loc(b),"b":loc(e)})
        for gram in e["shingles"]:index[gram].append(i)
    candidates.sort(key=lambda c:(c["kind"]!="exact",-c["jaccard"],c["a"]["path"],c["a"]["line_start"],c["b"]["path"],c["b"]["line_start"]))
    return {"prose_blocks":len(entries),"exact_pairs":exact_count,"near_pairs":near_count,"candidates":candidates}

def run(root,cat):
    counts=validate(cat,root)
    indexed={ch["path"] for module in cat["modules"] for ch in module["chapters"]}
    paths={p.relative_to(root).as_posix() for p in (root/"ai").rglob("*.md") if "curriculum" not in p.relative_to(root/"ai").parts}
    paths|=indexed
    paths|={x for c in cat["concepts"] for x in [c["owner"],*(e["path"] for e in c["extensions"])] if x and x.endswith(".md")}
    docs=[];manifest=[]
    for p in sorted(paths):
        data=(root/p).read_bytes()
        docs.append((p,data.decode("utf-8")))
        manifest.append({"path":p,"sha256":sha256(data).hexdigest(),"indexed_lesson":p in indexed})
    report=compare(docs)
    return {"scope":"AI Markdown excluding curriculum + external concept Markdown",
            "method":{"min_words":MIN_WORDS,"shingle_width":WIDTH,"min_jaccard":MIN_JACCARD,"semantic_equivalence":False},
            "files":len(paths),"indexed_lessons":len(indexed),"catalog":counts,
            **report,"manifest":manifest}

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("--out",type=Path,required=True);a=p.parse_args()
    cat=json.loads((HERE/"catalog.json").read_text())
    result=run(ROOT,cat)
    a.out.parent.mkdir(parents=True,exist_ok=True)
    a.out.write_text(json.dumps(result,ensure_ascii=False,indent=2)+"\n")
    print("AI_OVERLAP_DIAGNOSTIC",json.dumps({k:result[k] for k in ("files","indexed_lessons","prose_blocks","exact_pairs","near_pairs")}))
    for c in result["candidates"][:12]:print(json.dumps(c,ensure_ascii=False))
if __name__=="__main__":main()
