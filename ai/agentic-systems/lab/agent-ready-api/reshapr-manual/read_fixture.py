"""Synthetic API for the manual reShapr exercise. No data, credentials or write operation."""
import argparse
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

class Handler(BaseHTTPRequestHandler):
    def reply(self, status, value):
        raw = json.dumps(value, separators=(",", ":")).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self):
        if self.path == "/status":
            self.reply(200, {"desiredJava": 25, "effectiveJava": 21})
        elif self.path == "/diagnose":
            self.reply(200, {"status": "PARTIAL", "missing": ["logs"]})
        else:
            self.reply(404, {"error": "UNKNOWN_ROUTE"})

    def do_POST(self):
        self.reply(403, {"error": "WRITE_DENIED"})

    do_PUT = do_POST
    do_PATCH = do_POST
    do_DELETE = do_POST

    def log_message(self, fmt, *args):
        pass

if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--port", type=int, default=8080)
    p.add_argument("--container", action="store_true", help="bind all interfaces ONLY in an isolated disposable container")
    a = p.parse_args()
    with ThreadingHTTPServer(("0.0.0.0" if a.container else "127.0.0.1", a.port), Handler) as server:
        server.serve_forever()
