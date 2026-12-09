"""Actual SPIRE v1.16.0 standalone join-token/Unix attestation, local runner only.

No raw join token, JWT-SVID, key or process log is printed or uploaded.
This is not Kubernetes PSAT, SPIRE discovery service or full provider federation.
"""
import base64
import json
import os
from pathlib import Path
import re
import socket
import subprocess
import sys
import tempfile
import time

TRUST = "wif.example.test"
SUBJECT = "spiffe://" + TRUST + "/reporting"
AUD = "llm-federation.example.test"
TOKEN_HEADER = re.compile(r"token\(([^()\r\n]+)\):")
JWT_PATTERN = re.compile(r"[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+")


def check(ok, reason):
    if not ok:
        raise RuntimeError(reason)


def decode_segment(segment):
    # Structural validation only; cryptographic validation is performed by SPIRE.
    return json.loads(base64.b64decode(segment + "=" * (-len(segment) % 4),
                                      altchars=b"-_", validate=True))


def extract_jwt(output, subject):
    """Parse SPIRE v1.16.0 pretty CLI's token(<SPIFFE ID>): record.

    Domains such as wif.example.test also look like three compact JWT segments.
    Never search the entire CLI response for a JWT-like substring.
    """
    lines = output.splitlines()
    records = [(i, match.group(1)) for i, line in enumerate(lines)
               if (match := TOKEN_HEADER.fullmatch(line.strip()))]
    check(len(records) == 1, "expected exactly one JWT-SVID record")
    index, actual_subject = records[0]
    check(actual_subject == subject and index + 1 < len(lines),
          "unexpected JWT-SVID record subject or missing token")
    token = lines[index + 1].strip()
    check(len(token) <= 16384 and JWT_PATTERN.fullmatch(token) is not None,
          "invalid JWT-SVID compact syntax")
    try:
        parts = token.split(".")
        header, claims = decode_segment(parts[0]), decode_segment(parts[1])
    except (ValueError, UnicodeError):
        raise RuntimeError("JWT-SVID header/claims encoding rejected") from None
    check(isinstance(header, dict) and isinstance(header.get("alg"), str)
          and header["alg"] not in ("", "none") and isinstance(claims, dict),
          "invalid JWT-SVID header/claims structure")
    check(claims.get("sub") == subject, "wrong JWT-SVID subject")
    return token, claims


def cli(binary, args, label, check_exit=True):
    try:
        p = subprocess.run([str(binary), *args], capture_output=True, text=True, timeout=15)
    except subprocess.TimeoutExpired:
        raise RuntimeError(label + " timed out") from None
    if check_exit and p.returncode:
        raise RuntimeError(label + " failed")
    return p


def wait_step(action, label, processes, seconds=60):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        check(all(p.poll() is None for p in processes), label + ": process exited")
        value = action()
        if value is not None:
            return value
        time.sleep(0.5)
    raise RuntimeError(label + " deadline")


def start(binary, cfg):
    return subprocess.Popen([str(binary), "run", "-config", str(cfg)],
                            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def main():
    bin_dir = Path(sys.argv[1]).resolve()
    server, agent = bin_dir / "spire-server", bin_dir / "spire-agent"
    check(server.is_file() and agent.is_file(), "SPIRE binaries missing")
    with tempfile.TemporaryDirectory(prefix="wif-") as directory:
        root = Path(directory)
        os.chmod(root, 0o700)
        (root / "server-data").mkdir()
        (root / "agent-data").mkdir()
        server_sock, agent_sock = root / "s.sock", root / "a.sock"
        with socket.socket() as sock:
            sock.bind(("127.0.0.1", 0))
            port = sock.getsockname()[1]
        server_conf = root / "server.conf"
        server_conf.write_text(f'''
server {{
    bind_address = "127.0.0.1"
    bind_port = "{port}"
    socket_path = "{server_sock}"
    trust_domain = "{TRUST}"
    data_dir = "{root}/server-data"
    log_level = "ERROR"
    jwt_issuer = "https://issuer.example.test"
}}
plugins {{
    DataStore "sql" {{
        plugin_data {{
            database_type = "sqlite3"
            connection_string = "{root}/server-data/datastore.sqlite3"
        }}
    }}
    NodeAttestor "join_token" {{ plugin_data {{}} }}
    KeyManager "memory" {{ plugin_data {{}} }}
}}
''')
        processes = []
        try:
            processes.append(start(server, server_conf))
            def bundle():
                p = cli(server, ["bundle", "show", "-socketPath", str(server_sock), "-format", "pem"],
                        "bundle show", False)
                return p.stdout if p.returncode == 0 and "BEGIN CERTIFICATE" in p.stdout else None
            pem = wait_step(bundle, "bootstrap CA", processes)
            bundle_path = root / "bundle.pem"
            bundle_path.write_text(pem)
            generated = cli(server, ["token", "generate", "-socketPath", str(server_sock),
                                     "-ttl", "120"], "generate join token").stdout
            match = re.search(r"(?m)^\s*Token:\s*(\S+)\s*$", generated)
            check(match is not None, "join token output format")
            join = match.group(1)
            join_path = root / "join"
            join_path.write_text(join)
            os.chmod(join_path, 0o600)
            agent_conf = root / "agent.conf"
            agent_conf.write_text(f'''
agent {{
    data_dir = "{root}/agent-data"
    log_level = "ERROR"
    server_address = "127.0.0.1"
    server_port = "{port}"
    socket_path = "{agent_sock}"
    trust_bundle_path = "{bundle_path}"
    trust_domain = "{TRUST}"
    join_token_file = "{join_path}"
}}
plugins {{
    NodeAttestor "join_token" {{ plugin_data {{}} }}
    KeyManager "disk" {{
        plugin_data {{ directory = "{root}/agent-data" }}
    }}
    WorkloadAttestor "unix" {{ plugin_data {{}} }}
}}
''')
            processes.append(start(agent, agent_conf))
            parent = "spiffe://" + TRUST + "/spire/agent/join_token/" + join
            def attested():
                p = cli(server, ["agent", "list", "-socketPath", str(server_sock)],
                        "agent list", False)
                return True if p.returncode == 0 and parent in p.stdout else None
            wait_step(attested, "node attestation", processes)
            cli(server, ["entry", "create", "-socketPath", str(server_sock),
                         "-parentID", parent, "-spiffeID", SUBJECT,
                         "-selector", "unix:uid:" + str(os.getuid()), "-jwtSVIDTTL", "300"],
                "register workload")
            def fetch(subject):
                return cli(agent, ["api", "fetch", "jwt", "-socketPath", str(agent_sock),
                                   "-audience", AUD, "-spiffeID", subject, "-timeout", "5s"],
                           "fetch JWT-SVID", False)
            def issued():
                p = fetch(SUBJECT)
                return extract_jwt(p.stdout, SUBJECT) if p.returncode == 0 else None
            token, claims = wait_step(issued, "workload attestation and JWT-SVID", processes)
            def validate(audience):
                return cli(agent, ["api", "validate", "jwt", "-socketPath", str(agent_sock),
                                   "-audience", audience, "-svid", token],
                           "validate JWT-SVID", False)
            check(claims.get("sub") == SUBJECT, "wrong SVID subject")
            aud = claims.get("aud")
            check(aud == AUD or aud == [AUD], "wrong SVID audience")
            check(isinstance(claims.get("exp"), int) and claims["exp"] > time.time(), "expired SVID")
            positive = validate(AUD)
            check(positive.returncode == 0 and "SVID is valid." in positive.stdout,
                  "correct SVID validation failed")
            wrong_audience = validate("wrong-audience.example.test")
            check(wrong_audience.returncode != 0 and "SVID is not valid:" in wrong_audience.stderr,
                  "wrong audience was not rejected by SVID validation")
            negative = fetch("spiffe://" + TRUST + "/unregistered")
            check(negative.returncode != 0 and not any(
                      TOKEN_HEADER.fullmatch(line.strip()) for line in negative.stdout.splitlines()),
                  "unregistered identity was issued")
            check(validate(AUD).returncode == 0, "valid SVID no longer accepted")
            print("AI_S40_SPIRE_PASS actual node/workload attestation; JWT-SVID validated; wrong audience and unregistered ID denied")
        finally:
            for process in reversed(processes):
                if process.poll() is None:
                    process.terminate()
                    try:
                        process.wait(timeout=10)
                    except subprocess.TimeoutExpired:
                        process.kill()
                        process.wait(timeout=5)


if __name__ == "__main__":
    main()
