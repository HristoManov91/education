"""Local authoring lint and a narrow inert plugin inspector, not a full client."""
from dataclasses import dataclass
from pathlib import Path
import ipaddress
import json
import re
from urllib.parse import urlsplit
from jsonschema import Draft202012Validator
import yaml
from catalog import (NAME, MAX_BYTES, Rejected, UniqueLoader, decode_json,
                     require, validate_skill, Entry, digest)

HERE = Path(__file__).resolve().parent
PLUGIN_SCHEMA = json.loads((HERE / "schemas/plugin.schema.json").read_bytes())
MCP_SCHEMA = json.loads((HERE / "schemas/mcp.schema.json").read_bytes())
PLUGIN_ID = PLUGIN_SCHEMA["$id"]
MCP_ID = MCP_SCHEMA["$id"]
PV, MV = Draft202012Validator(PLUGIN_SCHEMA), Draft202012Validator(MCP_SCHEMA)
ROOT_VAR = "$" + "{PLUGIN_ROOT}"
DATA_VAR = "$" + "{PLUGIN_DATA}"
PLACEHOLDER = re.compile(re.escape(ROOT_VAR) + "|" + re.escape(DATA_VAR))
SUPPORTED_NAMESPACE = "org.example.education"


def schema_check(validator, value, reason):
    require(validator.is_valid(value), reason)


def inside(root, relative, kind):
    """Reject symlinks even when in-root: stricter fixture policy, not race-proof."""
    parts = relative.split("/") if relative else []
    require(all(p not in ("", ".", "..") and re.fullmatch(r"[a-zA-Z0-9._-]+", p)
                for p in parts), "invalid relative path")
    path = root
    for part in parts:
        path = path / part
        require(not path.is_symlink(), "symlink forbidden in fixture")
    require(path.resolve().is_relative_to(root), "outside package")
    require(path.is_file() if kind == "file" else path.is_dir(), "unexpected path kind")
    return path


def read_limited(path):
    try:
        with path.open("rb") as stream:
            value = stream.read(MAX_BYTES + 1)
    except OSError:
        raise Rejected("package file unavailable") from None
    require(len(value) <= MAX_BYTES, "package file too large")
    return value


def load_object(root, relative):
    value = decode_json(read_limited(inside(root, relative, "file")))
    require(isinstance(value, dict), "JSON object required")
    return value


def lint_authoring(plugin, mcp=None):
    """Strict published schemas only; runtime semantics are separate."""
    schema_check(PV, plugin, "invalid plugin schema")
    if mcp is not None:
        schema_check(MV, mcp, "invalid MCP schema")
    return True


def expand(value, root, data):
    return PLACEHOLDER.sub(lambda m: str(root if m.group() == ROOT_VAR else data), value)


def stdio_plan(root, data, config):
    command = config["command"]
    if command.startswith("./"):
        inside(root, command[2:], "file")
    else:
        require(re.fullmatch(r"[A-Za-z0-9_.-]+", command) and command not in (".", ".."),
                "command is not a fixture executable token")
    cwd = config.get("cwd", ROOT_VAR)
    if cwd.startswith("./"):
        directory = inside(root, cwd[2:], "directory")
    elif cwd == ROOT_VAR or cwd.startswith(ROOT_VAR + "/"):
        directory = inside(root, cwd[len(ROOT_VAR):].lstrip("/"), "directory")
    elif cwd == DATA_VAR or cwd.startswith(DATA_VAR + "/"):
        directory = inside(data, cwd[len(DATA_VAR):].lstrip("/"), "directory")
    else:
        raise Rejected("invalid cwd")
    env = config.get("env", {})
    require(not any(k.upper() in ("PLUGIN_ROOT", "PLUGIN_DATA") for k in env),
            "reserved environment name")
    require(not any(k.lower() in ("authorization", "api_key", "token", "password") for k in env),
            "obvious secret-bearing field not allowed")
    return {"type": "stdio", "command": command, "cwd": str(directory),
            "args": tuple(expand(a, root, data) for a in config.get("args", [])),
            "env": {**{k: expand(v, root, data) for k, v in env.items()},
                    "PLUGIN_ROOT": str(root), "PLUGIN_DATA": str(data)}}


def remote_plan(config):
    url = config["url"]
    try:
        uri = urlsplit(url)
        require(uri.scheme in ("http", "https") and bool(uri.hostname)
                and uri.username is None and uri.password is None and not uri.fragment
                and not any(c.isspace() or c in "\\{}" for c in url), "invalid endpoint")
        _ = uri.port
        if uri.scheme == "http":
            try:
                loopback = ipaddress.ip_address(uri.hostname).is_loopback
            except ValueError:
                loopback = uri.hostname == "localhost"
            require(loopback, "non-loopback HTTP denied")
    except ValueError:
        raise Rejected("invalid endpoint") from None
    seen = set()
    for name, value in config.get("headers", {}).items():
        key = name.lower()
        # Deliberately narrow subset of valid HTTP header syntax.
        require(re.fullmatch(r"[A-Za-z0-9-]+", name)
                and key not in seen and all(32 <= ord(c) <= 126 for c in value),
                "invalid or duplicate header")
        require(key not in ("authorization", "cookie", "proxy-authorization", "x-api-key"),
                "obvious secret-bearing header denied")
        seen.add(key)
    return dict(config)


@dataclass
class Inspection:
    name: str
    skills: tuple
    servers: dict
    extensions: dict
    warnings: tuple


def inspect(root, data):
    root, data = Path(root).resolve(strict=True), Path(data).resolve(strict=True)
    require(root.is_dir() and data.is_dir() and not data.is_relative_to(root),
            "separate fixture roots required")
    manifest = load_object(root, "plugin.json")
    warnings, normalized = [], {}
    for key, value in manifest.items():
        if key not in PLUGIN_SCHEMA["properties"]:
            warnings.append("unknown manifest field: " + key)
        elif key == "extensions":
            if not isinstance(value, dict):
                warnings.append("ignored invalid extensions field")
            elif SUPPORTED_NAMESPACE in value:
                if isinstance(value[SUPPORTED_NAMESPACE], dict):
                    normalized[key] = {SUPPORTED_NAMESPACE: value[SUPPORTED_NAMESPACE]}
                else:
                    warnings.append("ignored invalid supported extension")
        else:
            normalized[key] = value
    schema_check(PV, normalized, "invalid core plugin manifest")
    valid_skills = []
    skill_root = root / "skills"
    if skill_root.exists() or skill_root.is_symlink():
        try:
            inside(root, "skills", "directory")
        except Rejected:
            warnings.append("invalid skills component")
        else:
            for child in sorted(skill_root.iterdir()):
                candidate = child / "SKILL.md"
                if not (candidate.exists() or candidate.is_symlink()):
                    continue
                try:
                    path = inside(root, f"skills/{child.name}/SKILL.md", "file")
                    raw = read_limited(path)
                    lines = raw.decode("utf-8").splitlines()
                    require(lines and lines[0].strip() == "---", "frontmatter")
                    end = lines.index("---", 1)
                    header = yaml.load("\n".join(lines[1:end]), Loader=UniqueLoader)
                    require(isinstance(header, dict) and header.get("name") == child.name
                            and NAME.fullmatch(child.name), "skill name mismatch")
                    desc = header.get("description")
                    require(isinstance(desc, str) and 0 < len(desc) <= 1024, "description")
                    validate_skill(raw, Entry(child.name, desc, "skill-md", str(path), digest(raw)))
                    valid_skills.append(child.name)
                except (ValueError, TypeError, UnicodeError, yaml.YAMLError, RecursionError):
                    warnings.append("invalid skill: " + child.name)
    servers = {}
    mcp = root / "mcp.json"
    if mcp.exists() or mcp.is_symlink():
        try:
            config = load_object(root, "mcp.json")
            require(set(config) == {"$schema", "mcpServers"}
                    and config["$schema"] == MCP_ID and isinstance(config["mcpServers"], dict),
                    "invalid MCP envelope")
            schema_check(MV, {"$schema": MCP_ID, "mcpServers": {}}, "invalid MCP version")
        except Rejected:
            warnings.append("invalid MCP component")
        else:
            for name, entry in config["mcpServers"].items():
                try:
                    schema_check(MV, {"$schema": MCP_ID, "mcpServers": {name: entry}}, "invalid MCP server schema")
                    if entry["type"] == "sse":
                        warnings.append("unsupported transport: " + name)
                        continue
                    servers[name] = stdio_plan(root, data, entry) if entry["type"] == "stdio" else remote_plan(entry)
                except Rejected:
                    warnings.append("invalid MCP server: " + name)
    return Inspection(normalized["name"], tuple(valid_skills), servers,
                      normalized.get("extensions", {}), tuple(warnings))
