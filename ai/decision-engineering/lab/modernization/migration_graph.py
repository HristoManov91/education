"""Limited internal portfolio graph from actual Maven resolved dependency trees."""
from collections import defaultdict
from pathlib import Path
import json

GROUP = "edu.migration"

def flatten(node):
    yield node
    for child in node.get("children", []):
        yield from flatten(child)

def inventory(paths, expected_modules):
    result = {}
    for p in paths:
        root = json.loads(Path(p).read_text())
        module = root["artifactId"]
        if root["groupId"] != GROUP or module in result:
            raise ValueError(f"unexpected/duplicate root: {module}")
        children = list(root.get("children", []))
        internal = sorted({c["artifactId"] for c in children if c["groupId"] == GROUP})
        artifacts = sorted({(x["groupId"], x["artifactId"], x["version"], x.get("scope", "")) for x in flatten(root)})
        result[module] = {"version":root["version"], "requires":internal, "artifacts":[list(a) for a in artifacts]}
    if set(result) != set(expected_modules):
        raise ValueError(f"module roster mismatch: {set(result)}")
    return result

def waves(graph, approved=()):
    """Edges consumer -> prerequisite. Unknown prerequisite/cycle cannot silently disappear."""
    remaining = set(graph) - set(approved)
    done = set(approved)
    if not done <= set(graph):
        raise ValueError("unapproved graph node")
    for node, deps in graph.items():
        missing = set(deps) - set(graph)
        if missing:
            raise ValueError(f"missing prerequisite for {node}: {sorted(missing)}")
    result = []
    while remaining:
        ready = sorted(n for n in remaining if set(graph[n]) <= done)
        if not ready:
            raise ValueError(f"cycle or coordinated release required: {sorted(remaining)}")
        result.append(ready)
        done.update(ready)
        remaining.difference_update(ready)
    return result

def ready(graph, node, approved):
    if node not in graph or not set(approved) <= set(graph):
        raise ValueError("unrecognized node")
    return set(graph[node]) <= set(approved)

def assert_era(report, version, jpa, hibernate_group, hibernate, driver):
    for module, data in report.items():
        assert data["version"] == version, (module,data["version"])
        assert {x[2] for x in data["artifacts"] if x[:2] == ["jakarta.persistence","jakarta.persistence-api"]} == {jpa}, module
        # The same jakarta.persistence groupId has javax classes in version 2.2.3.
        assert not any(x[0]=="javax.persistence" for x in data["artifacts"]), data
        for g,a,v,s in data["artifacts"]:
            if g==GROUP: assert v==version, (module,g,a,v)
    resolved=report["claims-app"]["artifacts"]
    assert {tuple(x[:3]) for x in resolved if x[1]=="hibernate-core"} == {(hibernate_group,"hibernate-core",hibernate)}, resolved
    assert {x[2] for x in resolved if x[:2]==["org.postgresql","postgresql"]} == {driver}
