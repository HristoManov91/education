"""Narrow, educational Git file-touch and demonstrated-knowledge measures."""
import subprocess

def git(repo,*args):
    return subprocess.check_output(["git","-C",str(repo),*args],stderr=subprocess.PIPE)

def churn(repo,head,days=14):
    if len(head)!=40 or git(repo,"rev-parse","--verify",head+"^{commit}").decode().strip()!=head:
        raise ValueError("exact commit required")
    if days<=0: raise ValueError("positive window required")
    history=[line.split() for line in git(repo,"rev-list","--reverse","--topo-order","--parents",head).decode().splitlines()]
    # Topology is a prerequisite: sibling commits in a DAG have no single
    # chronological order. Reject merges before interpreting any timestamps.
    if any(len(entry)>2 for entry in history):
        raise ValueError("nonlinear history")
    last={}; events=[]; previous_time=None
    for sha,*parents in history:
        ts=int(git(repo,"show","-s","--format=%ct",sha))
        if previous_time is not None and ts<previous_time: raise ValueError("time-reversed history")
        previous_time=ts
        paths=git(repo,"diff-tree","--root","--no-commit-id","-r","--no-renames","--name-only","-z",sha).decode().split("\0")
        for path in sorted(set(p for p in paths if p)):
            recent=path in last and ts-last[path]<=days*86400
            events.append({"commit":sha,"path":path,"timestamp":ts,"recent":recent})
            last[path]=ts
    if not events: raise ValueError("empty history")
    n=sum(e["recent"] for e in events)
    return {"head":head,"window_days":days,"recent":n,"total":len(events),"rate":n/len(events),"events":events}

CAPABILITIES=frozenset({"explain","change_test","diagnose","recover"})
def knowledge(components,people):
    if not components or len(set(components))!=len(components): raise ValueError("invalid component roster")
    if not people: raise ValueError("empty people roster")
    counts={}
    for person,skills in people.items():
        if not person or set(skills)-set(components): raise ValueError("unknown person/component")
        if any(set(caps)-CAPABILITIES for caps in skills.values()): raise ValueError("unknown capability")
    for component in components:
        counts[component]=sum(set(skills.get(component,[]))==CAPABILITIES for skills in people.values())
    return {"coverage":counts,"minimum":min(counts.values()),"uncovered":[c for c in components if counts[c]==0]}
