"""Independent, inert-only package admission. No installation, subprocess, decoding or network.

The reviewed manifest, scanner receipt and approval must come from the trusted
host. This fixture does not authenticate those inputs or isolate hostile writers.
"""
from __future__ import annotations

import hashlib
import json
import os
import re
import stat
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Any

MAX_FILES = 32
MAX_FILE = 16_384
MAX_TOTAL = 65_536
MAX_DEPTH = 6
MAX_RECEIPT = 32_768
HEX = re.compile(r"[0-9a-f]{64}")
COMPONENT = re.compile(r"[A-Za-z0-9_.-]{1,80}")
IDENTITY = re.compile(r"[A-Za-z0-9][A-Za-z0-9_.-]{0,79}")
ALLOWED_SUFFIXES = {".md", ".txt", ".json"}
CAPABILITIES = frozenset({"read-public", "read-internal", "record-internal"})


class Denied(ValueError):
    """Fixed reason code; never includes untrusted content."""


def need(condition: bool, code: str) -> None:
    if not condition:
        raise Denied(code)


def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def canonical(value: Any) -> bytes:
    return json.dumps(value, sort_keys=True, ensure_ascii=True,
                      separators=(",", ":"), allow_nan=False).encode("ascii")


def pairs(items):
    result = {}
    for key, value in items:
        need(key not in result, "DUPLICATE_KEY")
        result[key] = value
    return result


def parse(raw: bytes, limit: int) -> Any:
    need(type(raw) is bytes and 0 < len(raw) <= limit, "DOCUMENT_SIZE")
    try:
        # Fixed format, reject duplicate keys and nonfinite numeric tokens.
        def invalid_constant(_):
            raise Denied("INVALID_JSON")
        return json.loads(raw.decode("utf-8"), object_pairs_hook=pairs,
                          parse_constant=invalid_constant)
    except Denied:
        raise
    except (ValueError, UnicodeError, RecursionError, OverflowError):
        raise Denied("INVALID_JSON") from None


def fields(obj, required: set[str]) -> None:
    need(type(obj) is dict and set(obj) == required, "SCHEMA")


def ident(value) -> bool:
    return type(value) is str and IDENTITY.fullmatch(value) is not None


def digest_value(value) -> bool:
    return type(value) is str and HEX.fullmatch(value) is not None


def path_ok(value) -> bool:
    return (type(value) is str and 0 < len(value) <= 480
            and 1 <= len(value.split("/")) <= MAX_DEPTH
            and all(part not in {".", ".."} and COMPONENT.fullmatch(part)
                    for part in value.split("/")))


@dataclass(frozen=True)
class FileFact:
    path: str
    size: int
    mode: int
    digest: str


@dataclass(frozen=True)
class Snapshot:
    files: tuple[FileFact, ...]
    fingerprint: str
    signals: tuple[tuple[str, str], ...]


def inventory(root: Path) -> Snapshot:
    """Observe every directory entry including dotfiles; bounded static fixture only."""
    root = Path(root)
    need(root.exists() and not root.is_symlink() and root.is_dir(), "ROOT")
    facts, signals = [], []
    total = 0
    seen_dirs = 0
    entries_seen = 0

    def walk(directory: Path, prefix: str = ""):
        nonlocal total, seen_dirs, entries_seen
        # Bound enumeration before sorting/materializing a potentially large directory.
        children = []
        with os.scandir(directory) as entries:
            for entry in entries:
                entries_seen += 1
                need(entries_seen <= MAX_FILES * 2, "BOUNDS")
                children.append(Path(entry.path))
        need(bool(children) or directory == root, "EMPTY_DIRECTORY")
        for child in sorted(children, key=lambda p: p.name):
            rel = prefix + child.name
            need(path_ok(rel), "PATH")
            mode = child.lstat().st_mode
            need(not stat.S_ISLNK(mode), "SYMLINK")
            if stat.S_ISDIR(mode):
                seen_dirs += 1
                need(seen_dirs <= MAX_FILES and len(rel.split("/")) < MAX_DEPTH, "BOUNDS")
                walk(child, rel + "/")
                continue
            need(stat.S_ISREG(mode), "SPECIAL_FILE")
            need(child.lstat().st_nlink == 1, "HARDLINK")
            need(len(facts) < MAX_FILES, "BOUNDS")
            need(not mode & 0o7111 and child.suffix.lower() in ALLOWED_SUFFIXES, "EXECUTABLE_OR_OPAQUE")
            need(child.lstat().st_size <= MAX_FILE, "BOUNDS")
            with child.open("rb") as stream:
                raw = stream.read(MAX_FILE + 1)
            need(len(raw) <= MAX_FILE, "BOUNDS")
            total += len(raw)
            need(total <= MAX_TOTAL, "BOUNDS")
            try:
                text = raw.decode("utf-8", errors="strict")
            except UnicodeError:
                raise Denied("OPAQUE_CONTENT") from None
            need(not any(ord(char) < 32 and char not in "\t\r\n" for char in text)
                 and "\x7f" not in text, "OPAQUE_CONTENT")
            need(not text.startswith(("#!", "MZ", "PK\x03\x04")), "EXECUTABLE_OR_OPAQUE")
            if child.suffix.lower() == ".json":
                # Only a tiny fixed non-executable config surface. No commands, URLs,
                # dependencies, environment, downloads or unknown config fields.
                obj = parse(raw, MAX_FILE)
                fields(obj, {"title", "format"})
                need(ident(obj["title"]) and obj["format"] == "text", "CONFIG")
            if "<!--" in text:
                signals.append((rel, "HIDDEN_COMMENT_REVIEW"))
            if "https://" in text or "http://" in text:
                signals.append((rel, "EXTERNAL_REFERENCE_REVIEW"))
            if re.search(r"\b(?:encoded|base64)\b", text, re.IGNORECASE):
                signals.append((rel, "ENCODING_MENTION_REVIEW"))
            facts.append(FileFact(rel, len(raw), stat.S_IMODE(mode), sha(raw)))

    try:
        walk(root)
    except Denied:
        raise
    except OSError:
        raise Denied("FILESYSTEM_ERROR") from None
    facts.sort(key=lambda f: f.path)
    need(any(f.path == "SKILL.md" for f in facts), "MISSING_SKILL")
    records = [{"path": f.path, "size": f.size, "mode": f.mode, "sha256": f.digest}
               for f in facts]
    return Snapshot(tuple(facts), sha(canonical(records)), tuple(sorted(signals)))


def reviewed_manifest(origin: str, version: str, snapshot: Snapshot) -> bytes:
    """Explicit trusted review fixture helper; never called automatically at admission."""
    need(ident(origin) and ident(version), "IDENTITY")
    return canonical({"schema": 1, "origin": origin, "version": version,
                      "files": [{"path": f.path, "size": f.size, "mode": f.mode,
                                 "sha256": f.digest} for f in snapshot.files]})


def check_manifest(raw: bytes, origin: str, version: str, observed: Snapshot) -> str:
    m = parse(raw, MAX_RECEIPT)
    fields(m, {"schema", "origin", "version", "files"})
    need(type(m["schema"]) is int and m["schema"] == 1, "SCHEMA")
    need(ident(origin) and ident(version) and m["origin"] == origin
         and m["version"] == version, "IDENTITY")
    need(type(m["files"]) is list and 0 < len(m["files"]) <= MAX_FILES, "ROSTER")
    approved = {}
    for file in m["files"]:
        fields(file, {"path", "size", "mode", "sha256"})
        path = file["path"]
        need(path_ok(path) and path not in approved and type(file["size"]) is int
             and 0 <= file["size"] <= MAX_FILE and type(file["mode"]) is int
             and 0 <= file["mode"] <= 0o777 and digest_value(file["sha256"]), "ROSTER")
        approved[path] = FileFact(path, file["size"], file["mode"], file["sha256"])
    need(tuple(sorted(approved.values(), key=lambda f: f.path)) == observed.files, "PACKAGE_DRIFT")
    # Identity of the reviewed package includes origin/version, not name or bytes alone.
    return sha(canonical({"origin": origin, "version": version,
                          "files": observed.fingerprint}))


@dataclass(frozen=True)
class ScanPolicy:
    scanner: str
    scanner_version: str
    policy_revision: str
    maximum_age: timedelta = timedelta(days=7)


def utc(value: str) -> datetime:
    need(type(value) is str and re.fullmatch(r"\d{4}-\d\d-\d\dT\d\d:\d\d:\d\dZ", value),
         "SCAN_TIME")
    try:
        return datetime.strptime(value, "%Y-%m-%dT%H:%M:%SZ").replace(tzinfo=timezone.utc)
    except ValueError:
        raise Denied("SCAN_TIME") from None


def verify_scan(raw: bytes, fingerprint: str, snapshot: Snapshot,
                policy: ScanPolicy, now: datetime) -> str:
    r = parse(raw, MAX_RECEIPT)
    fields(r, {"schema", "fingerprint", "scanner", "scanner_version", "policy",
               "scanned_at", "status", "coverage", "findings"})
    need(type(r["schema"]) is int and r["schema"] == 1, "SCAN_SCHEMA")
    need(r["fingerprint"] == fingerprint and r["scanner"] == policy.scanner
         and r["scanner_version"] == policy.scanner_version
         and r["policy"] == policy.policy_revision, "SCAN_BINDING")
    need(r["status"] == "COMPLETE", "SCAN_INCOMPLETE")
    when = utc(r["scanned_at"])
    need(now.tzinfo is not None and timedelta(0) <= now - when <= policy.maximum_age, "SCAN_TIME")
    coverage = r["coverage"]
    need(type(coverage) is list and len(coverage) <= MAX_FILES, "SCAN_COVERAGE")
    covered = {}
    for item in coverage:
        fields(item, {"path", "sha256"})
        need(path_ok(item["path"]) and item["path"] not in covered
             and digest_value(item["sha256"]), "SCAN_COVERAGE")
        covered[item["path"]] = item["sha256"]
    need(covered == {f.path: f.digest for f in snapshot.files}, "SCAN_COVERAGE")
    findings = r["findings"]
    need(type(findings) is list and len(findings) <= 128, "SCAN_FINDINGS")
    for item in findings:
        fields(item, {"path", "severity", "code"})
        need(type(item["path"]) is str and item["path"] in covered and ident(item["code"])
             and type(item["severity"]) is str
             and item["severity"] in {"INFO", "LOW", "MEDIUM", "HIGH", "CRITICAL"}, "SCAN_FINDINGS")
        # Narrow conservative policy: any noninformational finding requires review.
        need(item["severity"] == "INFO", "SCAN_BLOCKING")
    return sha(raw)


@dataclass(frozen=True)
class Approval:
    origin: str
    version: str
    fingerprint: str
    scan_digest: str
    policy_revision: str
    capabilities: frozenset[str]
    reviewer: str
    expires: datetime
    reviewed_signals: tuple[tuple[str, str], ...]


@dataclass(frozen=True)
class Receipt:
    origin: str
    version: str
    fingerprint: str
    capability: str


class Registry:
    """Serial trusted-host fixture. No scripts, downloads, launch, or automatic reapproval."""
    def __init__(self, policy: ScanPolicy):
        self.policy = policy
        self._approved: dict[tuple[str, str], Approval] = {}

    def approve(self, approval: Approval) -> None:
        need(ident(approval.origin) and ident(approval.version)
             and digest_value(approval.fingerprint) and digest_value(approval.scan_digest)
             and ident(approval.reviewer) and approval.policy_revision == self.policy.policy_revision
             and type(approval.capabilities) is frozenset and approval.capabilities
             and approval.capabilities <= CAPABILITIES and approval.expires.tzinfo is not None,
             "APPROVAL")
        # Explicit trusted review replaces only that exact origin/version.
        self._approved[(approval.origin, approval.version)] = approval

    def revoke(self, origin: str, version: str) -> None:
        self._approved.pop((origin, version), None)

    def activate(self, root: Path, origin: str, version: str, capability: str,
                 manifest: bytes, scan: bytes, now: datetime) -> Receipt:
        a = self._approved.get((origin, version))
        need(a is not None, "NOT_APPROVED")
        need(now.tzinfo is not None and now < a.expires, "APPROVAL_EXPIRED")
        need(capability in a.capabilities, "SCOPE")
        observed = inventory(root)
        fp = check_manifest(manifest, origin, version, observed)
        need(fp == a.fingerprint, "APPROVAL_DRIFT")
        need(observed.signals == a.reviewed_signals, "SIGNAL_REVIEW")
        # Recheck freshness/coverage even for a byte-for-byte identical report.
        scan_digest = verify_scan(scan, fp, observed, self.policy, now)
        need(scan_digest == a.scan_digest and a.policy_revision == self.policy.policy_revision,
             "APPROVAL_DRIFT")
        return Receipt(origin, version, fp, capability)
