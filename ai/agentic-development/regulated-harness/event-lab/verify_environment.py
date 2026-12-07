"""Actual Docker Compose readiness and outside-in JDBC acceptance, scoped cleanup."""
import json, os, re, subprocess, uuid
from pathlib import Path
import xml.etree.ElementTree as ET
BASE=Path(__file__).resolve().parent
OUT=BASE.parent/"environment-evidence";OUT.mkdir(parents=True,exist_ok=True)
def require(ok,msg):
    if not ok:raise AssertionError(msg)
def run(cmd,name,env=None,timeout=120,expected=None):
    p=subprocess.run(cmd,cwd=BASE,env=env,text=True,capture_output=True,timeout=timeout)
    (OUT/(name+".log")).write_text(p.stdout+"\n--- STDERR ---\n"+p.stderr)
    if expected is not None:require((p.returncode==0)==expected,(p.stdout+p.stderr)[-10000:])
    return p
def verify_reports(folder,cls,expected):
    p=BASE/"target"/folder/("TEST-bg.hristomanov.education.rhe."+cls+".xml")
    root=ET.parse(p).getroot();cases=root.findall("testcase")
    require(len(cases)==len(expected) and int(root.attrib["tests"])==len(expected),"test count")
    require(all(int(root.attrib.get(k,"0"))==0 for k in ("failures","errors","skipped")),"suite failed")
    require({c.attrib["name"] for c in cases}==expected and all(not any(c.find(t) is not None for t in ("failure","error","skipped")) for c in cases),"inventory drift")
project="rhe-"+uuid.uuid4().hex[:12]
cmd=["docker","compose","-f",str(BASE/"compose.yml"),"-p",project]
def compose(profile,name,*args,**kwargs):return run([*cmd,"--profile",profile,*args],name,**kwargs)
def cleanup():
    run([*cmd,"--profile","*","down","-v","--remove-orphans"],"cleanup",expected=True)
    for resource,command in [("containers",["docker","ps","-aq"]),("networks",["docker","network","ls","-q"]),("volumes",["docker","volume","ls","-q"])]:
        p=run([*command,"--filter","label=com.docker.compose.project="+project],"cleanup-"+resource,expected=True)
        require(not p.stdout.strip(),"leaked "+resource+": "+p.stdout)
try:
    compose("healthy","healthy-up","up","-d","--wait","--wait-timeout","45",expected=True,timeout=150)
    port=compose("healthy","port","port","db","5432",expected=True).stdout.strip()
    require(re.fullmatch(r"127\.0\.0\.1:\d+",port),port)
    cid=compose("healthy","healthy-id","ps","-q","db",expected=True).stdout.strip()
    require(re.fullmatch(r"[a-f0-9]{64}",cid),"invalid container ID: "+cid)
    health=run(["docker","inspect","--format","{{.State.Health.Status}}",cid],"healthy-status",expected=True)
    require(health.stdout.strip()=="healthy",health.stdout)
    compose("healthy","schema-ready","exec","-T","db","psql","-U","rhe","-d","rhe","-v","ON_ERROR_STOP=1","-c","SELECT count(*) FROM rhe_inbox",expected=True)
    env=dict(os.environ,RHE_DB_URL="jdbc:postgresql://"+port+"/rhe")
    run(["mvn","-B","--no-transfer-progress","-Dstyle.color=never","clean","verify"],"event-tests",env=env,timeout=300,expected=True)
    verify_reports("surefire-reports","EventContractTest",{"explicitWireContractAndPositiveIntegerCents","invalidVersionTypeAmountAndUnknownOrDuplicateFieldsRejected","scopeComesFromTrustedIngressNotEventText"})
    verify_reports("failsafe-reports","BankEventIT",{"actualOutsideInAccountThenInvestmentAndReplay","conflictingPayloadWithSameIdentityCannotChangeEffect","missingAccountRollsBackInboxThenLegitimateRetryWorks","invalidAndForeignEventsHaveNoEffectAndTenantIdsAreIndependent","concurrentDuplicateCommitsEffectOnlyOnce","duplicateAccountDifferentEventRollsBackNewInboxClaim"})
    require("RHE_PG_DUPLICATE_EFFECT_ONCE" in (OUT/"event-tests.log").read_text(),"missing concurrent evidence")
    print("RHE_COMPOSE_HEALTHY_AND_9_NAMED_JAVA_TESTS_PASS",flush=True)
    compose("healthy","healthy-down","down","-v",expected=True)
    compose("negative","negative-up","up","-d","--wait","--wait-timeout","20",expected=False,timeout=120)
    cid=compose("negative","negative-id","ps","-a","-q","unhealthy",expected=True).stdout.strip()
    require(re.fullmatch(r"[a-f0-9]{64}",cid),"negative container missing or invalid ID")
    detail=run(["docker","inspect","--format","{{json .State.Health}}",cid],"negative-health",expected=True)
    parsed=json.loads(detail.stdout)
    require(parsed["Status"]=="unhealthy" and any("RHE_INTENTIONAL_HEALTH_FAILURE" in x["Output"] for x in parsed["Log"]),detail.stdout)
    print("RHE_COMPOSE_UNHEALTHY_BLOCKED: inspect healthcheck log, fix profile, do not run tests",flush=True)
finally:
    cleanup()
print("RHE_COMPOSE_SCOPED_CLEANUP_PASS",flush=True)
