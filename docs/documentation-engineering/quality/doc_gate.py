"""Scoped Markdown evidence checks: local inline link paths and opted-in Java snippets."""
import argparse
from dataclasses import dataclass
import os
from pathlib import Path, PurePosixPath
import posixpath
import re
import subprocess
import textwrap
from urllib.parse import unquote

# Deliberately a subset, not a CommonMark parser. GFM anchors/HTML/reference links
# and remote HTTP availability are outside this gate.
LINK = re.compile(r'\[[^\]\n]*\]\(\s*(?:<([^>\n]+)>|([^()\s]+))(?:\s+["\x27][^"\x27]*["\x27])?\s*\)')
FENCE = re.compile(r"^ {0,3}(\x60{3,}|~{3,})(.*)$")
INLINE_CODE = re.compile(r"(\x60+).*?\1")
MARKER = re.compile(r"^\s*<!-- education-snippet:\s+([^#\r\n]+)#([A-Za-z0-9_.-]+)\s*-->\s*$")
SCHEME = re.compile(r"^[A-Za-z][A-Za-z0-9+.-]*:")

@dataclass(frozen=True)
class Issue:
    kind: str
    document: str
    subject: str
    message: str

    def identity(self):
        return self.kind, self.document, self.subject

def tracked_paths(root):
    data = subprocess.check_output(["git", "-C", str(root), "ls-files", "-z"])
    return {os.fsdecode(path) for path in data.split(b"\0") if path}

def relative_target(document, target):
    return posixpath.normpath(posixpath.join(posixpath.dirname(document), target))

def contained(root, path):
    return (root / path).resolve().is_relative_to(root)

def directories(paths):
    return {str(parent) for path in paths for parent in PurePosixPath(path).parents}

def link_issues(root, paths, dirs, document, line):
    for match in LINK.finditer(INLINE_CODE.sub("", line)):
        target = match.group(1) or match.group(2)
        if SCHEME.match(target) or target.startswith(("#", "/")):
            continue
        local = unquote(target.split("#", 1)[0].split("?", 1)[0])
        if not local:
            continue
        resolved = relative_target(document, local)
        if (resolved not in paths and resolved not in dirs
                or not contained(root, resolved)
                or not (root / resolved).exists()):
            yield Issue("link", document, resolved, f"missing or out-of-repository target: {target}")

def closing_fence(lines, start, opening):
    token = opening.group(1)
    pattern = re.compile(r"^ {0,3}" + re.escape(token[0]) + "{" + str(len(token)) + r",}\s*$")
    for index in range(start + 1, len(lines)):
        if pattern.fullmatch(lines[index]):
            return index
    return None

def normalize(lines):
    return textwrap.dedent("\n".join(line.rstrip() for line in lines)).strip("\n")

def tagged_source(root, paths, document, target, tag):
    if SCHEME.match(target) or target.startswith("/"):
        raise ValueError("snippet source must be a relative repository file")
    path = relative_target(document, target)
    if path not in paths or not contained(root, path) or not (root / path).is_file():
        raise ValueError("snippet source is missing, untracked or outside repository")
    lines = (root / path).read_text(encoding="utf-8").splitlines()
    starts = [i for i, line in enumerate(lines) if line.strip() == f"// tag::{tag}[]"]
    ends = [i for i, line in enumerate(lines) if line.strip() == f"// end::{tag}[]"]
    if len(starts) != 1 or len(ends) != 1 or starts[0] >= ends[0]:
        raise ValueError("expected exactly one ordered start/end tag pair")
    body = lines[starts[0]+1:ends[0]]
    if any(line.strip().startswith(("// tag::", "// end::")) for line in body):
        raise ValueError("nested tags are not supported")
    if not normalize(body):
        raise ValueError("empty snippet region")
    return normalize(body)

def scan(root, paths=None):
    root = Path(root).resolve()
    paths = tracked_paths(root) if paths is None else set(paths)
    dirs = directories(paths)
    issues, snippet_count = [], 0
    for document in sorted(p for p in paths if p.lower().endswith(".md")):
        if not contained(root, document) or not (root / document).is_file():
            issues.append(Issue("document", document, document, "cannot read tracked document safely"))
            continue
        lines = (root / document).read_text(encoding="utf-8").splitlines()
        index = 0
        while index < len(lines):
            line = lines[index]
            marker = MARKER.fullmatch(line)
            if marker or line.lstrip().startswith("<!-- education-snippet:"):
                snippet_count += 1
                subject = marker.group(1).strip() + "#" + marker.group(2) if marker else str(index + 1)
                def problem(message):
                    issues.append(Issue("snippet", document, subject, message))
                if not marker:
                    problem("malformed snippet marker")
                    index += 1
                    continue
                start = index + 1
                while start < len(lines) and not lines[start].strip():
                    start += 1
                opening = FENCE.fullmatch(lines[start]) if start < len(lines) else None
                if not opening or opening.group(2).strip() != "java":
                    problem("marker must be followed by a fenced java block")
                    index += 1
                    continue
                end = closing_fence(lines, start, opening)
                if end is None:
                    problem("snippet fence is not closed")
                    break
                try:
                    expected = tagged_source(root, paths, document, marker.group(1).strip(), marker.group(2))
                    if normalize(lines[start + 1:end]) != expected:
                        problem("snippet differs from tagged Java source")
                except ValueError as exc:
                    problem(str(exc))
                index = end + 1
                continue
            opening = FENCE.fullmatch(line)
            if opening:
                end = closing_fence(lines, index, opening)
                index = len(lines) if end is None else end + 1
                continue
            issues.extend(link_issues(root, paths, dirs, document, line))
            index += 1
    return issues, snippet_count

def regressions(issues, baseline):
    # Existing missing links are debt, never a new blanket exemption.
    # All snippet issues fail (even if previously present).
    old_links = {issue.identity() for issue in baseline if issue.kind == "link"}
    return [issue for issue in issues if issue.kind != "link" or issue.identity() not in old_links]

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path.cwd())
    parser.add_argument("--baseline", type=Path, help="separate Git worktree of reviewed baseline")
    parser.add_argument("--require-snippet", action="store_true")
    args = parser.parse_args()
    issues, snippets = scan(args.root)
    baseline, _ = scan(args.baseline) if args.baseline else ([], 0)
    failures = regressions(issues, baseline)
    for issue in failures:
        print(f"{issue.kind}: {issue.document}: {issue.subject}: {issue.message}")
    print(f"Checked tracked Markdown: {snippets} opted-in snippets, "
          f"{len(issues) - len(failures)} existing link issues, {len(failures)} failures")
    if args.require_snippet and snippets == 0:
        print("No snippet markers were found")
        return 1
    return int(bool(failures))

if __name__ == "__main__":
    raise SystemExit(main())
