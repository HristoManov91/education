"""Synthetic normalized evidence gate. Not an OTLP parser or production security boundary."""
import json
import re
import sys
from pathlib import Path

TOKEN = re.compile(r"[A-Za-z0-9_.-]+\Z")

def token(s):
    if not isinstance(s, str) or not TOKEN.fullmatch(s):
        raise ValueError("invalid identifier")
    return s

def instability(incoming, outgoing):
    if incoming < 0 or outgoing < 0:
        raise ValueError("negative count")
    return outgoing / (incoming + outgoing) if incoming + outgoing else None

def assess(bundle, policy):
    blockers = []
    head = token(bundle["head"])
    if head != token(policy["head"]):
        blockers.append("stale-head")
    spans = bundle["spans"]
    by_id = {}
    for span in spans:
        sid = token(span["id"])
        token(span["module"])
        token(span["trace"])
        token(span["operation"])
        if sid in by_id:
            raise ValueError("duplicate span")
        by_id[sid] = span
    roots = [s for s in spans if s["parent"] is None]
    if len(roots) != 1 or len({s["trace"] for s in spans}) != 1:
        raise ValueError("expected exactly one trace and root")
    edges = set()
    tree = {sid: [] for sid in by_id}
    for sid, span in by_id.items():
        seen = {sid}
        cursor = span
        while cursor["parent"] is not None:
            parent = cursor["parent"]
            if parent not in by_id:
                raise ValueError("orphan span")
            if parent in seen:
                raise ValueError("cycle")
            seen.add(parent)
            cursor = by_id[parent]
        parent = span["parent"]
        if parent is not None:
            tree[parent].append(sid)
            edge = (by_id[parent]["module"], span["module"])
            if edge[0] != edge[1]:
                edges.add(edge)
    allowed = {tuple(e) for e in policy["allowed_edges"]}
    required = {tuple(e) for e in policy["required_edges"]}
    for edge in sorted(edges - allowed):
        blockers.append("forbidden-edge:" + "->".join(edge))
    for edge in sorted(required - edges):
        blockers.append("missing-edge:" + "->".join(edge))
    queries = sum(s["operation"] == "sql" for s in spans)
    if queries > policy["query_budget"]:
        blockers.append("query-budget")
    passed = {token(t["name"]) for t in bundle["tests"] if t["status"] == "passed" and t["head"] == head}
    for requirement, tests in sorted(policy["requirements"].items()):
        if not tests or not set(tests) <= passed:
            blockers.append("missing-acceptance:" + token(requirement))
    for name in sorted(set(bundle["changed_paths"]) & set(policy["protected_paths"])):
        blockers.append("protected-change:" + name)
    for name in sorted(bundle["deleted_tests"]):
        blockers.append("deleted-test:" + token(name))
    diagram = ["@startuml", "' Call tree; sibling order is stable ID, not time"]
    for module in sorted({s["module"] for s in spans}):
        diagram.append(f'participant "{module}" as M{len(diagram)}')
    aliases = {m: f"M{i+2}" for i, m in enumerate(sorted({s["module"] for s in spans}))}
    def visit(sid):
        for child in sorted(tree[sid]):
            src, dst = by_id[sid], by_id[child]
            diagram.append(f'{aliases[src["module"]]} -> {aliases[dst["module"]]}: {dst["operation"]}')
            visit(child)
    visit(roots[0]["id"])
    diagram.append("@enduml")
    return {"head": head, "blockers": blockers, "observed_edges": sorted(edges),
            "queries": queries, "diagram": "\n".join(diagram) + "\n"}

def main():
    if len(sys.argv) != 3:
        raise SystemExit("usage: evidence.py bundle.json policy.json")
    try:
        report = assess(*(json.loads(Path(p).read_text()) for p in sys.argv[1:]))
    except (ValueError, KeyError, TypeError) as e:
        print(json.dumps({"blockers": ["invalid-evidence"], "detail": str(e)}))
        return 2
    print(json.dumps(report, indent=2, sort_keys=True))
    return int(bool(report["blockers"]))

if __name__ == "__main__":
    sys.exit(main())
