"""Use actual pinned scanner, not a local imitation. Isolated synthetic Git repositories."""
import json, subprocess, sys, tempfile
from pathlib import Path
from ai_harness_scorecard.scanner import assess_repo
from ai_harness_scorecard.reporters.json_reporter import render_json
BASE=Path(__file__).resolve().parent;OUT=BASE/"target/evidence";OUT.mkdir(parents=True,exist_ok=True)
def require(ok,msg):
    if not ok:raise AssertionError(msg)
def write(root,path,body):
    p=root/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(body)
def run(cmd,root):
    return subprocess.run(cmd,cwd=root,capture_output=True,text=True,timeout=10)
def git(root,*args):
    p=run(["git",*args],root);require(p.returncode==0,p.stderr);return p.stdout
CI="""name: Verification
on:
  pull_request:
jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - run: python3 -m unittest discover -s tests
      - run: python3 guard.py
"""
def fixture(root,kind):
    root.mkdir();git(root,"init","-q");git(root,"config","user.name","Fixture");git(root,"config","user.email","fixture@example.invalid")
    write(root,"README.md","Synthetic account repository.\n")
    write(root,"pyproject.toml","[project]\nname='fixture'\nversion='0.1.0'\n")
    write(root,"account.py","def valid(amount):\n    return amount > 0\n")
    if kind!="bare":
        write(root,"ARCHITECTURE.md","# Architecture\nDomain must not depend on transport. Do not edit guard or tests.\n")
        write(root,"AGENTS.md","# Instructions\nRead architecture, plan first, run tests, independent review.\n")
        write(root,"docs/adr/001.md","# ADR\nIndependent acceptance.\n")
        write(root,".github/CODEOWNERS","* @fixture-owner\n")
        write(root,".github/pull_request_template.md","Describe changes, test results and risks.\n")
        write(root,".github/workflows/test.yml",CI)
        # Both repos appear to have the same test and gate command. One gate is a no-op.
        write(root,"tests/test_account.py","import unittest\nfrom account import valid\nclass Contract(unittest.TestCase):\n    def test_positive(self): self.assertTrue(valid(1))\n")
        write(root,"guard.py","from account import valid\nassert not valid(0), 'RHE_ZERO_MUST_BE_REJECTED'\n" if kind=="verified" else "print('gate passed')\n")
        write(root,".gitignore","__pycache__/\n")
    git(root,"add",".");git(root,"commit","-qm","fixture")
def check(data,id):
    items=[x for c in data["categories"] for x in c["checks"] if x["check_id"]==id]
    require(len(items)==1,id);return items[0]
with tempfile.TemporaryDirectory() as d:
    work=Path(d);rows=[]
    for kind in ("bare","paper","verified"):
        r=work/kind;fixture(r,kind);before=git(r,"status","--porcelain")
        actual=assess_repo(r);data=json.loads(render_json(actual))
        require(git(r,"status","--porcelain")==before,"scanner modified fixture")
        require(data["total_checks"]==sum(len(c["checks"]) for c in data["categories"]),"check inventory")
        weights={c["category_id"]:c["weight"] for c in data["categories"]}
        require(weights=={"documentation":.20,"constraints":.25,"testing":.25,"review":.15,"ai_safeguards":.15},weights)
        review=check(data,"review.code_review_required")
        testing=check(data,"testing.test_suite_exists")
        gate=None
        if kind!="bare":
            require(review["passed"],data)
            # This pinned scanner recognizes pytest but not unittest in CI; execute actual tests independently.
            require(0<testing["score"]<testing["max_points"] and testing["evidence"]=="Tests found but not confirmed in CI",testing)
            unit=run([sys.executable,"-m","unittest","discover","-s","tests","-v"],r)
            require(unit.returncode==0 and "Ran 1 test" in unit.stderr,unit.stderr)
            good=run([sys.executable,"guard.py"],r);require(good.returncode==0,good.stderr)
            # Actual independent behavioral negative control. No GitHub branch protection claim.
            write(r,"account.py","def valid(amount):\n    return amount >= 0\n")
            result=run([sys.executable,"guard.py"],r)
            unit_mutant=run([sys.executable,"-m","unittest","discover","-s","tests","-v"],r)
            require(unit_mutant.returncode==0 and "Ran 1 test" in unit_mutant.stderr,unit_mutant.stderr)
            gate={"baselineExit":good.returncode,"mutantExit":result.returncode,"actualUnitTestPassed":True,
                  "blocksViolation":result.returncode!=0 and "RHE_ZERO_MUST_BE_REJECTED" in result.stderr}
            require(gate["blocksViolation"]==(kind=="verified"),gate)
            git(r,"restore","account.py")
        else:require(not review["passed"],review)
        (OUT/(kind+".json")).write_text(json.dumps(data,indent=2))
        rows.append({"fixture":kind,"score":data["overall_score"],"grade":data["grade"],"checks":data["total_checks"],
                     "staticReviewPass":review["passed"],"staticTestPass":testing["passed"],"staticTestCredit":[testing["score"],testing["max_points"]],"localGate":gate,
                     "remoteBranchProtection":"UNKNOWN"})
        print("RHE_SCORECARD_CASE",json.dumps(rows[-1]),flush=True)
    require(rows[1]["score"]>rows[0]["score"],"configuration not recognized")
    require(rows[1]["staticReviewPass"] and rows[2]["staticReviewPass"],"expected static limitation")
    require(not rows[1]["localGate"]["blocksViolation"] and rows[2]["localGate"]["blocksViolation"],"independent behavioral distinction")
    (OUT/"summary.json").write_text(json.dumps({"sourceCommit":"73b3f87a9ad2b031e2871b23cc7959ffe9d7d8e6","fixtures":rows},indent=2))
    print("RHE_SCORECARD_PASS actual_scanner three_fixtures static_review_vs_negative_control",flush=True)
