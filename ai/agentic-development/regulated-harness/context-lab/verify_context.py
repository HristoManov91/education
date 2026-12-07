"""Actual fixed Git/Maven commands, independent raw evidence, no LLM."""
import json, os, shutil, subprocess, sys, tempfile
from pathlib import Path
BASE=Path(__file__).resolve().parent;OUT=BASE/"target/evidence";OUT.mkdir(parents=True,exist_ok=True)
def require(ok,msg):
    if not ok:raise AssertionError(msg)
def run(cmd,cwd,env,timeout=180):
    p=subprocess.run([str(x) for x in cmd],cwd=cwd,env=env,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=timeout)
    return p.returncode,p.stdout
def good(cmd,cwd,env):
    code,data=run(cmd,cwd,env);require(code==0,data.decode(errors="replace"));return data
def select_output(raw_code,raw,compact_code,compact,marker=None):
    """A filtered presentation must never obscure a failing diagnostic."""
    require(raw_code==compact_code,"exit drift")
    if marker:require(marker in raw,"missing raw diagnostic")
    fallback=raw_code!=0 and (marker is None or marker not in compact)
    return (raw if fallback else compact),fallback

def compare(name,plain,wrapped,cwd,env,expected_failure=False,marker=None):
    raw_code,raw=run(plain,cwd,env);compact_code,compact=run(wrapped,cwd,env)
    (OUT/(name+"-raw.log")).write_bytes(raw);(OUT/(name+"-rtk.log")).write_bytes(compact)
    require((raw_code!=0)==expected_failure,f"unexpected raw exit {name}: {raw_code}")
    require(raw_code==compact_code,f"exit drift {name}: {raw_code} {compact_code}")
    if marker:require(marker in raw,f"missing raw diagnostic {name}")
    presented,fallback=select_output(raw_code,raw,compact_code,compact,marker)
    if marker and expected_failure:require(marker in presented,"diagnostic lost")
    (OUT/(name+"-presented.log")).write_bytes(presented)
    row={"name":name,"rawBytes":len(raw),"filteredBytes":len(compact),"presentedBytes":len(presented),"exit":raw_code,
         "fallback":fallback,"markerInFiltered":None if marker is None else marker in compact}
    print("RHE_RTK_CASE",json.dumps(row),flush=True);return row
with tempfile.TemporaryDirectory() as tmp:
    temp=Path(tmp);rtk=Path(sys.argv[1]).resolve(strict=True)
    home=temp/"home";home.mkdir()
    env=dict(os.environ,HOME=str(home),XDG_CONFIG_HOME=str(home/"config"),XDG_DATA_HOME=str(home/"data"),
             XDG_CACHE_HOME=str(home/"cache"),NO_COLOR="1",TERM="dumb")
    # Keep Maven dependency cache from the runner while isolating RTK home.
    m2=Path(os.environ["HOME"])/".m2/repository"
    version=good([rtk,"--version"],temp,env).decode()
    require("1.3.0" in version,version);print("RHE_RTK_VERSION",version.strip(),flush=True)
    g=temp/"git";g.mkdir();good(["git","init","-q"],g,env)
    good(["git","config","user.name","Fixture"],g,env);good(["git","config","user.email","fixture@example.invalid"],g,env)
    for i in range(60):
        name=f"synthetic-long-directory/fixture-entry-{i:03}.txt";p=g/name;p.parent.mkdir(exist_ok=True);p.write_text("before\n")
    good(["git","add","."],g,env);good(["git","commit","-qm","fixture"],g,env)
    for p in (g/"synthetic-long-directory").glob("*.txt"):p.write_text("after\n")
    rows=[compare("git-status",["git","status"],[rtk,"git","status"],g,env)]
    p=temp/"maven";shutil.copytree(BASE.parent/"rewrite-lab/project",p,ignore=shutil.ignore_patterns("target"))
    args=["-B","--no-transfer-progress","-Dstyle.color=never",f"-Dmaven.repo.local={m2}","test"]
    good(["mvn",*args],p,env)
    rows.append(compare("maven-success",["mvn",*args],[rtk,"mvn",*args],p,env))
    source=p/"src/main/java/edu/rhe/AccountLabel.java"
    old=source.read_text();require('return id + ":" + opened;' in old,"missing fixture")
    source.write_text(old.replace('return id + ":" + opened;','return "wrong";'))
    rows.append(compare("maven-failure",["mvn",*args],[rtk,"mvn",*args],p,env,True,b"exactLabelContract"))
    # Controlled negative test: remove a diagnostic from a COPY of the actual
    # failed command's captured filtered output. Do not claim RTK lost it.
    marker=b"exactLabelContract";raw=(OUT/"maven-failure-raw.log").read_bytes()
    compact=(OUT/"maven-failure-rtk.log").read_bytes()
    omitted=compact.replace(marker,b"[omitted by negative-control fixture]")
    require(marker in raw and marker not in omitted,"invalid omission fixture")
    failed_exit=rows[-1]["exit"];require(failed_exit!=0,"expected failed command")
    presented,fallback=select_output(failed_exit,raw,failed_exit,omitted,marker)
    require(fallback and presented==raw and marker in presented,"raw fallback not enforced")
    require(select_output(failed_exit,raw,failed_exit,compact,marker)==
            ((compact,False) if marker in compact else (raw,True)),"normal presentation drift")
    try:
        select_output(failed_exit,raw,0,omitted,marker)
    except AssertionError as exc:
        require(str(exc)=="exit drift","wrong exit-mismatch rejection")
    else:
        raise AssertionError("exit mismatch accepted")
    (OUT/"diagnostic-omission-fixture.log").write_bytes(omitted)
    (OUT/"diagnostic-fallback-presented.log").write_bytes(presented)
    negative={"syntheticOmission":True,"fallback":fallback,"rawExact":presented==raw,
              "markerRestored":marker in presented,"exitMismatchRejected":True}
    print("RHE_RTK_DIAGNOSTIC_NEGATIVE_PASS",json.dumps(negative),flush=True)
    require(any(r["filteredBytes"]<r["rawBytes"] for r in rows),"no observed compact output")
    evidence={"goal":"account lifecycle","scope":["account","investment"],"invariants":["idempotency","scope","rollback"]}
    context=json.dumps(evidence,sort_keys=True)
    relay=[{"from":a,"to":b,"context":context,"handoff":f"reviewed step {i}"} for i,(a,b) in enumerate(zip(["main","backend","qa","devops"],["backend","qa","devops","main"]))]
    focused=[{"task":"independent acceptance review","scope":"event contract"},{"result":"findings","evidence":"contract/negative-control"}]
    counts={"roleRelayBytes":len(json.dumps(relay).encode()),"focusedBytes":len(json.dumps(focused).encode())}
    require(counts["roleRelayBytes"]>counts["focusedBytes"],"fixture accounting")
    (OUT/"summary.json").write_text(json.dumps({"rtkVersion":version.strip(),"cases":rows,"diagnosticNegativeControl":negative,"syntheticHandoff":counts},indent=2))
    print("RHE_CONTEXT_PASS",json.dumps(counts),flush=True)
