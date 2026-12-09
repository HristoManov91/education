"""Narrow reviewed skill-md catalog fixture, not a general RFC or KungFu client."""
from dataclasses import dataclass, fields
from pathlib import Path
import hashlib
import json
import re
from urllib.parse import urljoin, urlsplit
from urllib.request import build_opener, ProxyHandler, HTTPRedirectHandler
from urllib.error import URLError
import yaml

SCHEMA = "https://schemas.agentskills.io/discovery/0.2.0/schema.json"
INDEX = "/.well-known/agent-skills/index.json"
MAX_BYTES = 65536
NAME = re.compile(r"(?!.*--)[a-z0-9](?:[a-z0-9-]{0,62}[a-z0-9])?\Z")
DIGEST = re.compile(r"sha256:[0-9a-f]{64}\Z")


class Rejected(ValueError):
    pass


def require(ok, message):
    if not ok:
        raise Rejected(message)


def digest(data):
    return "sha256:" + hashlib.sha256(data).hexdigest()


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "duplicate JSON member")
        result[key] = value
    return result


def decode_json(data):
    try:
        return json.loads(data, object_pairs_hook=unique_object)
    except (ValueError, UnicodeError) as exc:
        raise Rejected("invalid JSON") from None


def contained_file(root, relative):
    require(isinstance(relative, str) and relative and not relative.startswith("/"),
            "relative fixture path required")
    parts = relative.split("/")
    require(all(p not in ("", ".", "..") and re.fullmatch(r"[A-Za-z0-9._-]+", p)
                for p in parts), "invalid fixture path")
    path = root
    for part in parts:
        path = path / part
        require(not path.is_symlink(), "symlink forbidden in fixture")
    require(path.is_file() and path.resolve().is_relative_to(root), "missing or outside fixture file")
    return path


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


class Source:
    """Trusted configuration selects a filesystem root OR exact loopback origin."""
    def __init__(self, *, root=None, origin=None):
        require((root is None) != (origin is None), "exactly one source required")
        self.root = Path(root).resolve(strict=True) if root is not None else None
        self.origin = origin
        if origin is not None:
            u = urlsplit(origin)
            require(u.scheme == "http" and u.hostname == "127.0.0.1"
                    and u.port is not None and u.path == "" and not u.query and not u.fragment
                    and u.username is None and u.password is None
                    and origin == f"http://127.0.0.1:{u.port}", "fixed loopback origin required")
        else:
            require(self.root.is_dir(), "catalog root missing")
        self.identity = origin if origin is not None else self.root.as_uri()
        self.requests = []
        self.bytes_read = 0
        self.http = build_opener(ProxyHandler({}), NoRedirect())

    def resolve(self, reference):
        require(isinstance(reference, str) and reference, "artifact reference required")
        # Narrow subset: relative/root-relative paths only; no encoded components,
        # traversal, authority, query, fragment, or cross-origin redirect.
        require(not reference.startswith("//") and not any(c in reference for c in ("\\", "%", "?", "#", ":"))
                and all(part not in ("", ".", "..") and re.fullmatch(r"[A-Za-z0-9._-]+", part)
                        for part in reference.lstrip("/").split("/")), "unapproved artifact path")
        path = urljoin(INDEX, reference)
        require(path.startswith("/.well-known/agent-skills/"), "artifact outside fixture catalog")
        return path

    def read(self, path):
        require(self.resolve(path) == path, "noncanonical fixture path")
        try:
            if self.root is not None:
                with contained_file(self.root, path[1:]).open("rb") as stream:
                    data = stream.read(MAX_BYTES + 1)
            else:
                with self.http.open(self.origin + path, timeout=3) as response:
                    require(response.status == 200 and response.geturl() == self.origin + path,
                            "unexpected HTTP response")
                    data = response.read(MAX_BYTES + 1)
        except (OSError, URLError):
            raise Rejected("catalog read denied or unavailable") from None
        require(len(data) <= MAX_BYTES, "fixture read limit")
        self.requests.append(path)
        self.bytes_read += len(data)
        return data


@dataclass(frozen=True)
class Entry:
    name: str
    description: str
    kind: str
    path: str
    digest: str


@dataclass(frozen=True)
class Approval:
    source: str
    entry: Entry


class UniqueLoader(yaml.SafeLoader):
    pass


def unique_mapping(loader, node):
    pairs = loader.construct_pairs(node)
    return unique_object(pairs)


UniqueLoader.add_constructor("tag:yaml.org,2002:map", unique_mapping)


def validate_skill(data, entry):
    try:
        text = data.decode("utf-8")
        parts = text.splitlines(keepends=True)
        require(bool(parts) and parts[0].strip() == "---", "frontmatter required")
        end = next((i for i in range(1, len(parts)) if parts[i].strip() == "---"), None)
        require(end is not None and end < 100, "frontmatter boundary")
        # Fixed teaching metadata subset, not general Agent Skills YAML conformance.
        header = yaml.load("".join(parts[1:end]), Loader=UniqueLoader)
        require(isinstance(header, dict) and header.get("name") == entry.name
                and header.get("description") == entry.description,
                "catalog/frontmatter mismatch")
        require(bool("".join(parts[end+1:]).strip()), "empty skill body")
        return text
    except (UnicodeError, yaml.YAMLError, TypeError, RecursionError):
        raise Rejected("invalid skill metadata") from None


class Catalog:
    def __init__(self, source):
        self.source = source
        self.entries = {}
        self.cache = {}

    def discover(self):
        # A failed refresh must not silently authorize activation from a stale roster.
        self.entries = {}
        raw = decode_json(self.source.read(INDEX))
        require(isinstance(raw, dict) and raw.get("$schema") == SCHEMA
                and isinstance(raw.get("skills"), list), "unsupported catalog schema")
        entries = {}
        for item in raw["skills"]:
            require(isinstance(item, dict), "invalid entry")
            name, desc = item.get("name"), item.get("description")
            kind, reference, checksum = item.get("type"), item.get("url"), item.get("digest")
            require(isinstance(name, str) and NAME.fullmatch(name) and name not in entries,
                    "invalid or duplicate skill name")
            require(isinstance(desc, str) and 0 < len(desc) <= 1024, "description required")
            require(kind in ("skill-md", "archive") and isinstance(checksum, str) and DIGEST.fullmatch(checksum),
                    "unsupported artifact or digest")
            entries[name] = Entry(name, desc, kind, self.source.resolve(reference), checksum)
        self.entries = entries
        return tuple((e.name, e.description) for e in entries.values())

    def load(self, name, approval, *, offline=False):
        entry = self.entries.get(name)
        require(entry is not None and approval == Approval(self.source.identity, entry),
                "exact trusted skill approval required")
        require(entry.kind == "skill-md", "archive/script activation unsupported")
        key = (self.source.identity, entry.path, entry.digest)
        data = self.cache.get(key)
        if data is None:
            require(not offline, "approved artifact not cached")
            data = self.source.read(entry.path)
        require(digest(data) == entry.digest, "artifact integrity mismatch")
        text = validate_skill(data, entry)
        self.cache[key] = data
        return text


def pages(text, max_bytes=6000):
    require(type(max_bytes) is int and 4 <= max_bytes <= 6000, "invalid paging limit")
    result, current, size = [], [], 0
    for char in text:
        width = len(char.encode("utf-8"))
        if size + width > max_bytes:
            result.append("".join(current))
            current, size = [], 0
        current.append(char)
        size += width
    if current:
        result.append("".join(current))
    return tuple(result)


@dataclass(frozen=True)
class RuntimeIdentity:
    model: str
    harness: str
    prompt: str
    rules: str
    skills: str
    dependencies: str

    def __post_init__(self):
        require(all(isinstance(getattr(self, f.name), str) and getattr(self, f.name).strip()
                    for f in fields(self)), "exact runtime identity required")


@dataclass(frozen=True)
class Receipt:
    identity: RuntimeIdentity
    oracle: str
    criterion: str
    status: str
    independent: bool


def revalidation_required(previous, candidate):
    return previous != candidate


def release_ready(identity, oracle, required, receipts):
    # No real model trials; synthetic independent receipts in this narrow gate.
    roster = frozenset(required)
    receipts = tuple(receipts)
    require(bool(roster) and isinstance(oracle, str) and oracle, "required frozen oracle")
    names = [r.criterion for r in receipts]
    require(len(names) == len(set(names)) and set(names) == roster, "incomplete/duplicate regression roster")
    require(all(r.identity == identity and r.oracle == oracle and r.independent is True
                and r.status == "PASS" for r in receipts), "stale or failed regression evidence")
    return "ELIGIBLE_FOR_HUMAN_REVIEW"
