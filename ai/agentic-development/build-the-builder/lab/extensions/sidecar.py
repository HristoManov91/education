"""Owned process lifecycle and local test HTTP adapter; not an OS sandbox."""
from pathlib import Path
import json
import os
import re
import secrets
import subprocess
import sys
import tempfile
import time
from urllib.request import build_opener, ProxyHandler, HTTPRedirectHandler, Request
from urllib.error import HTTPError, URLError

SESSIONS = ("alpha", "beta")
ROLES = ("ui", "agent")
WORKER = Path(__file__).resolve().with_name("sidecar_worker.py")


class Denied(RuntimeError):
    pass


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def request(origin, path, *, token=None, data=None, method=None, browser_origin=None, headers=None):
    match = re.fullmatch(r"http://127\.0\.0\.1:([1-9][0-9]{0,4})", origin)
    if match is None or int(match.group(1)) > 65535 or not re.fullmatch(r"/health|/sessions/[a-z0-9-]+/(?:ui|agent)/messages", path):
        raise Denied("fixed local fixture only")
    final_headers = dict(headers or {})
    if token is not None:
        final_headers["Authorization"] = "Bearer " + token
    if browser_origin is not None:
        final_headers["Origin"] = browser_origin
    if data is not None:
        final_headers["Content-Type"] = "application/json"
        data = json.dumps(data).encode("utf-8") if not isinstance(data, bytes) else data
    req = Request(origin + path, data=data, method=method, headers=final_headers)
    opener = build_opener(ProxyHandler({}), NoRedirect())
    try:
        with opener.open(req, timeout=3) as response:
            return response.status, json.loads(response.read(65536))
    except HTTPError as exc:
        with exc:
            return exc.code, json.loads(exc.read(65536))
    except (OSError, URLError):
        raise Denied("sidecar unavailable") from None


class Manager:
    def __init__(self, restart_limit=1):
        if type(restart_limit) is not int or not 0 <= restart_limit <= 2:
            raise ValueError("bounded restart budget")
        self.restart_limit = restart_limit
        self.restarts = 0
        self.proc = None
        self.origin = None
        self.tokens = {}
        self.generation = None
        self.temp = None
        self.closed = False

    def __enter__(self):
        try:
            self.start()
            return self
        except BaseException:
            self.close()
            raise

    def __exit__(self, *_):
        self.close()

    def start(self):
        if self.closed or self.proc is not None:
            raise Denied("already started or closed")
        self.temp = tempfile.TemporaryDirectory(prefix="education-sidecar-")
        self._spawn()

    def _spawn(self):
        ready = Path(self.temp.name) / "ready.json"
        ready.unlink(missing_ok=True)
        self.tokens = {s: {r: secrets.token_urlsafe(32) for r in ROLES} for s in SESSIONS}
        self.generation = secrets.token_hex(16)
        self.origin = None
        config = {"generation": self.generation, "tokens": self.tokens, "ready": str(ready)}
        self.proc = subprocess.Popen([sys.executable, "-I", str(WORKER)], cwd=self.temp.name,
                                     env={"PATH": os.defpath, "PYTHONUTF8": "1"},
                                     stdin=subprocess.PIPE, stdout=subprocess.DEVNULL,
                                     stderr=subprocess.DEVNULL, text=True)
        try:
            self.proc.stdin.write(json.dumps(config) + "\n")
            self.proc.stdin.close()
            deadline = time.monotonic() + 6
            while time.monotonic() < deadline:
                if self.proc.poll() is not None:
                    raise Denied("child exited before readiness")
                if ready.exists():
                    info = json.loads(ready.read_text())
                    if info["generation"] != self.generation:
                        raise Denied("stale readiness")
                    origin = f"http://127.0.0.1:{int(info['port'])}"
                    try:
                        status, body = request(origin, "/health")
                    except Denied:
                        time.sleep(0.03)
                        continue
                    if status == 200 and body == {"generation": self.generation, "ready": True}:
                        self.origin = origin
                        return
                time.sleep(0.03)
            raise Denied("readiness deadline")
        except BaseException:
            self._stop_process()
            raise

    def _stop_process(self):
        if self.proc is not None:
            if self.proc.poll() is None:
                self.proc.terminate()
                try:
                    self.proc.wait(timeout=3)
                except subprocess.TimeoutExpired:
                    self.proc.kill()
                    self.proc.wait(timeout=3)
            else:
                self.proc.wait()

    def recover(self):
        if self.closed or self.proc is None or self.proc.poll() is None:
            raise Denied("only recover a stopped child")
        self.origin = None
        self.tokens = {}
        if self.restarts >= self.restart_limit:
            raise Denied("restart budget exhausted")
        self.restarts += 1
        self._spawn()

    def close(self):
        self.closed = True
        self._stop_process()
        self.origin = None
        self.tokens = {}
        if self.temp is not None:
            self.temp.cleanup()
            self.temp = None

    def messages(self, session, role, data=None, **options):
        if self.origin is None:
            raise Denied("child not ready")
        token = options.pop("token", self.tokens[session][role])
        browser_origin = options.pop("browser_origin", self.origin if role == "ui" and data is not None else None)
        return request(self.origin, f"/sessions/{session}/{role}/messages", token=token,
                       data=data, browser_origin=browser_origin, **options)
