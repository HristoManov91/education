"""Explicit subset of uncompressed draw.io XML. Compare topology, not coordinates."""
import xml.etree.ElementTree as ET
from evidence import token

def edges_from_drawio(xml):
    # This lab accepts local, reviewed XML only. Reject DTD/entity declarations.
    if "<!DOCTYPE" in xml.upper() or "<!ENTITY" in xml.upper():
        raise ValueError("DTD not supported")
    document = ET.fromstring(xml)
    diagrams = document.findall("diagram")
    if document.tag != "mxfile" or len(diagrams) != 1:
        raise ValueError("expected single diagram")
    graph = diagrams[0].find("mxGraphModel/root")
    if graph is None:
        raise ValueError("uncompressed mxGraphModel required")
    nodes, edges, ids = set(), [], set()
    for cell in graph:
        if cell.tag != "mxCell":
            raise ValueError("unsupported cell type")
        sid = token(cell.attrib["id"])
        if sid in ids:
            raise ValueError("duplicate cell")
        ids.add(sid)
        if cell.get("vertex") == "1":
            nodes.add(sid)
        elif cell.get("edge") == "1":
            edges.append((token(cell.attrib["source"]), token(cell.attrib["target"])))
        elif sid not in {"0", "1"}:
            raise ValueError("unsupported non-vertex cell")
    if any(src not in nodes or dst not in nodes for src, dst in edges):
        raise ValueError("dangling edge")
    if len(edges) != len(set(edges)):
        raise ValueError("duplicate edge")
    return set(edges)

def topology_diff(actual, expected):
    return {"missing": sorted(expected - actual), "unexpected": sorted(actual - expected)}
