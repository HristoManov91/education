"""Check named Maven test evidence. Does not authenticate XML or prove assertion quality."""
import argparse
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET


class EvidenceError(ValueError):
    pass


def require(condition, message):
    if not condition:
        raise EvidenceError(message)


def validate_manifest(manifest):
    require(isinstance(manifest, dict) and set(manifest) == {"version", "suites"}
            and type(manifest["version"]) is int and manifest["version"] == 1,
            "Unsupported manifest schema")
    suites = manifest["suites"]
    require(isinstance(suites, list) and bool(suites), "No required suites")
    paths = set()
    for suite in suites:
        require(isinstance(suite, dict) and set(suite) == {
            "report", "class", "required", "allowAdditional"}, "Invalid suite fields")
        path, cls, methods = suite["report"], suite["class"], suite["required"]
        require(isinstance(path, str) and path and not Path(path).is_absolute()
                and ".." not in Path(path).parts and Path(path).suffix == ".xml"
                and "\\" not in path, "Invalid report path")
        require(path not in paths, f"Duplicate report path: {path}")
        paths.add(path)
        require(isinstance(cls, str) and bool(cls.strip()), "Invalid suite class")
        require(isinstance(methods, list) and bool(methods)
                and all(isinstance(m, str) and bool(m.strip()) for m in methods),
                f"{cls}: empty or invalid required test names")
        require(len(set(methods)) == len(methods), f"{cls}: duplicate required name")
        require(type(suite["allowAdditional"]) is bool, f"{cls}: invalid allowAdditional")
    return suites


def preserve_baseline(baseline, candidate):
    old = validate_manifest(baseline)
    current = {s["report"]: s for s in validate_manifest(candidate)}
    for suite in old:
        path = suite["report"]
        require(path in current, f"Removed required report: {path}")
        actual = current[path]
        require(suite["class"] == actual["class"], f"Changed required suite: {path}")
        require(set(suite["required"]) <= set(actual["required"]),
                f"Removed required test: {path}")
        require(suite["allowAdditional"] or not actual["allowAdditional"],
                f"Relaxed exact inventory: {path}")


def verify(root, manifest):
    root = Path(root).resolve(strict=True)
    total = 0
    for suite in validate_manifest(manifest):
        report = (root / suite["report"]).resolve(strict=True)
        require(report.is_relative_to(root) and report.is_file(), "Report outside root or not a file")
        cls = suite["class"]
        require(report.stat().st_size <= 32 * 1024 * 1024, f"{cls}: oversized XML")
        xml = report.read_text(encoding="utf-8")
        require("<!DOCTYPE" not in xml.upper() and "<!ENTITY" not in xml.upper(),
                f"{cls}: DTD/entity forbidden")
        tree = ET.fromstring(xml)
        require(tree.tag == "testsuite" and tree.get("name") == cls, f"{cls}: wrong suite")
        cases = tree.findall("testcase")
        require(bool(cases) and tree.get("tests") == str(len(cases)), f"{cls}: test count mismatch")
        for field in ("skipped", "failures", "errors"):
            require(tree.get(field) == "0", f"{cls}: nonzero or missing {field}")
        actual = set()
        for case in cases:
            name = case.get("name")
            require(case.get("classname") == cls and bool(name and name.strip()),
                    f"{cls}: invalid test identity")
            require(name not in actual, f"{cls}: duplicate testcase {name}")
            actual.add(name)
            # Includes rerunFailure, rerunError, flakyFailure, flakyError and any unknown status.
            require(all(child.tag in ("system-out", "system-err", "properties") for child in case),
                    f"{cls}.{name}: failed, skipped, flaky or unknown status")
        required = set(suite["required"])
        require(required <= actual, f"{cls}: missing tests {sorted(required - actual)}")
        require(suite["allowAdditional"] or required == actual,
                f"{cls}: unexpected tests {sorted(actual - required)}")
        total += len(cases)
        print(f"{cls}: {len(cases)} executed named tests")
    return total


def load(path):
    return json.loads(Path(path).read_text(encoding="utf-8"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path.cwd())
    parser.add_argument("--manifest", type=Path, required=True)
    parser.add_argument("--baseline", type=Path)
    args = parser.parse_args()
    try:
        manifest = load(args.manifest)
        if args.baseline:
            preserve_baseline(load(args.baseline), manifest)
        total = verify(args.root, manifest)
    except (EvidenceError, OSError, UnicodeError, ET.ParseError, json.JSONDecodeError) as exc:
        print(f"Test inventory rejected: {exc}", file=sys.stderr)
        return 1
    print(f"Test inventory accepted: {total} named tests")
    return 0


if __name__ == "__main__":
    sys.exit(main())
