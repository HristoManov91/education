"""Independent, intentionally narrow validator for committed Groma Java fixture maps."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess

import yaml


class ContractError(ValueError):
    pass


def git(repo, *args):
    return subprocess.check_output(["git", "-C", str(repo), *args], stderr=subprocess.PIPE)


def exact_commit(repo, revision):
    if not re.fullmatch(r"[0-9a-f]{40}", revision):
        raise ContractError("exact commit SHA required")
    if git(repo, "rev-parse", "--verify", revision + "^{commit}").decode().strip() != revision:
        raise ContractError("not exact commit")


def metadata(content):
    lines = content.splitlines()
    if not lines or lines[0].strip() != "---":
        return {}
    try:
        end = lines.index("---", 1)
        result = yaml.safe_load("\n".join(lines[1:end]))
    except (ValueError, yaml.YAMLError) as exc:
        raise ContractError("invalid YAML frontmatter") from exc
    if not isinstance(result, dict):
        raise ContractError("invalid metadata")
    return result


def read_world(documents, sources):
    """Source scope is this fixture's Maven main Java tree, not every repo file."""
    concepts = {}
    owners = {}
    descriptions = {}
    for path, content in sorted(documents.items()):
        doc = metadata(content)
        if doc.get("type") not in {"C4 Actor", "C4 System", "C4 Container", "C4 Component"}:
            continue
        g = doc.get("groma")
        if not isinstance(g, dict) or not isinstance(g.get("id"), str) or not g["id"]:
            raise ContractError("missing ID: " + path)
        ident = g["id"]
        if ident in concepts:
            raise ContractError("duplicate ID: " + ident)
        concepts[ident] = (doc["type"], g.get("parent"))
        descriptions[ident] = doc.get("description")
        for code in g.get("code", []):
            if code.get("scanner") != "java":
                continue
            source = code.get("file")
            if source not in sources:
                raise ContractError("unknown or stale Java source: " + str(source))
            # Multiple symbols within a single source owner are valid.
            if source in owners and owners[source] != ident:
                raise ContractError("duplicate source owner: " + source)
            owners[source] = ident
    for ident, (kind, parent) in concepts.items():
        required = {"C4 Container": {"C4 System"}, "C4 Component": {"C4 Container", "C4 System"}}
        if kind in required:
            if parent not in concepts or concepts[parent][0] not in required[kind]:
                raise ContractError("unresolved or invalid parent: " + ident)
        elif parent is not None:
            raise ContractError("unexpected parent: " + ident)
    missing = set(sources) - owners.keys()
    if missing:
        raise ContractError("unmapped source: " + ", ".join(sorted(missing)))
    if not sources or not concepts:
        raise ContractError("empty fixture evidence")
    return {"owners": owners, "descriptions": descriptions, "concepts": concepts}


def snapshot(repo, revision):
    exact_commit(repo, revision)
    paths = git(repo, "ls-tree", "-r", "--name-only", "-z", revision).decode().split("\0")
    src_paths = [p for p in paths if p.startswith("src/main/java/") and p.endswith(".java")]
    docs = {p: git(repo, "show", revision + ":" + p).decode()
            for p in paths if p.startswith("groma/") and p.endswith(".md")}
    source_hash = {p: hashlib.sha256(git(repo, "show", revision + ":" + p)).hexdigest() for p in src_paths}
    world = read_world(docs, source_hash)
    world["source_hashes"] = source_hash
    return world


def compare(repo, base, head):
    exact_commit(repo, base)
    exact_commit(repo, head)
    if base == head or subprocess.run(["git", "-C", str(repo), "merge-base", "--is-ancestor", base, head],
                                     capture_output=True).returncode:
        raise ContractError("distinct ancestor base required")
    before, after = snapshot(repo, base), snapshot(repo, head)
    b, a = before["source_hashes"], after["source_hashes"]
    added = sorted(a.keys() - b.keys())
    removed = sorted(b.keys() - a.keys())
    changed = sorted(p for p in a.keys() & b.keys() if a[p] != b[p])
    remapped = sorted(p for p in a.keys() & b.keys() if before["owners"][p] != after["owners"][p])
    affected = sorted({w["owners"][p] for w in (before, after)
                       for p in added + removed + changed + remapped if p in w["owners"]})
    return {"base": base, "head": head, "added_sources": added, "removed_sources": removed,
            "changed_sources": changed, "remapped_sources": remapped, "affected_components": affected,
            "added_components": sorted(after["concepts"].keys() - before["concepts"].keys()),
            "removed_components": sorted(before["concepts"].keys() - after["concepts"].keys()),
            "before_owners": before["owners"], "after_owners": after["owners"]}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("repo", type=Path)
    parser.add_argument("base")
    parser.add_argument("head")
    args = parser.parse_args()
    print(json.dumps(compare(args.repo, args.base, args.head), indent=2, sort_keys=True))
