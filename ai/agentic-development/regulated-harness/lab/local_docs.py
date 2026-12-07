"""Actual loopback HTTP fixture with independent resources, CAS and replay ledger."""
from contextlib import contextmanager
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
import json,threading
from workflow import canonical,digest
class State:
    def __init__(self):
        self.lock=threading.Lock()
        self.docs={n:[1,{"initial":n}] for n in ("ADR","STORY","DIAGRAM")}
        self.replays={}
        self.writes={n:0 for n in self.docs}
        self.fail_once=set()
        self.lose_once=set()
    def change(self,name,content):
        with self.lock:
            self.docs[name]=[self.docs[name][0]+1,content]
    def etag(self,name):return '"'+str(self.docs[name][0])+'"'
@contextmanager
def serve():
    state=State()
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args):pass
        def reply(self,code,body,etag=None):
            data=canonical(body)
            self.send_response(code)
            self.send_header("Content-Type","application/json")
            self.send_header("Content-Length",str(len(data)))
            if etag:self.send_header("ETag",etag)
            self.end_headers();self.wfile.write(data)
        def name(self):return self.path.removeprefix("/documents/") if self.path.startswith("/documents/") else ""
        def do_GET(self):
            n=self.name()
            with state.lock:
                if n not in state.docs:return self.reply(404,{})
                return self.reply(200,state.docs[n][1],state.etag(n))
        def do_POST(self):
            n=self.name()
            if n not in ("STORY","DIAGRAM"):return self.reply(403,{})
            try:
                size=int(self.headers.get("Content-Length","0"))
                if not 1<=size<=8192:return self.reply(400,{})
                body=json.loads(self.rfile.read(size))
            except (ValueError,TypeError):return self.reply(400,{})
            key=self.headers.get("Idempotency-Key")
            if not key:return self.reply(400,{})
            with state.lock:
                identity=digest({"resource":n,"body":body})
                if key in state.replays:
                    previous,etag,stored=state.replays[key]
                    if previous!=identity:return self.reply(409,{})
                    return self.reply(200,stored,etag)
                if self.headers.get("If-Match")!=state.etag(n):return self.reply(412,{})
                if n in state.fail_once:
                    state.fail_once.remove(n);return self.reply(503,{})
                state.docs[n]=[state.docs[n][0]+1,body]
                state.writes[n]+=1;etag=state.etag(n)
                state.replays[key]=(identity,etag,body)
                if n in state.lose_once:
                    state.lose_once.remove(n)
                    # Explicit unknown outcome: committed before a failed response.
                    return self.reply(503,{})
                return self.reply(200,body,etag)
    server=ThreadingHTTPServer(("127.0.0.1",0),Handler)
    thread=threading.Thread(target=server.serve_forever,daemon=True);thread.start()
    try:yield state,f"http://127.0.0.1:{server.server_port}"
    finally:server.shutdown();server.server_close();thread.join(timeout=3)
