"""Limited dated Tasks/Skills wire fixture. No claims of SDK conformance."""
import hashlib
import json
import uuid
import zipfile
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import psycopg
import yaml

REV = "2026-07-28"
TASKS = "io.modelcontextprotocol/tasks"
SKILLS = "io.modelcontextprotocol/skills"

def require(ok, message):
    if not ok:
        raise ValueError(message)

def digest(data):
    return "sha256:"+hashlib.sha256(data).hexdigest()

def time_string(value):
    return value.isoformat().replace("+00:00","Z")

class TaskStore:
    """Shared durable state. The explicit test worker is not a production scheduler."""
    def __init__(self, dsn):
        self.dsn = dsn
        with psycopg.connect(dsn) as c:
            c.execute("""create table if not exists education_mcp_task (
                id uuid primary key, actor text not null, operation text not null, status text not null,
                created timestamptz not null default now(), updated timestamptz not null default now(),
                result jsonb, unique(actor, operation))""")

    def create(self, actor, operation):
        require(bool(operation) and len(operation) <= 128,"invalid operation")
        with psycopg.connect(self.dsn) as c:
            c.execute("""insert into education_mcp_task(id,actor,operation,status) values(%s,%s,%s,'working')
                     on conflict(actor,operation) do nothing""",(uuid.uuid4(),actor,operation))
            return self._view(c.execute("""select id,status,created,updated,result from education_mcp_task
                       where actor=%s and operation=%s""",(actor,operation)).fetchone())

    def _view(self, row):
        require(row is not None, "unknown task")
        ident,status,created,updated,result = row
        task = {"taskId":str(ident),"status":status,"createdAt":time_string(created),
                "lastUpdatedAt":time_string(updated),"ttlMs":None,"pollIntervalMs":500}
        if status=="input_required":
            task["inputRequests"]={"confirm":{"method":"elicitation/create","params":{
                "message":"Confirm the synthetic report","requestedSchema":{"type":"object","properties":{
                    "approved":{"type":"boolean"}},"required":["approved"]}}}}
        if result is not None:
            task["error" if status=="failed" else "result"]=result
        return task

    def get(self, actor, ident):
        with psycopg.connect(self.dsn) as c:
            return self._view(c.execute("""select id,status,created,updated,result from education_mcp_task
                         where id=%s and actor=%s""",(uuid.UUID(ident),actor)).fetchone())

    def transition(self, actor, ident, action, responses=None):
        with psycopg.connect(self.dsn) as c:
            row=c.execute("""select id,status,created,updated,result from education_mcp_task
                         where id=%s and actor=%s for update""",(uuid.UUID(ident),actor)).fetchone()
            view=self._view(row)
            status=view["status"]
            result=None
            if action=="worker":
                require(status=="working","not working")
                new="input_required"
            elif action=="update":
                require(status=="input_required","not awaiting input")
                require(responses == {"confirm":{"action":"accept","content":{"approved":True}}}
                        or responses == {"confirm":{"action":"decline"}},"invalid response")
                new="completed"
                accepted=responses["confirm"]["action"]=="accept"
                result={"resultType":"complete","content":[{"type":"text","text":"report ready" if accepted else "report declined"}],
                        "isError":not accepted}
            elif action=="cancel":
                if status in {"completed","failed","cancelled"}:
                    return view
                new="cancelled"
            elif action=="fail":
                require(status=="working","not working")
                new="failed"
                result={"code":-32603,"message":"synthetic worker failure"}
            else:
                raise ValueError("invalid action")
            return self._view(c.execute("""update education_mcp_task set status=%s,updated=now(),result=%s::jsonb
                where id=%s returning id,status,created,updated,result""",
                (new,json.dumps(result) if result is not None else None,uuid.UUID(ident))).fetchone())

class SkillCatalog:
    def __init__(self, jar):
        self.root="skill://education/report-review"
        self.uri=self.root+"/SKILL.md"
        with zipfile.ZipFile(jar) as z:
            names=[n for n in z.namelist() if n.startswith("META-INF/skills/") and n.endswith("/report-review/SKILL.md")]
            require(len(names)==1,"one expected skill root")
            root=names[0].removesuffix("SKILL.md")
            self.files={self.root+"/"+n[len(root):]:z.read(n) for n in z.namelist()
                        if n.startswith(root) and not n.endswith("/")}
        require(set(self.files)=={self.uri,self.root+"/references/criteria.md"},"unexpected jar entries")
        self.frontmatter=self.parse(self.files[self.uri])
    @staticmethod
    def parse(data):
        text=data.decode("utf-8")
        require(text.startswith("---\n"),"no frontmatter")
        parts=text.split("---\n",2)
        require(len(parts)==3,"no closing frontmatter")
        return yaml.safe_load(parts[1])
    def manifest(self):
        return [{"uri":u,"digest":digest(b),"size":len(b)} for u,b in sorted(self.files.items())]
    def get(self, uri):
        require(uri==self.uri,"unknown skill")
        return {"uri":uri,"frontmatter":self.frontmatter,"resources":self.manifest()}
    def read(self, uri):
        require(uri in self.files,"unlisted resource")
        return self.files[uri].decode("utf-8")
    @staticmethod
    def verify(expected, entry, content, frontmatter=None):
        require(entry==expected and digest(content)==entry["digest"] and len(content)==entry["size"],
                "unapproved or changed bytes")
        if frontmatter is not None:
            require(SkillCatalog.parse(content)==frontmatter,"frontmatter mismatch")

def check_extracted(jar, extracted, source):
    catalog=SkillCatalog(jar)
    for uri,content in catalog.files.items():
        relative=uri.removeprefix(catalog.root+"/")
        original=Path(source)/relative
        require(original.read_bytes()==content,"packaging mismatch")
        matches=[p for p in Path(extracted).rglob(Path(relative).name)
                 if p.is_file() and p.as_posix().endswith("report-review/"+relative)]
        require(len(matches)==1 and matches[0].read_bytes()==content,"extraction mismatch")
    return catalog

class MissingCapability(ValueError):
    pass

def handler(store,catalog):
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args): pass
        def do_POST(self):
            try:
                actor={"Bearer alice":"alice","Bearer bob":"bob"}.get(self.headers.get("Authorization"))
                require(actor is not None,"unauthorized")
                size=int(self.headers.get("Content-Length","0"))
                require(0<size<=65536,"invalid body size")
                req=json.loads(self.rfile.read(size))
                method=req["method"]; p=req.get("params",{}); meta=p.get("_meta",{})
                require(req["jsonrpc"]=="2.0" and self.headers.get("Mcp-Method")==method
                        and self.headers.get("Mcp-Protocol-Version")==REV
                        and meta.get("io.modelcontextprotocol/protocolVersion")==REV,"protocol/header mismatch")
                if method.startswith("tasks/"):
                    require(self.headers.get("Mcp-Name")==p.get("taskId"),"name mismatch")
                capabilities=meta.get("io.modelcontextprotocol/clientCapabilities",{}).get("extensions",{})
                if method=="server/discover":
                    result={"protocolVersion":REV,"capabilities":{"tools":{},"resources":{},"extensions":{TASKS:{},SKILLS:{}}}, "serverInfo":{"name":"education","version":"1"},"ttlMs":0,"cacheScope":"private"}
                elif method=="tools/call":
                    require(self.headers.get("Mcp-Name")==p.get("name")=="make_report","name mismatch")
                    if TASKS not in capabilities:
                        raise MissingCapability()
                    result={"resultType":"task",**store.create(actor,p["arguments"]["operation"])}
                elif method=="tasks/get":
                    result=store.get(actor,p["taskId"])
                elif method=="tasks/update":
                    store.transition(actor,p["taskId"],"update",p["inputResponses"])
                    result={}
                elif method=="tasks/cancel":
                    store.transition(actor,p["taskId"],"cancel")
                    result={}
                elif method=="skills/list":
                    require(SKILLS in capabilities,"not negotiated")
                    result={"skills":[catalog.get(catalog.uri)],"ttlMs":0,"cacheScope":"private"}
                elif method=="skills/get":
                    require(SKILLS in capabilities,"not negotiated")
                    result={"skill":catalog.get(p["uri"]),"ttlMs":0,"cacheScope":"private"}
                elif method=="resources/read":
                    require(self.headers.get("Mcp-Name")==p.get("uri"),"name mismatch")
                    result={"contents":[{"uri":p["uri"],"mimeType":"text/markdown","text":catalog.read(p["uri"])}],"ttlMs":0,"cacheScope":"private"}
                else:
                    raise ValueError("unsupported method")
                response={"jsonrpc":"2.0","id":req["id"],"result":{"resultType":"complete",**result}}
                status=200
            except MissingCapability:
                response={"jsonrpc":"2.0","id":req["id"],"error":{"code":-32021,"message":"Missing required client capability","data":{"requiredCapabilities":{"extensions":{TASKS:{}}}}}}
                status=400
            except (ValueError,KeyError,TypeError) as e:
                response={"jsonrpc":"2.0","id":locals().get("req",{}).get("id"),"error":{"code":-32602,"message":str(e)}}
                status=400
            data=json.dumps(response).encode()
            self.send_response(status);self.send_header("Content-Type","application/json")
            self.send_header("Content-Length",str(len(data)));self.end_headers();self.wfile.write(data)
    return Handler
