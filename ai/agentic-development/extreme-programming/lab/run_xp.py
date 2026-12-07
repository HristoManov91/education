"""Run real Maven/JUnit variants and disposable Git integration/revert scenarios."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import os

LAB=Path(__file__).resolve().parent
def require(ok,msg):
    if not ok: raise RuntimeError(msg)

def write(repo,path,content):
    p=repo/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(content)

def java(repo,name,body,test=False):
    base="src/test/java/edu/xp/" if test else "src/main/java/edu/xp/"
    write(repo,base+name+".java","package edu.xp;\n"+body+"\n")

def digest_tests(repo):
    return {p.relative_to(repo).as_posix():hashlib.sha256(p.read_bytes()).hexdigest()
            for p in sorted((repo/"src/test").rglob("*.java"))}

def setup(repo):
    repo.mkdir()
    shutil.copyfile(LAB/"java/pom.xml",repo/"pom.xml")
    write(repo,".gitignore","target/\n")

def git(repo,*args):
    return subprocess.check_output(["git","-C",str(repo),*args],stderr=subprocess.STDOUT).decode().strip()

def init(repo):
    git(repo,"init","-qb","main");git(repo,"config","user.name","XP fixture")
    git(repo,"config","user.email","xp@example.invalid")

def commit(repo,label):
    git(repo,"add","-A");git(repo,"commit","-qm",label)
    return git(repo,"rev-parse","HEAD")

def run(repo,out,label,expected_failure=None,expected_test=None):
    # clean removes stale test reports before actual execution
    p=subprocess.run(["mvn","-B","--no-transfer-progress","clean","test"],cwd=repo,
                     text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=240)
    (out/(label+".log")).write_text(p.stdout)
    reports=list((repo/"target/surefire-reports").glob("TEST-*.xml"))
    require(bool(reports),label+": no actual test XML; not a valid RED")
    failures=[]; errors=[]; skipped=[]; names=[]
    dest=out/label;dest.mkdir()
    for report in reports:
        shutil.copyfile(report,dest/report.name)
        for t in ET.parse(report).getroot().findall("testcase"):
            name=t.get("name");names.append(name)
            if t.find("error") is not None:errors.append(name)
            if t.find("skipped") is not None:skipped.append(name)
            if t.find("failure") is not None:
                failure=t.find("failure")
                failures.append((name,failure.get("type"),failure.get("message","")))
    require(names and not errors and not skipped,label+": missing/error/skipped test")
    if expected_failure:
        require(p.returncode!=0 and len(failures)==1,label+": expected exactly one assertion failure")
        name,kind,msg=failures[0]
        require(name==expected_failure[0] and kind=="org.opentest4j.AssertionFailedError"
                and expected_failure[1] in msg,label+": wrong RED reason "+str(failures))
    else:
        require(p.returncode==0 and not failures,label+": expected GREEN "+p.stdout[-1500:])
    if expected_test:
        require(expected_test in names,label+": named independent test not executed")
    return {"exit":p.returncode,"tests":names,"failures":failures}

IMPORT="import org.junit.jupiter.api.Test;\nimport static org.junit.jupiter.api.Assertions.*;\n"

def behavior(repo,out):
    setup(repo)
    wrong="public class Fee { public static int fee(int n) { return n <= 1000 ? 100 : 0; } }"
    java(repo,"Fee",wrong)
    java(repo,"WeakTest",IMPORT+"class WeakTest { @Test void mirrorsImplementation(){ assertEquals(100,Fee.fee(1000)); } }",True)
    result={"false_green":run(repo,out,"false-green",expected_test="mirrorsImplementation")}
    (repo/"src/test/java/edu/xp/WeakTest.java").unlink()
    java(repo,"BehaviorTest",IMPORT+"""class BehaviorTest {
      @Test void boundary(){ assertEquals(100,Fee.fee(999)); assertEquals(0,Fee.fee(1000),"free threshold"); }
      @Test void above(){ assertEquals(0,Fee.fee(1001)); }
    }""",True)
    frozen=digest_tests(repo)
    result["red"]=run(repo,out,"behavior-red",("boundary","free threshold"),"boundary")
    java(repo,"Fee","public class Fee { public static int fee(int n){ return n < 1000 ? 100 : 0; } }")
    result["green"]=run(repo,out,"behavior-green",expected_test="boundary")
    java(repo,"Fee","public class Fee { private static final int FREE_THRESHOLD=1000; public static int fee(int n){ return eligible(n)?0:100; } private static boolean eligible(int n){return n>=FREE_THRESHOLD;} }")
    result["refactor"]=run(repo,out,"behavior-refactor",expected_test="boundary")
    require(digest_tests(repo)==frozen,"independent tests changed")
    result["frozen_tests"]=frozen
    return result

def integration(repo,out):
    setup(repo);init(repo)
    java(repo,"First","public class First { public static int discount(){ return 5; } }")
    java(repo,"Second","public class Second { public static int discount(){ return 5; } }")
    java(repo,"Total","public class Total { public static int discount(){return First.discount()+Second.discount();} }")
    java(repo,"IntegrationTest",IMPORT+"class IntegrationTest { @Test void totalCap(){assertTrue(Total.discount()<=20,\"combined cap exceeded\"); assertTrue(Total.discount()>=0); } }",True)
    frozen=digest_tests(repo)
    base=commit(repo,"baseline")
    result={"base":base,"base_test":run(repo,out,"integration-base",expected_test="totalCap")}
    git(repo,"checkout","-qb","a",base)
    java(repo,"First","public class First { public static int discount(){ return 15; } }")
    a=commit(repo,"first policy")
    result["a"]={"head":a,"test":run(repo,out,"branch-a",expected_test="totalCap")}
    git(repo,"checkout","-qb","b",base)
    java(repo,"Second","public class Second { public static int discount(){ return 15; } }")
    b=commit(repo,"second policy")
    result["b"]={"head":b,"test":run(repo,out,"branch-b",expected_test="totalCap")}
    git(repo,"checkout","a")
    git(repo,"merge","--no-ff","--no-edit","b")
    merged=git(repo,"rev-parse","HEAD")
    require(len(git(repo,"rev-list","--parents","-n","1",merged).split())==3,"not a real merge")
    result["merge"]={"head":merged,"test":run(repo,out,"merge-red",("totalCap","combined cap exceeded"),"totalCap")}
    java(repo,"Total","public class Total { public static int discount(){return Math.min(20,First.discount()+Second.discount());} }")
    corrected=commit(repo,"cap combined discount")
    result["fixed"]={"head":corrected,"test":run(repo,out,"merge-fixed",expected_test="totalCap")}
    require(digest_tests(repo)==frozen,"integration oracle changed")
    result["frozen_tests"]=frozen
    return result

def release(repo,out):
    setup(repo);init(repo)
    java(repo,"Receipt",'public class Receipt { public static String label(){return "ORDER";} }')
    java(repo,"ReceiptTest",IMPORT+'class ReceiptTest { @Test void stableContract(){assertTrue(Receipt.label().startsWith("ORDER"));} }',True)
    frozen=digest_tests(repo)
    baseline=commit(repo,"release 1")
    baseline_blob=git(repo,"rev-parse",baseline+":src/main/java/edu/xp/Receipt.java")
    first=run(repo,out,"release-one",expected_test="stableContract")
    java(repo,"Receipt",'public class Receipt { public static String label(){return "ORDER:READY";} }')
    changed=commit(repo,"small release 2")
    second=run(repo,out,"release-two",expected_test="stableContract")
    # Independent runtime probe compiles and invokes exact release code via javac/java.
    def observed(expected):
        probe=repo/"Probe.java"
        probe.write_text('public class Probe { public static void main(String[] args){System.out.print(edu.xp.Receipt.label());} }')
        subprocess.run(["javac","-cp","target/classes","Probe.java"],cwd=repo,check=True)
        value=subprocess.check_output(["java","-cp","target/classes"+os.pathsep+".","Probe"],cwd=repo,text=True)
        probe.unlink();(repo/"Probe.class").unlink()
        require(value==expected,"release behavior mismatch")
        return value
    observed_changed=observed("ORDER:READY")
    git(repo,"revert","--no-edit",changed)
    reverted=git(repo,"rev-parse","HEAD")
    third=run(repo,out,"release-reverted",expected_test="stableContract")
    restored=observed("ORDER")
    require(git(repo,"rev-parse",reverted+":src/main/java/edu/xp/Receipt.java")==baseline_blob,"source not restored")
    require(digest_tests(repo)==frozen,"release tests changed")
    return {"baseline":baseline,"changed":changed,"reverted":reverted,"runs":[first,second,third],
            "changed_behavior":observed_changed,"restored_behavior":restored,"frozen_tests":frozen}

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("--out",type=Path,required=True)
    out=parser.parse_args().out.resolve();out.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="xp-") as temp:
        root=Path(temp)
        result={"behavior":behavior(root/"behavior",out),"integration":integration(root/"integration",out),
                "release":release(root/"release",out)}
        for name in ("integration","release"):
            git(root/name,"bundle","create",str(out/(name+".bundle")),"--all")
    (out/"report.json").write_text(json.dumps(result,indent=2,sort_keys=True))
    print(json.dumps(result,indent=2))
if __name__=="__main__":main()
