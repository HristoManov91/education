"""Execute real GnuCOBOL and Java against independently authored expected decisions."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
from legacy_inventory import inventory

HERE=Path(__file__).resolve().parent
SRC=HERE/"legacy/batch"

def run(cmd,*,stdin=None,cwd=None):
    p=subprocess.run(cmd,input=stdin,text=True,stdout=subprocess.PIPE,stderr=subprocess.PIPE,cwd=cwd,timeout=60)
    if p.returncode!=0:raise RuntimeError(f"{cmd}: {p.returncode}\n{p.stdout}\n{p.stderr}")
    return p.stdout

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("--out",type=Path,required=True)
    args=parser.parse_args();out=args.out.resolve();out.mkdir(parents=True,exist_ok=True)
    graph=inventory(SRC)
    if graph["unknown"]:raise ValueError(graph["unknown"])
    (out/"legacy-dependencies.json").write_text(json.dumps(graph,indent=2)+"\n")
    expected=json.loads((SRC/"expected.json").read_text())["cases"]
    assert len(expected)==6 and len({x["input"] for x in expected})==6
    with tempfile.TemporaryDirectory(prefix="education-cobol-") as d:
        work=Path(d);binary=work/"legacy-batch"
        run(["cobc","-x","-free","-I",str(SRC),"-o",str(binary),str(SRC/"main.cob"),str(SRC/"rule.cob")],cwd=work)
        run(["javac","--release","8","-d",str(work),str(SRC/"Rule.java")],cwd=work)
        rows=[]
        for case in expected:
            value=case["input"]
            assert len(value)==4 and value.isascii() and value.isdigit()
            cobol=run([str(binary)],stdin=value+"\n",cwd=work).strip()
            java=run(["java","-cp",str(work),"Rule",value],cwd=work).strip()
            assert cobol==java==case["decision"],(case,cobol,java)
            rows.append({**case,"cobol":cobol,"java":java})
        report={"scope":"small nonnegative fixed-width numeric free-format program; not enterprise batch migration",
                "cobc":run(["cobc","-V"]),"java":run(["javac","-version"]).strip(),
                "source_sha256":{p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(SRC.iterdir()) if p.is_file()},
                "rows":rows}
        (out/"cobol-java-parity.json").write_text(json.dumps(report,indent=2)+"\n")
        print("AI_S36_COBOL_PARITY_PASS",len(rows),flush=True)
if __name__=="__main__":main()
