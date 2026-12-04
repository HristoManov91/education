"""Run harmless positive/negative controls in owned disposable Docker containers.
No host Docker socket mount, host secrets, public ports, external calls or cloud service.
Image pull is ordinary registry traffic, not inference. Run on a trusted local Linux Docker engine.
"""
import json
from pathlib import Path
import subprocess
import tempfile
import uuid

IMAGE = "python:3.13-alpine"
HARDEN = ["--user", "65532:65532", "--read-only", "--cap-drop", "ALL",
          "--security-opt", "no-new-privileges:true", "--memory", "128m",
          "--memory-swap", "128m", "--cpus", "0.5", "--pids-limit", "32",
          "--tmpfs", "/tmp:rw,noexec,nosuid,nodev,size=16m,mode=1777"]

FILE_PROBE = """
from pathlib import Path
import os
assert os.geteuid() == 65532
status = dict(line.split(':', 1) for line in Path('/proc/self/status').read_text().splitlines() if ':' in line)
assert int(status['CapEff'].strip(), 16) == 0
assert status['NoNewPrivs'].strip() == '1'
assert Path('/fixture/input.txt').read_text() == 'approved fixture'
assert not Path('/fixture/private.txt').exists()
assert not Path('/var/run/docker.sock').exists()
assert 'EDUCATION_HOST_ONLY' not in os.environ
Path('/tmp/result.txt').write_text('allowed')
assert Path('/tmp/result.txt').read_text() == 'allowed'
for path in ('/fixture/input.txt', '/education-root-write'):
    try:
        Path(path).write_text('forbidden')
    except OSError as exc:
        assert exc.errno in (13, 30), (path, exc)
    else:
        raise AssertionError('Unexpected write: ' + path)
print('PASS non-root, zero effective capabilities, no-new-privileges, scoped read, tmp write, denied root and fixture write')
"""
CONNECT_PROBE = """
import socket, sys, time
for attempt in range(20):
    try:
        with socket.create_connection((sys.argv[1], 8080), timeout=1) as conn:
            conn.sendall(b'GET /input.txt HTTP/1.0\\r\\nHost: fixture\\r\\n\\r\\n')
            body = b''
            while True:
                block = conn.recv(4096)
                if not block:
                    break
                body += block
            assert b'200 OK' in body and body.endswith(b'approved fixture'), body
            print('PASS controlled internal network connection')
            break
    except OSError:
        if attempt == 19:
            raise
        time.sleep(0.25)
"""
DENY_PROBE = """
import socket, sys
try:
    with socket.create_connection((sys.argv[1], 8080), timeout=2):
        raise AssertionError('Unexpected connection from network-none container')
except OSError:
    print('PASS same live service unreachable with network none')
"""


def docker(*args, timeout=120):
    result = subprocess.run(["docker", *args], text=True, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, timeout=timeout, check=False)
    if result.returncode:
        raise RuntimeError(f"docker {args[0]} failed: {result.stdout}")
    return result.stdout.strip()


def inspect(name):
    return json.loads(docker("inspect", name))[0]


def verify_config(name, network):
    observed = inspect(name)
    config, host = observed["Config"], observed["HostConfig"]
    assert config["User"] == "65532:65532"
    assert host["ReadonlyRootfs"] and not host["Privileged"]
    assert host["CapDrop"] == ["ALL"]
    assert any("no-new-privileges" in s for s in host["SecurityOpt"])
    assert host["PidsLimit"] == 32
    assert host["Memory"] == 128 * 1024 * 1024 and host["MemorySwap"] == host["Memory"]
    assert host["NanoCpus"] == 500_000_000
    assert host["NetworkMode"] == network
    assert not host["PortBindings"]
    mounts = observed["Mounts"]
    bind = [m for m in mounts if m["Type"] == "bind"]
    assert len(bind) == 1 and bind[0]["Destination"] == "/fixture" and not bind[0]["RW"]
    assert not any(m["Destination"] == "/var/run/docker.sock" for m in mounts)
    assert "/tmp" in host["Tmpfs"]


def main():
    # Resolve actual local image ID after pulling the readable teaching tag.
    # This is not a signed registry provenance check or immutable tag pin.
    docker("pull", IMAGE, timeout=240)
    image = docker("image", "inspect", "--format", "{{.Id}}", IMAGE)
    print("Fixture image ID:", image, flush=True)
    prefix = "education-sbx-" + uuid.uuid4().hex[:12]
    network = prefix + "-net"
    created = []
    network_created = False
    with tempfile.TemporaryDirectory(prefix="education-sandbox-") as directory:
        root = Path(directory)
        fixture = root / "input"
        fixture.mkdir(mode=0o755)
        (fixture / "input.txt").write_text("approved fixture", encoding="utf-8")
        (root / "private.txt").write_text("synthetic outside mount", encoding="utf-8")
        mount = ["--mount", f"type=bind,source={fixture},target=/fixture,readonly"]

        def create(suffix, mode, program, *args):
            name = prefix + "-" + suffix
            docker("create", "--name", name, "--label", f"education.sbx={prefix}",
                   "--network", mode, *HARDEN, *mount, image, "python", "-c", program, *args)
            created.append(name)
            verify_config(name, mode)
            return name

        def run(suffix, mode, program, *args):
            name = create(suffix, mode, program, *args)
            print(docker("start", "-a", name), flush=True)
            assert inspect(name)["State"]["ExitCode"] == 0

        try:
            run("files", "none", FILE_PROBE)
            docker("network", "create", "--internal", "--label", f"education.sbx={prefix}", network)
            network_created = True
            assert json.loads(docker("network", "inspect", network))[0]["Internal"]
            server = create("server", network,
                            "from http.server import ThreadingHTTPServer, SimpleHTTPRequestHandler; "
                            "import os; os.chdir('/fixture'); ThreadingHTTPServer(('0.0.0.0', 8080), "
                            "SimpleHTTPRequestHandler).serve_forever()")
            docker("start", server)
            address = inspect(server)["NetworkSettings"]["Networks"][network]["IPAddress"]
            assert address
            run("allow", network, CONNECT_PROBE, address)
            run("deny", "none", DENY_PROBE, address)
            run("recheck", network, CONNECT_PROBE, address)
            assert (fixture / "input.txt").read_text() == "approved fixture"
            assert (root / "private.txt").read_text() == "synthetic outside mount"
            print("ALL SANDBOX CONTAINER CONTROLS PASSED", flush=True)
        finally:
            # Remove exact resources created by this invocation, not other containers/networks.
            for name in reversed(created):
                docker("rm", "-f", name)
            if network_created:
                docker("network", "rm", network)


if __name__ == "__main__":
    main()
