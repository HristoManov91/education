"""Migrate only a disposable copy. No inference, real user repo, or production DB."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
from urllib.parse import urlsplit, unquote
import uuid
import xml.etree.ElementTree as ET
import psycopg
from psycopg import sql
from migration_graph import inventory, waves, ready, assert_era

HERE = Path(__file__).resolve().parent
MODULES = ["shared","claims-app","audit-app"]
OLD = "1.0.0-legacy"
NEW = "2.0.0-jakarta"
RECIPE = "education.migration.JpaNamespace"
CHANGES = {
    "shared/src/main/java/edu/migration/shared/Claim.java",
    "shared/src/main/java/edu/migration/shared/ClaimAccess.java",
    "claims-app/src/main/java/edu/migration/claims/ClaimService.java",
    "audit-app/src/main/java/edu/migration/audit/AuditBoundary.java",
}
POMS = {"pom.xml", *(m+"/pom.xml" for m in MODULES)}
TESTS = {
    "claims-app": ("edu.migration.claims.ClaimHttpTest", {"independentHttpAndPersistedRows","rejectedInputAndRollbackLeaveNoRows"}),
    "audit-app": ("edu.migration.audit.AuditBoundaryTest", {"consumerAndSharedLibraryExposeSameNamespace"}),
}

def require(ok, message):
    if not ok: raise AssertionError(message)

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def snapshot(project):
    return {p.relative_to(project).as_posix():sha(p) for p in project.rglob("*")
            if p.is_file() and not {".git","target"} & set(p.relative_to(project).parts)}

def changed(a,b):
    require(set(a)==set(b),"source roster changed")
    return {p for p in a if a[p]!=b[p]}

def environment(home):
    home=Path(home).resolve()
    require((home/"bin/java").is_file(),f"missing JDK: {home}")
    return {**os.environ,"JAVA_HOME":str(home),"PATH":str(home/"bin")+os.pathsep+os.environ["PATH"]}

class Run:
    def __init__(self,out,work,m2):
        self.out,self.work,self.m2=out,work,m2
        self.j8=environment(os.environ["JDK8_HOME"])
        self.j21=environment(os.environ["JDK21_HOME"])
        self.events=[]
        self.run_id=uuid.uuid4().hex[:12]
        self.dsn=os.environ["MIG_DB_DSN"]
        u=urlsplit(self.dsn)
        # A narrowly scoped teaching database, not an arbitrary supplied DB.
        require(u.scheme=="postgresql" and u.hostname=="127.0.0.1" and u.path=="/education"
                and u.username=="education" and u.port==5432 and not u.query and not u.fragment,
                "use isolated loopback education database")
        self.base_db={"MIG_DB_USER":unquote(u.username),"MIG_DB_PASSWORD":unquote(u.password or "")}
        self.jdbc="jdbc:postgresql://127.0.0.1:5432/education?currentSchema="
        with psycopg.connect(self.dsn) as c:
            version=c.execute("select version()").fetchone()[0]
            require("PostgreSQL 17." in version,version)
            (self.out/"postgres-version.txt").write_text(version+"\n")
    def command(self,name,cmd,env=None,negative=()):
        p=subprocess.run(cmd,cwd=self.work,env=env,text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=420)
        (self.out/(name+".log")).write_text(p.stdout)
        if negative:
            require(p.returncode!=0 and all(s in p.stdout for s in negative),name+"\n"+p.stdout[-8000:])
        else:
            require(p.returncode==0,name+"\n"+p.stdout[-10000:])
        self.events.append({"phase":name,"exit":p.returncode,"expected_failure":bool(negative),"log_sha256":sha(self.out/(name+".log"))})
        self.save()
        print("MIG36_STEP",name,p.returncode,flush=True)
        return p.stdout
    def save(self):
        (self.out/"audit.json").write_text(json.dumps(self.events,indent=2)+"\n")
    def mvn(self,name,jdk,*args,extra=None):
        env={**jdk,**(extra or {})}
        return self.command(name,["mvn","-B","--no-transfer-progress","-Dstyle.color=never",
                                  "-Dmaven.repo.local="+str(self.m2),*args],env)
    def db(self,phase):
        # Create new schemas, never drop or modify existing schemas.
        name="mig_"+self.run_id+"_"+phase
        with psycopg.connect(self.dsn) as c:
            c.execute(sql.SQL("CREATE SCHEMA {}").format(sql.Identifier(name)))
            c.execute(sql.SQL("SET LOCAL search_path TO {}").format(sql.Identifier(name)))
            for statement in (HERE/"schema.sql").read_text().split(";"):
                if statement.strip(): c.execute(statement)
        return {**self.base_db,"MIG_DB_URL":self.jdbc+name}
    def suite(self,name,jdk):
        self.mvn(name,jdk,"clean","install",extra=self.db(name))
        for module,(cls,expected) in TESTS.items():
            src=self.work/module/"target/surefire-reports"/("TEST-"+cls+".xml")
            root=ET.parse(src).getroot()
            rows=root.findall("testcase")
            require(len(rows)==len(expected) and {r.attrib["name"] for r in rows}==expected,"test roster")
            require(all(not any(r.find(t) is not None for t in ("failure","error","skipped")) for r in rows),"bad test")
            shutil.copyfile(src,self.out/(name+"-"+module+".xml"))
        report=self.work/"claims-app/target/parity.json"
        value=json.loads(report.read_text())
        require(len(value)==7,"missing parity rows")
        shutil.copyfile(report,self.out/(name+"-parity.json"))
        return value
    def coexistence_probe(self,name,jdk,mode,db):
        output=self.mvn(name,jdk,"-pl","claims-app","-am","test",
                        "-Dtest=CoexistenceProbe","-Dsurefire.failIfNoSpecifiedTests=false",
                        "-Dmigration.probe="+mode,extra=db)
        require("MIG36_COEXISTENCE_"+mode.upper() in output,"probe output absent")
        src=self.work/"claims-app/target/surefire-reports/TEST-edu.migration.claims.CoexistenceProbe.xml"
        rows=ET.parse(src).getroot().findall("testcase")
        require(len(rows)==1 and rows[0].attrib["name"]=="newWriterAndOldReader"
                and not any(rows[0].find(t) is not None for t in ("failure","error","skipped")),"probe test missing or failed")
        shutil.copyfile(src,self.out/(name+".xml"))

    def tree(self,name,jdk,version,jpa,hg,hv,driver):
        self.mvn(name,jdk,"org.apache.maven.plugins:maven-dependency-plugin:3.9.0:tree",
                 "-DoutputType=json","-DoutputFile=target/dependency-tree.json")
        paths=[self.work/m/"target/dependency-tree.json" for m in MODULES]
        report=inventory(paths,MODULES)
        assert_era(report,version,jpa,hg,hv,driver)
        for module,p in zip(MODULES,paths):
            shutil.copyfile(p,self.out/(name+"-"+module+".json"))
        (self.out/(name+"-inventory.json")).write_text(json.dumps(report,indent=2)+"\n")
        return report
    def git(self,name,*args):
        return self.command(name,["git",*args])
    def rewrite(self,name,goal,*flags):
        return self.mvn(name,self.j21,"org.openrewrite.maven:rewrite-maven-plugin:6.46.0:"+goal,
                        "-Drewrite.activeRecipes="+RECIPE,
                        "-Drewrite.configLocation="+str(self.work/"rewrite.yml"),*flags)
    def cross_era(self):
        jar=lambda ver:self.m2/"edu/migration/shared"/ver/("shared-"+ver+".jar")
        jpa=lambda ver:self.m2/"jakarta/persistence/jakarta.persistence-api"/ver/("jakarta.persistence-api-"+ver+".jar")
        old,modern,javax,jakarta=jar(OLD),jar(NEW),jpa("2.2.3"),jpa("3.1.0")
        require(all(p.is_file() for p in (old,modern,javax,jakarta)),"artifact missing")
        self.command("legacy-artifact-compile",["javac","-cp",os.pathsep.join(map(str,[old,javax])),
                      "-d",str(self.out/"compile-legacy"),str(HERE/"CrossEra.java")],self.j21)
        self.command("mixed-era-rejected",["javac","-cp",os.pathsep.join(map(str,[modern,javax,jakarta])),
                      "-d",str(self.out/"compile-mixed"),str(HERE/"CrossEra.java")],self.j21,
                      negative=("incompatible types","javax.persistence.EntityManager","jakarta.persistence.EntityManager"))
        source=self.work/"target/CrossEra.java"
        source.write_text((HERE/"CrossEra.java").read_text().replace("javax.persistence","jakarta.persistence"))
        self.command("modern-artifact-compile",["javac","-cp",os.pathsep.join(map(str,[modern,jakarta])),
                      "-d",str(self.out/"compile-modern"),str(source)],self.j21)
        se=self.work/"target/JavaSeNamespaces.java"
        se.write_text((self.work/"shared/src/main/java/edu/migration/shared/JavaSeNamespaces.java").read_text().replace("javax.","jakarta."))
        self.command("blanket-javax-rejected",["javac","-d",str(self.out/"compile-bad-se"),str(se)],self.j21,
                      negative=("package jakarta.crypto does not exist",))
        return {"legacy":sha(old),"modern":sha(modern),"legacy_jpa":sha(javax),"modern_jpa":sha(jakarta)}
    def execute(self):
        require("1.8.0" in self.command("java8",["java","-version"],self.j8),"legacy runtime not Java 8")
        require('version "21.' in self.command("java21",["java","-version"],self.j21),"target runtime not Java 21")
        self.git("git-init","init","-b","main")
        self.git("git-user","config","user.name","Education migration lab")
        self.git("git-email","config","user.email","migration@example.invalid")
        self.git("git-add-baseline","add",".")
        self.git("git-commit-baseline","commit","-m","Frozen legacy fixture")
        initial=snapshot(self.work)
        baseline_head=self.git("baseline-revision","rev-parse","HEAD").strip()
        baseline=self.suite("legacy",self.j8)
        old=self.tree("legacy-tree",self.j8,OLD,"2.2.3","org.hibernate","5.6.15.Final","42.3.8")
        graph={m:r["requires"] for m,r in old.items()}
        plan=waves(graph)
        require(plan==[["shared"],["audit-app","claims-app"]] and not ready(graph,"claims-app",[]),"incorrect plan")
        (self.out/"migration-plan.json").write_text(json.dumps({"baseline":baseline_head,"graph":graph,"waves":plan,
            "blocker":"shared must publish Jakarta artifact before consumer migration"},indent=2)+"\n")
        # Run on the old resolvable classpath; only afterward change dependency baseline.
        self.rewrite("namespace-dry-run","dryRun")
        require(snapshot(self.work)==initial,"dryRun modified sources")
        patches=sorted(self.work.rglob("rewrite.patch"))
        require(patches and any(p.stat().st_size>0 for p in patches),"missing dry-run patch")
        (self.out/"namespace.patch").write_text("\n".join(p.read_text() for p in patches))
        self.rewrite("namespace-apply","run")
        require(changed(initial,snapshot(self.work))==CHANGES,"unexpected rewrite paths")
        for path in CHANGES:
            s=(self.work/path).read_text()
            require("import jakarta.persistence." in s and "import javax.persistence." not in s,path)
        for path in sorted(POMS):
            file=self.work/path
            s=file.read_text().replace(OLD,NEW)
            if path=="pom.xml":
                s=s.replace("<version>2.7.18</version>","<version>3.5.16</version>").replace("<java.version>8</java.version>","<java.version>21</java.version>").replace("<migration.namespace>javax.persistence</migration.namespace>","<migration.namespace>jakarta.persistence</migration.namespace>")
            file.write_text(s)
        migrated=snapshot(self.work)
        require(changed(initial,migrated)==CHANGES|POMS,"unexpected source or test mutation")
        self.git("migration-diff","diff","--stat")
        self.git("migration-patch","diff","--")
        # The shared artifact family is a separate sidetrack. Do not advance consumers before publication.
        self.mvn("publish-shared",self.j21,"-pl","shared","-am","clean","install")
        shared_artifact=self.m2/"edu/migration/shared"/NEW/("shared-"+NEW+".jar")
        require(shared_artifact.is_file(),"shared publication missing")
        approved={"shared"}
        require(all(ready(graph,n,approved) for n in ("claims-app","audit-app")),"blocked consumer")
        target=self.suite("modern",self.j21)
        require(target==baseline,"normalized HTTP + SQL parity differs")
        current=self.tree("modern-tree",self.j21,NEW,"3.1.0","org.hibernate.orm","6.6.53.Final","42.7.11")
        require({m:r["requires"] for m,r in current.items()}==graph,"dependency topology changed")
        coexistence=self.db("coexistence")
        self.coexistence_probe("modern-writer",self.j21,"write",coexistence)
        self.rewrite("namespace-second-apply","run")
        require(snapshot(self.work)==migrated,"recipe is not idempotent")
        self.rewrite("namespace-clean-dry-run","dryRun","-Drewrite.failOnDryRunResults=true")
        require(snapshot(self.work)==migrated,"dry run mutated source")
        artifacts=self.cross_era()
        self.git("git-add-migration","add",".")
        self.git("git-commit-migration","commit","-m","Reviewed fixture migration")
        modern_head=self.git("modern-revision","rev-parse","HEAD").strip()
        self.git("git-revert","revert","--no-edit",modern_head)
        require(snapshot(self.work)==initial,"revert did not restore exact source")
        restored=self.suite("rollback",self.j8)
        require(restored==baseline,"rollback behavior differs")
        self.coexistence_probe("reverted-legacy-reader",self.j8,"read",coexistence)
        self.git("git-bundle","bundle","create",str(self.out/"portfolio.bundle"),"--all")
        summary={"legacy_revision":baseline_head,"modern_revision":modern_head,"changed_paths":sorted(CHANGES|POMS),
                 "waves":plan,"parity_rows":len(baseline),"named_tests_each_era":3,"rollback":True,
                 "modern_write_legacy_read":True,"rewrite_idempotent":True,"mixed_era_negative":True,"blanket_replace_negative":True,
                 "artifact_sha256":artifacts,"source_only_scope":"fixture; no production DB rollback"}
        (self.out/"summary.json").write_text(json.dumps(summary,indent=2)+"\n")
        print("AI_S36_PORTFOLIO_PASS",json.dumps(summary),flush=True)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out",type=Path,required=True)
    parser.add_argument("--maven-repo",type=Path,required=True)
    args=parser.parse_args()
    out=args.out.resolve();out.mkdir(parents=True,exist_ok=False)
    m2=args.maven_repo.resolve();m2.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="education-migration-") as d:
        work=Path(d)/"portfolio"
        shutil.copytree(HERE/"portfolio",work,ignore=shutil.ignore_patterns("target",".git"))
        Run(out,work,m2).execute()
if __name__=="__main__":main()
