"""Synthetic regulated change. Trusted fixture policies, actual local Git and loopback HTTP."""
from dataclasses import dataclass
import hashlib, json, re, subprocess
from pathlib import PurePosixPath
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError

def canonical(x):
    return json.dumps(x,sort_keys=True,separators=(",",":"),ensure_ascii=False).encode()
def digest(x):
    return hashlib.sha256(canonical(x)).hexdigest()
def require(ok,msg):
    if not ok: raise ValueError(msg)
def git(repo,*args):
    return subprocess.run(["git","-C",str(repo),*args],check=True,capture_output=True,timeout=10).stdout.decode()
def head(repo): return git(repo,"rev-parse","HEAD").strip()
def clean(repo): return git(repo,"status","--porcelain","--untracked-files=all")==""
def changed(repo,base,candidate):
    # Rename is deliberately split into removal and creation.
    require(subprocess.run(["git","-C",str(repo),"merge-base","--is-ancestor",base,candidate],capture_output=True,timeout=10).returncode==0,"not descendant")
    return set(filter(None,git(repo,"diff","--no-renames","--name-only","-z",base,candidate).split("\0")))
@dataclass(frozen=True)
class Document:
    name:str
    etag:str
    content:dict
    @property
    def fingerprint(self): return digest(self.content)
class Conflict(RuntimeError): pass
class Unavailable(RuntimeError): pass

class DocsClient:
    """Endpoint is fixed by trusted test environment; never selected by model."""
    def __init__(self,url):
        require(re.fullmatch(r"http://127\.0\.0\.1:\d+",url) is not None,"loopback only")
        self.url=url
    def call(self,name,body=None,etag=None,key=None):
        require(name in {"ADR","STORY","DIAGRAM"},"unknown resource")
        headers={"Accept":"application/json"}
        if body is not None:
            headers.update({"Content-Type":"application/json","If-Match":etag,"Idempotency-Key":key})
        req=Request(self.url+"/documents/"+name,data=canonical(body) if body is not None else None,headers=headers)
        try:
            with urlopen(req,timeout=3) as r:
                return Document(name,r.headers["ETag"],json.loads(r.read()))
        except HTTPError as e:
            if e.code in (409,412): raise Conflict(f"{name} changed") from e
            raise Unavailable(f"{name}: HTTP {e.code}") from e
        except (URLError,TimeoutError) as e:
            raise Unavailable(name) from e
    def read(self,name): return self.call(name)
    def write(self,name,body,etag,key): return self.call(name,body,etag,key)

@dataclass(frozen=True)
class Plan:
    base:str
    builder:str
    allowed:tuple[str,...]
    docs:tuple[tuple[str,str,str],...]
    decisions:tuple[tuple[str,str],...]
    attempts:int=2
    @property
    def fingerprint(self):
        return digest({"base":self.base,"builder":self.builder,"allowed":self.allowed,"docs":self.docs,"decisions":self.decisions,"attempts":self.attempts})

REQUIRED={"duplicate","missing-account","amount","tenant","version"}
def research(repo,client,builder,paths,decisions,open_questions=()):
    require(not open_questions and set(decisions)==REQUIRED and all(isinstance(v,str) and v.strip() for v in decisions.values()),"unresolved requirements")
    require(clean(repo),"dirty baseline")
    require(builder=="fixture-builder","unknown builder")
    require(paths and len(paths)==len(set(paths)),"empty/duplicate scope")
    for p in paths:
        path=PurePosixPath(p)
        require(not path.is_absolute() and ".." not in path.parts and "\\" not in p and str(path)==p and p.startswith("src/main/"),"protected path")
    docs=tuple((d.name,d.etag,d.fingerprint) for d in (client.read(n) for n in ("ADR","STORY","DIAGRAM")))
    return Plan(head(repo),builder,tuple(sorted(paths)),docs,tuple(sorted(decisions.items())))
@dataclass(frozen=True)
class Approval:
    plan:str
    reviewer:str
def approve(plan,reviewer):
    require(reviewer=="fixture-reviewer" and reviewer!=plan.builder,"independent review required")
    return Approval(plan.fingerprint,reviewer)
def authorization(plan,approval):
    require(approval==Approval(plan.fingerprint,"fixture-reviewer") and approval.reviewer!=plan.builder,"unapproved plan")
def current(plan,client,names=None):
    for name,etag,fingerprint in plan.docs:
        if names is not None and name not in names:continue
        d=client.read(name)
        require(d.etag==etag and d.fingerprint==fingerprint,f"stale {name}")
def candidate(repo,client,plan,approval,attempt):
    authorization(plan,approval);require(type(attempt) is int and 1<=attempt<=plan.attempts<=2,"attempt budget")
    current(plan,client)
    require(clean(repo),"dirty candidate")
    sha=head(repo);require(sha!=plan.base,"no implementation")
    paths=changed(repo,plan.base,sha)
    require(paths and paths<=set(plan.allowed),"out-of-scope change")
    return sha

@dataclass(frozen=True)
class Evidence:
    plan:str
    candidate:str
    reviewer:str
    tests:tuple[str,...]
    passed:bool
    negative_control:bool
    track:str
REQUIRED_TESTS=("contract","duplicate","rollback","scope")
def promotion(plan,approval,sha,evidence):
    authorization(plan,approval)
    require(evidence.plan==plan.fingerprint and evidence.candidate==sha,"stale evidence")
    require(evidence.reviewer=="fixture-reviewer" and evidence.reviewer!=plan.builder,"nonindependent evidence")
    require(evidence.passed is True and evidence.negative_control is True and evidence.track=="PRODUCTION","prototype or failing evidence")
    require(evidence.tests==REQUIRED_TESTS,"missing acceptance evidence")
    return "ELIGIBLE_FOR_SYNC"

def sync(repo,client,plan,approval,sha,evidence):
    """Retry same operation after lost reply; partial state is explicit, never atomic."""
    promotion(plan,approval,sha,evidence)
    require(clean(repo) and head(repo)==sha and changed(repo,plan.base,sha)<=set(plan.allowed),"candidate changed")
    try:
        current(plan,client,{"ADR"})
    except ValueError:
        return "CONFLICT"
    baseline={name:etag for name,etag,_ in plan.docs}
    operation=digest({"plan":plan.fingerprint,"sha":sha})
    expected={name:{"candidate":sha,"plan":plan.fingerprint,"operation":operation,"resource":name,"status":"VERIFIED_CANDIDATE"} for name in ("STORY","DIAGRAM")}
    completed=[]
    for name in ("STORY","DIAGRAM"):
        try:
            current(plan,client,{"ADR"})
            # Simulator checks key before precondition: same operation replay returns original result.
            client.write(name,expected[name],baseline[name],operation+":"+name)
            require(client.read(name).content==expected[name],f"{name} readback mismatch")
            completed.append(name)
        except (ValueError,Conflict):
            return "PARTIAL_CONFLICT" if completed else "CONFLICT"
        except Unavailable:
            # Unknown outcome, including a committed write with lost response.
            return "PARTIAL_OR_UNKNOWN"
    try:
        current(plan,client,{"ADR"})
        require(all(client.read(n).content==expected[n] for n in completed),"changed after sync")
    except (ValueError,Conflict,Unavailable):
        return "PARTIAL_OR_UNKNOWN"
    return "SYNCED_FOR_INDEPENDENT_RELEASE_REVIEW"
