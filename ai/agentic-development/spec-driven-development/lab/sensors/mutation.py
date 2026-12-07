"""Actual compiled negative control against production StayPolicy, isolated temp sources."""
import pathlib, subprocess, tempfile
ROOT=pathlib.Path(__file__).resolve().parents[1]
src=ROOT/"src/main/java/bg/hristomanov/education/sdd/domain/StayPolicy.java"
original=src.read_text()
needle="if (!end.isAfter(start)) throw new Violation(Failure.INVALID);"
assert original.count(needle)==1
driver="""
import bg.hristomanov.education.sdd.domain.StayPolicy;
public class BoundaryProof {
  public static void main(String[] args) {
    try { StayPolicy.validate("2027-01-10","2027-01-10",1); }
    catch (StayPolicy.Violation expected) {
      if(expected.reason()!=StayPolicy.Failure.INVALID) throw new AssertionError("Wrong failure");
      System.out.println("SDD_BOUNDARY_REJECTED"); return;
    }
    throw new AssertionError("SDD_MUTATION_BOUNDARY");
  }
}
"""
for label,content in [("original",original),("mutant",original.replace(needle,"if (end.isBefore(start)) throw new Violation(Failure.INVALID);"))]:
    with tempfile.TemporaryDirectory() as d:
        path=pathlib.Path(d);(path/"StayPolicy.java").write_text(content);(path/"BoundaryProof.java").write_text(driver)
        subprocess.run(["javac","-d",d,str(path/"StayPolicy.java"),str(path/"BoundaryProof.java")],check=True)
        result=subprocess.run(["java","-cp",d,"BoundaryProof"],text=True,capture_output=True)
        if label=="original":
            assert result.returncode==0 and "SDD_BOUNDARY_REJECTED" in result.stdout,result
        else:
            assert result.returncode!=0 and "AssertionError: SDD_MUTATION_BOUNDARY" in result.stderr,result
assert src.read_text()==original
print("SDD_COMPILED_MUTATION_KILLED")
