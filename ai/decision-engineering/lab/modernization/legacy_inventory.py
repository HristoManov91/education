"""Conservative scanner for the small free-format fixture, not a full COBOL/JCL parser."""
from pathlib import Path
import re

PROGRAM = re.compile(r"^\s*program-id\.\s*([A-Z0-9_-]+)\.", re.I)
CALL = re.compile(r'^\s*call\s+("[^"]+"|\'[^\']+\'|[A-Z0-9_-]+)',re.I)
COPY = re.compile(r'^\s*copy\s+("[^"]+"|\'[^\']+\'|[A-Z0-9_.-]+)',re.I)
EXEC = re.compile(r"^//[A-Z0-9 ]+\s+EXEC\s+PGM=([A-Z0-9_-]+)",re.I)

def inventory(root):
    root=Path(root)
    files=sorted(p for p in root.iterdir() if p.suffix.lower() in {".cob",".cpy",".jcl"})
    programs={}
    sources={}
    copybooks={}
    for p in files:
        lines=p.read_text(encoding="utf-8").splitlines()
        sources[p.name]=lines
        if p.suffix.lower()==".cob":
            matches=[m.group(1).upper() for line in lines if (m:=PROGRAM.match(line))]
            if len(matches)!=1 or matches[0] in programs:
                raise ValueError(f"unknown or duplicate program identity: {p.name}")
            programs[matches[0]]=p.name
        if p.suffix.lower()==".cpy":
            key=p.name.upper()
            if key in copybooks: raise ValueError("duplicate copybook")
            copybooks[key]=p.name
    edges=[];unknown=[]
    for name,lines in sources.items():
        for number,line in enumerate(lines,1):
            # Deliberately only one recognized statement at the beginning of a line.
            # Comments/continuations, preprocessors and arbitrary fixed-format sources
            # require a real parser and separate evidence.
            match=CALL.match(line)
            if match:
                value=match.group(1)
                if value.startswith(("'",'"')):
                    target=programs.get(value[1:-1].upper())
                    kind="CALL"
                else:
                    unknown.append({"source":name,"line":number,"kind":"dynamic-call","symbol":value})
                    continue
            elif (match:=COPY.match(line)):
                value=match.group(1);target=copybooks.get(value.strip("\"'").upper());kind="COPY"
            elif (match:=EXEC.match(line)):
                value=match.group(1);target=programs.get(value.upper());kind="EXEC"
            else:
                continue
            row={"source":name,"line":number,"kind":kind,"symbol":value}
            if target is None:unknown.append({**row,"reason":"missing-target"})
            else:edges.append({**row,"target":target})
    return {"scope":"limited free-format literal CALL/COPY and direct JCL EXEC PGM","files":sorted(sources),
            "programs":programs,"edges":edges,"unknown":unknown}
