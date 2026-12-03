"""Run real build checks against isolated positive/negative fixtures (JDK 25, Maven).
No model calls. All modifications stay inside temporary directories.
"""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET

BASE = Path(__file__).resolve().parent
PACKAGE = "bg.hristomanov.education.aigate.fixture"
SOURCE = Path("src/main/java") / Path(*PACKAGE.split("."))


def run(args, cwd, expected=None):
    command = [str(x) for x in args]
    print("+", " ".join(command), flush=True)
    completed = subprocess.run(command, cwd=cwd, text=True, stdout=subprocess.PIPE,
                               stderr=subprocess.STDOUT, timeout=240, check=False)
    output = completed.stdout
    if expected is None:
        if completed.returncode != 0:
            raise RuntimeError(output)
    elif completed.returncode == 0 or not all(item in output for item in expected):
        raise RuntimeError(f"Expected named failure {expected}; rc={completed.returncode}\n{output}")
    return output


def maven(project, *goals, expected=None):
    return run(["mvn", "-B", "--no-transfer-progress", "-Dstyle.color=never", *goals],
               project, expected)


def copy_fixture(target):
    shutil.copytree(BASE, target, ignore=shutil.ignore_patterns("target", "__pycache__", ".git"))


def source(project, name, body):
    path = project / SOURCE / f"{name}.java"
    path.write_text(f"package {PACKAGE};\n\n{body}\n", encoding="utf-8")


def xml_find(report, tag, predicate):
    if not report.is_file():
        raise RuntimeError(f"Missing analyzer report: {report}")
    elements = (node for node in ET.parse(report).getroot().iter()
                if node.tag.rsplit("}", 1)[-1] == tag)
    if not any(predicate(element) for element in elements):
        raise RuntimeError(f"Expected {tag} diagnostic not found: {report}")


def analyzer_controls(work):
    clean = work / "clean"
    copy_fixture(clean)
    maven(clean, "-Pcompiler-analysis", "clean", "verify")
    # Positive build: compiled output + each applicable XML report exists, not just exit code.
    compiled = clean / "target/classes" / Path(*PACKAGE.split(".")) / "CleanExample.class"
    if not compiled.is_file():
        raise RuntimeError("No class was compiled")
    for name in ("spotbugsXml.xml", "pmd.xml", "cpd.xml", "checkstyle-result.xml"):
        report = clean / "target" / name
        if not report.is_file():
            raise RuntimeError(f"Clean analyzer produced no {name}")
        ET.parse(report)
    print("PASS clean compiler/analyzers and reports", flush=True)

    def variant(name):
        project = work / name
        copy_fixture(project)
        return project

    project = variant("lint")
    source(project, "LintFault", """public final class LintFault {
  public int year(java.util.Date value) {
    return value.getYear();
  }
}""")
    maven(project, "compile", expected=("deprecated", "warnings found and -Werror specified"))
    print("PASS javac deprecation negative control")

    project = variant("error-prone")
    source(project, "DiscardedException", """public final class DiscardedException {
  public void check() {
    new IllegalArgumentException("not thrown");
  }
}""")
    maven(project, "-Pcompiler-analysis", "compile", expected=("[DeadException]",))
    print("PASS Error Prone DeadException negative control")

    project = variant("nullaway")
    source(project, "NullReturn", """public final class NullReturn {
  public String requiredValue() {
    return null;
  }
}""")
    maven(project, "-Pcompiler-analysis", "compile", expected=("[NullAway]", "null"))
    print("PASS NullAway non-null return negative control")

    project = variant("spotbugs")
    source(project, "NullDereference", """public final class NullDereference {
  public int broken() {
    Object value = null;
    return value.hashCode();
  }
}""")
    maven(project, "compile", "spotbugs:check", expected=("spotbugs-maven-plugin:4.10.5.0:check", "BUILD FAILURE"))
    xml_find(project / "target/spotbugsXml.xml", "BugInstance",
             lambda node: node.get("type") == "NP_ALWAYS_NULL")
    print("PASS SpotBugs NP_ALWAYS_NULL negative control")

    project = variant("pmd")
    source(project, "SwallowedError", """public final class SwallowedError {
  public void parse(String value) {
    try {
      Integer.parseInt(value);
    } catch (NumberFormatException problem) {
    }
  }
}""")
    maven(project, "compile", "pmd:check", expected=("maven-pmd-plugin:3.28.0:check", "BUILD FAILURE"))
    xml_find(project / "target/pmd.xml", "violation",
             lambda node: node.get("rule") == "EmptyCatchBlock")
    print("PASS PMD EmptyCatchBlock negative control")

    project = variant("cpd")
    # Same nontrivial token sequence twice. Different class names; no identifier-normalization required.
    body = """  public int calculate(int seed) {
    int result = Math.addExact(seed, 17);
    result = Math.multiplyExact(result, 13);
    result = Math.subtractExact(result, 29);
    result = Math.addExact(result, 31);
    result = Math.multiplyExact(result, 37);
    result = Math.subtractExact(result, 41);
    result = Math.addExact(result, 43);
    return result;
  }"""
    for name in ("DuplicateA", "DuplicateB"):
        source(project, name, "public final class " + name + " {\n" + body + "\n}")
    maven(project, "compile", "pmd:cpd-check", expected=("maven-pmd-plugin:3.28.0:cpd-check", "BUILD FAILURE"))
    xml_find(project / "target/cpd.xml", "duplication",
             lambda node: {"DuplicateA.java", "DuplicateB.java"} <=
             {Path(child.get("path", "")).name for child in node
              if child.tag.rsplit("}", 1)[-1] == "file"})
    print("PASS CPD duplicated method negative control")

    project = variant("checkstyle")
    source(project, "Wildcard", """import java.util.*;

public final class Wildcard {
  public List<String> values() {
    return List.of("value");
  }
}""")
    maven(project, "checkstyle:check", expected=("maven-checkstyle-plugin:3.6.0:check", "BUILD FAILURE"))
    xml_find(project / "target/checkstyle-result.xml", "error",
             lambda node: "AvoidStarImport" in node.get("source", ""))
    print("PASS Checkstyle import convention negative control")

    project = variant("spotless")
    source(project, "BadFormat", "public final class BadFormat{public int n(){return 1;}}")
    maven(project, "spotless:check", expected=("spotless-maven-plugin:3.10.2:check", "BadFormat.java", "BUILD FAILURE"))
    print("PASS Spotless formatting negative control")

    for index, key in enumerate(("skipTests", "maven.test.skip", "maven.test.failure.ignore")):
        project = variant(f"enforcer-{index}")
        maven(project, f"-D{key}=true", "validate", expected=(f"{key} must be false", "BUILD FAILURE"))
        print(f"PASS Maven Enforcer {key} negative control")


def compatibility_controls(work):
    # Compile a caller against v1, then reuse the exact same caller bytecode.
    root = work / "api"
    root.mkdir()
    client = root / "Client.java"
    client.write_text('public class Client { public static void main(String[] args) { '
                      'System.out.println(new DeadlineApi().deadline()); } }\n', encoding="utf-8")
    outputs = {}
    for version, definition in (
        ("v1", 'public String deadline() { return "v1"; }'),
        ("compatible", 'public String deadline() { return "v2"; } public int extra() { return 1; }'),
        ("breaking", 'public String arrivalDeadline() { return "v3"; }'),
    ):
        directory = root / version
        directory.mkdir()
        api = directory / "DeadlineApi.java"
        api.write_text("public class DeadlineApi { " + definition + " }\n", encoding="utf-8")
        classes = directory / "classes"
        classes.mkdir()
        run(["javac", "--release", "25", "-d", classes, api], root)
        outputs[version] = classes
    caller = root / "caller"
    caller.mkdir()
    run(["javac", "--release", "25", "-cp", outputs["v1"], "-d", caller, client], root)
    for version, value in (("v1", "v1"), ("compatible", "v2")):
        result = run(["java", "-cp", os.pathsep.join(map(str, (caller, outputs[version]))),
                      "Client"], root)
        if result.strip() != value:
            raise RuntimeError(f"Unexpected client output {result}")
    run(["java", "-cp", os.pathsep.join(map(str, (caller, outputs["breaking"]))),
         "Client"], root, expected=("NoSuchMethodError", "deadline"))
    run(["javac", "--release", "25", "-cp", outputs["breaking"], "-d", root, client],
        root, expected=("cannot find symbol", "deadline"))
    print("PASS binary and source compatibility negative controls")


def main():
    with tempfile.TemporaryDirectory(prefix="education-guardrails-") as directory:
        work = Path(directory)
        analyzer_controls(work)
        compatibility_controls(work)
    print("ALL AGENT-SAFE JAVA GATE CONTROLS PASSED")


if __name__ == "__main__":
    main()
