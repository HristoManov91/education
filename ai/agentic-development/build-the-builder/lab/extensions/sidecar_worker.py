"""Fixed local fixture child. No arbitrary dispatch, real credentials or external network."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import hmac
import json
import os
from pathlib import Path
import re
import sys
import threading
import time

MAX_BODY = 4096
MAX_MESSAGES = 4
ROLES = ("ui", "agent")
ROOT = Path(__file__).resolve().parent


def unique_pairs(items):
    result = {}
    for key, value in items:
        if key in result:
            raise ValueError("duplicate key")
        result[key] = value
    return result


class Server(ThreadingHTTPServer):
    daemon_threads = True

    def __init__(self, config):
        super().__init__(("127.0.0.1", 0), Handler)
        self.generation = config["generation"]
        self.tokens = config["tokens"]
        self.deadline = time.monotonic() + 120
        self.lock = threading.Lock()
        self.messages = {(s, r): [] for s in self.tokens for r in ROLES}

    @property
    def host(self):
        return f"127.0.0.1:{self.server_port}"

    @property
    def origin(self):
        return "http://" + self.host


class Handler(BaseHTTPRequestHandler):
    def setup(self):
        super().setup()
        self.connection.settimeout(4)

    def log_message(self, *_):
        pass

    def reply(self, status, payload, content_type="application/json"):
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8") if content_type == "application/json" else payload
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Security-Policy",
                         "default-src 'none'; script-src 'self'; connect-src 'self'; "
                         "frame-ancestors 'none'; base-uri 'none'; form-action 'none'")
        self.end_headers()
        self.wfile.write(body)

    def fail(self, status, code):
        self.reply(status, {"error": code})

    def host_ok(self):
        if self.headers.get_all("Host") != [self.server.host]:
            self.fail(403, "host_denied")
            return False
        return True

    def authorized(self):
        match = re.fullmatch(r"/sessions/([a-z0-9-]+)/((?:ui|agent))/messages", self.path)
        if not match:
            self.fail(404, "route_unknown")
            return None
        session, role = match.groups()
        token = self.server.tokens.get(session, {}).get(role)
        auth = self.headers.get_all("Authorization") or []
        if token is None or time.monotonic() >= self.server.deadline or len(auth) != 1 \
                or not hmac.compare_digest(auth[0].encode("utf-8"), ("Bearer " + token).encode("ascii")):
            self.fail(403, "grant_denied")
            return None
        origins = self.headers.get_all("Origin") or []
        if role == "ui":
            if (self.command == "POST" or origins) and origins != [self.server.origin]:
                self.fail(403, "origin_denied")
                return None
        elif origins:
            self.fail(403, "origin_denied")
            return None
        return session, role

    def do_GET(self):
        if not self.host_ok():
            return
        if self.path == "/health":
            self.reply(200, {"generation": self.server.generation, "ready": True})
            return
        if self.path in tuple("/panel/" + s for s in self.server.tokens):
            self.reply(200, (ROOT / "panel.html").read_bytes(), "text/html; charset=utf-8")
            return
        if self.path == "/panel.js":
            self.reply(200, (ROOT / "panel.js").read_bytes(), "application/javascript; charset=utf-8")
            return
        key = self.authorized()
        if key is None:
            return
        session, role = key
        opposite = "ui" if role == "agent" else "agent"
        with self.server.lock:
            data = list(self.server.messages[(session, opposite)])
        self.reply(200, {"generation": self.server.generation, "messages": data})

    def do_POST(self):
        if not self.host_ok():
            return
        key = self.authorized()
        if key is None:
            return
        lengths = self.headers.get_all("Content-Length") or []
        if self.headers.get("Transfer-Encoding") is not None or len(lengths) != 1 \
                or len(lengths[0]) > 6 or not lengths[0].isascii() or not lengths[0].isdigit():
            self.fail(400, "invalid_length")
            return
        length = int(lengths[0])
        if length > MAX_BODY:
            self.fail(413, "body_too_large")
            return
        if self.headers.get("Content-Type") != "application/json":
            self.fail(415, "media_type")
            return
        try:
            raw = self.rfile.read(length)
            if len(raw) != length:
                raise ValueError("short body")
            obj = json.loads(raw, object_pairs_hook=unique_pairs)
            if not isinstance(obj, dict) or set(obj) != {"id", "type", "text"}:
                raise ValueError("bad event")
            event_id, kind, text = obj["id"], obj["type"], obj["text"]
            if not isinstance(event_id, str) or not re.fullmatch(r"[a-zA-Z0-9-]{1,64}", event_id) \
                    or not isinstance(text, str) or not 0 < len(text.encode("utf-8")) <= 1000:
                raise ValueError("bad event")
        except (ValueError, UnicodeError, OSError, RecursionError):
            self.fail(400, "invalid_event")
            return
        _, role = key
        if kind != ("note" if role == "ui" else "diagnostic"):
            self.fail(403, "event_denied")
            return
        with self.server.lock:
            inbox = self.server.messages[key]
            existing = next((e for e in inbox if e["id"] == event_id), None)
            if existing is not None:
                if existing["text"] != text or existing["type"] != kind:
                    self.fail(409, "id_conflict")
                else:
                    self.reply(200, {"sequence": existing["sequence"], "duplicate": True})
                return
            if len(inbox) >= MAX_MESSAGES:
                self.fail(429, "queue_full")
                return
            sequence = len(inbox) + 1
            inbox.append({"id": event_id, "type": kind, "text": text, "sequence": sequence})
            self.reply(201, {"sequence": sequence, "duplicate": False})


def main():
    # Trusted manager supplies config once on stdin; tokens never in command line or logs.
    config = json.loads(sys.stdin.readline())
    with Server(config) as server:
        ready = Path(config["ready"])
        temp = ready.with_suffix(".tmp")
        temp.write_text(json.dumps({"port": server.server_port, "generation": server.generation}))
        os.replace(temp, ready)
        server.serve_forever(poll_interval=0.1)


if __name__ == "__main__":
    main()
