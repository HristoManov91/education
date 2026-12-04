#!/usr/bin/env python3
"""Check resolved Spring AI artifacts, not just declared POM properties."""
import pathlib
import re
import sys

file, version, required = sys.argv[1:]
content = pathlib.Path(file).read_text(encoding="utf-8")
found = {}
for line in content.splitlines():
    match = re.search(r"org\.springframework\.ai:([^:\s]+):[^:\s]+:([^\s]+)", line)
    if not match:
        continue
    artifact, rest = match.groups()
    # Maven dependency:list prints type:version:scope or type:classifier:version:scope.
    parts = rest.split(":")
    if len(parts) < 2:
        raise SystemExit(f"Unexpected dependency format: {line}")
    resolved = parts[-2]
    found.setdefault(artifact, set()).add(resolved)
if not found or required not in found:
    raise SystemExit(f"Missing resolved Spring AI artifact {required}: {file}")
wrong = {name: sorted(versions) for name, versions in found.items() if versions != {version}}
if wrong:
    raise SystemExit(f"Unexpected Spring AI versions: {wrong}; expected {version}")
print(f"{file}: {len(found)} Spring AI artifacts resolved at {version}")
