"""Real Maven plugin; operate only on temporary source copy."""
import hashlib, json, shutil, subprocess, tempfile
from pathlib import Path
import xml.etree.ElementTree as ET
BASE=Path(__file__).resolve().parent
OUT=BASE/"target/evidence"
OUT.mkdir(parents=True,exist_ok=True)
POM_NS={"m":"http://maven.apache.org/POM/4.0.0"}
SRC="src/main/java/edu/rhe/AccountLabel.java";TEST="src/test/java/edu/rhe/IdiomsTest.java"
EXPECTED_TESTS={"exactLabelContract","exactlyOnePublicationAndNoUnexpectedPublication","containerHostAdapterUsesMockedContainerState"}
def require(ok,msg):
    if not ok:raise AssertionError(msg)
def mvn(project,name,*args,failure=None):
    cmd=["mvn","-B","--no-transfer-progress","-Dstyle.color=never",*args]
    p=subprocess.run(cmd,cwd=project,text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=420)
    (OUT/(name+".log")).write_text(p.stdout)
    if failure:
        require(p.returncode!=0 and all(x in p.stdout for x in failure),p.stdout[-8000:])
    else:require(p.returncode==0,p.stdout[-12000:])
    print("RHE_MAVEN",name,"rc",p.returncode,flush=True)
    return p.stdout
def snap(p):
    return {str(x.relative_to(p)):hashlib.sha256(x.read_bytes()).hexdigest() for x in p.rglob("*")
            if x.is_file() and "target" not in x.relative_to(p).parts}
def reports(p,name):
    report=p/"target/surefire-reports/TEST-edu.rhe.IdiomsTest.xml"
    root=ET.parse(report).getroot()
    require(int(root.attrib["tests"])==3 and all(int(root.attrib.get(x,"0"))==0 for x in ("failures","errors","skipped")),"bad suite")
    require({c.attrib["name"] for c in root.findall("testcase")}==EXPECTED_TESTS,"missing named test")
    require(all(not any(c.find(t) is not None for t in ("failure","error","skipped")) for c in root.findall("testcase")),"bad case")
    shutil.copy(report,OUT/(name+".xml"))
def check_effective(project):
    mvn(project,"effective-pom","help:effective-pom","-Doutput=target/effective.xml")
    root=ET.parse(project/"target/effective.xml").getroot()
    require(root.findtext("m:properties/m:maven.compiler.release",namespaces=POM_NS)=="25","wrong release")
    require(root.findtext("m:properties/m:fixture.documentation.phase",namespaces=POM_NS)=="reviewed","wrong marker")
    shutil.copy(project/"target/effective.xml",OUT/"effective.xml")
with tempfile.TemporaryDirectory() as d:
    p=Path(d)/"project";shutil.copytree(BASE/"project",p,ignore=shutil.ignore_patterns("target"))
    initial=snap(p)
    mvn(p,"baseline","clean","test");reports(p,"before")
    mvn(p,"dry-run-before","rewrite:dryRun")
    require(snap(p)==initial,"dryRun modified source")
    patch=p/"target/rewrite/rewrite.patch"
    require(patch.is_file() and patch.stat().st_size>0,"missing dry-run patch")
    shutil.copy(patch,OUT/"approved.patch")
    mvn(p,"apply","rewrite:run")
    after=snap(p)
    require(set(after)==set(initial),"file set changed")
    changed={k for k in initial if initial[k]!=after[k]}
    require(changed=={SRC,TEST,"pom.xml"},f"unexpected changes: {changed}")
    src=(p/SRC).read_text();test=(p/TEST).read_text()
    require("import java.time.LocalDate;" in src and "java.time.LocalDate opened" not in src,"FQN recipe did not run")
    require("times(1)" not in test and "times(0)" not in test and "never()" in test,"Mockito recipe did not run")
    require("assertThat(" in test and ".isNotEqualTo(" in test and "assertNotEquals(" not in test,"AssertJ recipe did not run")
    require("getContainerIpAddress()" not in test and "getHost()" in test,"Testcontainers recipe did not run")
    mvn(p,"after","clean","test");reports(p,"after")
    check_effective(p)
    mvn(p,"apply-again","rewrite:run")
    require(snap(p)==after,"non-idempotent recipe")
    mvn(p,"dry-run-after","rewrite:dryRun","-Drewrite.failOnDryRunResults=true")
    require(snap(p)==after,"dryRun modified source after apply")
    mvn(p,"release-drift","validate","-Dmaven.compiler.release=17",failure=("RequireProperty","RHE_RELEASE_MUST_BE_25"))
    mvn(p,"skip-tests","validate","-DskipTests=true",failure=("RequireProperty","RHE_TESTS_MUST_RUN"))
    pom=p/"pom.xml";original=pom.read_text()
    needle="</dependencies>"
    require(needle in original,"missing dependencies")
    pom.write_text(original.replace(needle,"<dependency><groupId>org.opentest4j</groupId><artifactId>opentest4j</artifactId><version>1.3.0</version><scope>test</scope></dependency>"+needle,1))
    mvn(p,"unapproved-dependency","validate",failure=("BannedDependencies","RHE_UNAPPROVED_DIRECT_DEPENDENCY","opentest4j"))
    pom.write_text(original)
    old=(p/SRC).read_text();require('return id + ":" + opened;' in old,"unexpected source")
    (p/SRC).write_text(old.replace('return id + ":" + opened;','return "wrong";'))
    mvn(p,"behavior-negative","test",failure=("exactLabelContract","expected: <A1:2026-12-07> but was: <wrong>"))
    (p/SRC).write_text(old)
    require(snap(p)==after,"test variant not restored")
    (OUT/"summary.json").write_text(json.dumps({"changed":sorted(changed),"recipes":5,"namedTestsBefore":3,"namedTestsAfter":3,
        "idempotent":True,"negativeControls":4,"plugin":"6.46.0","core":"8.89.0","testingRecipes":"3.44.0"},indent=2))
    print("RHE_REWRITE_PASS five_recipes three_named_tests_before_after idempotent four_negative_controls",flush=True)
