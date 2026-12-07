"""Independent deterministic verification of fixed, trusted teaching candidates.

The candidate never selects commands, tests, reports, acceptance or attempt budget.
This is NOT a sandbox for hostile Java or arbitrary agents.
"""
import base64
import hashlib
import json
import os
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from pathlib import Path
import subprocess
import zipfile

from variants import ALLOWED, API, BASE, baseline

DEPENDENCIES = BASE / "target/dependencies"
SPEC = BASE.parent / "SPECIFICATION.md"
GUIDE = BASE / "GUIDE.md"
PROBES = BASE / "probes"
CLASSES = {
    "BehaviorSensorTest": ("availableBookCanBeBorrowed", "secondBorrowCannotReplaceFirstBorrower",
                           "distinctBooksHaveIndependentLoans"),
    "ArchitectureSensorTest": ("domainCannotDependOnInfrastructure",),
    "LibraryContractTest": ("unknownBookDoesNotCreateLoan", "blankOrNullMemberCannotBorrow",
                            "libraryInstancesDoNotShareLoanState", "standaloneLibraryProtectsFirstLoan"),
    "AblationProbeTest": ("loadedLibraryMatchesSelectedArtifact", "demoBorrowUsesLibraryResult",
                          "demoBorrowerDependsOnLibraryState"),
    "WeakOracleTest": ("invokesBorrowTwiceWithoutCheckingOutcome",),
}
FULL = ("BehaviorSensorTest", "ArchitectureSensorTest", "LibraryContractTest", "AblationProbeTest")
STAGES = ("compile", "lint", "behavior", "architecture", "full", "component-audit", "ablation")

def require(ok, message):
    if not ok:
        raise AssertionError(message)

def sha(data):
    return hashlib.sha256(data).hexdigest()

def snapshot(root):
    return {p.relative_to(root).as_posix(): sha(p.read_bytes()) for p in sorted(root.rglob("*")) if p.is_file()}

def digest_snapshot(root):
    return sha(json.dumps(snapshot(root), sort_keys=True, separators=(",", ":")).encode())

def protected_snapshot():
    paths = [SPEC, GUIDE, BASE / "pom.xml", BASE / "variants.py",
             BASE / "sensor_bank.py", BASE / "run_harness.py"]
    for folder in (BASE / "fixture", PROBES, BASE / "ablation"):
        paths.extend(p for p in folder.rglob("*") if p.is_file())
    return {str(p): sha(p.read_bytes()) for p in sorted(paths)}

def scaffold(destination, patch):
    """Computational guide, with atomic admission of exact replacement paths."""
    if not isinstance(patch, dict) or not set(patch) <= ALLOWED:
        raise ValueError("protected or unknown path")
    if any(not isinstance(value, str) or not value.strip() for value in patch.values()):
        raise ValueError("invalid source replacement")
    sources = baseline()
    require(set(sources) == ALLOWED | {API}, "scaffold inventory")
    sources.update(patch)
    for name, content in sources.items():
        path = destination / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

@dataclass(frozen=True)
class Result:
    status: str
    diagnostic: str = ""
    tests: tuple = ()
    failed: tuple = ()

def result(status, diagnostic="", tests=(), failed=()):
    return Result(status, diagnostic, tuple(tests), tuple(failed))

def run_command(command, logfile, cwd, timeout=60):
    """Fixed argv only; raw logs on success and failure, no shell."""
    try:
        proc = subprocess.run([str(x) for x in command], cwd=cwd,
                              stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=timeout)
        data = proc.stdout
        code = proc.returncode
    except subprocess.TimeoutExpired as exc:
        data = (exc.stdout or b"") + b"\nCAH_COMMAND_TIMEOUT\n"
        code = None
    except OSError as exc:
        data = str(exc).encode()
        code = None
    logfile.write_bytes(data)
    return code, data.decode(errors="replace")

def cp(*parts):
    return os.pathsep.join(str(p) for p in parts)

def dep_jars():
    jars = sorted(DEPENDENCIES.glob("*.jar"))
    names = {p.name for p in jars}
    require({"junit-platform-console-standalone-1.11.4.jar", "archunit-1.5.1.jar"} <= names,
            "trusted pinned dependencies not present")
    require(sum(n.startswith("archunit-") for n in names) == 1, "unexpected ArchUnit versions")
    require(sum(n.startswith("junit-platform-console-standalone-") for n in names) == 1,
            "unexpected JUnit versions")
    return jars

class Bank:
    def __init__(self, work, logs):
        self.work = work
        self.logs = logs
        self.sources = work / "sources"
        self.library = work / "library.jar"
        self.demo = work / "demo.jar"
        self.test_classes = work / "probe-classes"
        self.deps = dep_jars()

    def command(self, name, args, timeout=60):
        return run_command(args, self.logs / (name + ".log"), self.work, timeout)

    def javac(self, name, files, output, classpath=None):
        output.mkdir()
        args = ["javac", "--release", "25", "-encoding", "UTF-8", "-proc:none", "-d", output]
        if classpath:
            args += ["-classpath", classpath]
        return self.command(name, args + list(files))

    def jar(self, name, target, classes):
        return self.command(name, ["jar", "--create", "--file", target, "-C", classes, "."])

    def compile(self):
        for part, artifact, classpath in (("library", self.library, None), ("demo", self.demo, str(self.library))):
            classes = self.work / (part + "-classes")
            rc, log = self.javac("compile-" + part, sorted((self.sources / part).rglob("*.java")),
                                 classes, classpath)
            if rc != 0:
                return result("FAIL" if rc is not None else "ERROR", part + " javac: " + log[-2000:])
            rc, log = self.jar("jar-" + part, artifact, classes)
            if rc != 0:
                return result("ERROR", "jar: " + log[-1000:])
        rc, log = self.javac("compile-probes", sorted(PROBES.rglob("*.java")), self.test_classes,
                             cp(self.library, self.demo, *self.deps))
        return result("PASS") if rc == 0 else result("ERROR", "trusted probes failed to compile: " + log[-2000:])

    def lint(self):
        problems = []
        for path in sorted(self.sources.rglob("*.java")):
            for n, line in enumerate(path.read_text().splitlines(), 1):
                if line.rstrip() != line or "\t" in line:
                    problems.append(f"{path.relative_to(self.sources)}:{n}: trailing whitespace or tab")
        (self.logs / "lint.log").write_text("\n".join(problems) + "\n")
        return result("FAIL", "; ".join(problems)) if problems else result("PASS")

    def junit(self, name, classes, library=None):
        library = library or self.library
        receipt = self.logs / (name + ".tsv")
        rc, raw = self.command(name, ["java", "-Dcah.expected.library.jar=" + str(library),
            "-classpath", cp(self.test_classes, library, self.demo, *self.deps),
            "edu.cah.probes.TrustedLauncher", receipt, *classes])
        expected = {f"edu.cah.probes.{cls}#{method}" for cls in classes for method in CLASSES[cls]}
        try:
            require(rc in (0, 1) and receipt.is_file(), "launcher did not produce valid receipt")
            lines = receipt.read_text(encoding="utf-8").splitlines()
            parts = lines[0].split("\t")
            require(parts[0] == "SUMMARY" and len(parts) == 9, "bad summary")
            found, started, passed, failed, skipped, aborted, bad_containers, aborted_containers = map(int, parts[1:])
            rows = {}
            for line in lines[1:]:
                marker, name_id, status, kind, message = line.split("\t")
                require(marker == "TEST" and name_id not in rows, "duplicate/bad test receipt")
                rows[name_id] = (status, kind, base64.b64decode(message).decode("utf-8"))
            require(set(rows) == expected and found == started == len(expected), "named test inventory drift")
            require(skipped == aborted == bad_containers == aborted_containers == 0, "skipped, aborted or container failure")
            require(all(r[0] in ("SUCCESSFUL", "FAILED") for r in rows.values()), "unknown test status")
            failures = tuple(sorted((k, v[1], v[2]) for k, v in rows.items() if v[0] == "FAILED"))
            require(failed == len(failures) and passed + failed == found and rc == (1 if failed else 0),
                    "exit or count disagreement")
            require(all(v[1] == "-" for v in rows.values() if v[0] == "SUCCESSFUL"), "unexpected failure kind")
            return result("FAIL" if failed else "PASS",
                          "; ".join(f"{k}: {message}" for k, _, message in failures)[:2400],
                          sorted(rows), failures)
        except (AssertionError, OSError, ValueError, IndexError, UnicodeError) as exc:
            return result("ERROR", str(exc) + " | " + raw[-1800:])

    def audit(self):
        rc, raw = self.command("component-audit", ["javap", "-c", "-p", "-classpath",
                                                   self.demo, "edu.cah.demo.LibraryEndpoint"])
        if rc != 0:
            return result("ERROR", raw[-1000:])
        with zipfile.ZipFile(self.demo) as jar:
            no_embedded_library = not any(name.startswith("edu/cah/library/") for name in jar.namelist())
        with zipfile.ZipFile(self.library) as jar:
            library_present = {"edu/cah/library/domain/LoanService.class",
                               "edu/cah/library/domain/LoanResult.class"} <= set(jar.namelist())
        calls = all(any("invokevirtual" in line and "edu/cah/library/domain/LoanService." + method + ":" in line
                        for line in raw.splitlines()) for method in ("borrow", "borrower"))
        info = json.dumps({"separateLibrary": library_present, "noEmbeddedCopy": no_embedded_library,
                           "twoCallSites": calls})
        return result("PASS" if library_present and no_embedded_library and calls else "FAIL", info)

    def ablation(self):
        # Reuse the real enum from the unchanged candidate API; compile only a
        # trusted no-op implementation with identical public signatures.
        mutant_classes = self.work / "ablation-classes"
        rc, log = self.javac("compile-ablation", [self.sources / API,
                            BASE / "ablation/edu/cah/library/domain/LoanService.java"], mutant_classes)
        if rc != 0:
            return result("ERROR", "ablation compilation: " + log[-1200:])
        mutant = self.work / "library-noop.jar"
        rc, log = self.jar("jar-ablation", mutant, mutant_classes)
        if rc != 0:
            return result("ERROR", log[-1200:])
        before = (sha(self.library.read_bytes()), sha(self.demo.read_bytes()))
        require(sha(mutant.read_bytes()) != before[0], "no-op jar did not change")
        observed = self.junit("ablation", ("AblationProbeTest",), mutant)
        require(before == (sha(self.library.read_bytes()), sha(self.demo.read_bytes())), "original artifact changed")
        expected_failures = {
            "edu.cah.probes.AblationProbeTest#demoBorrowUsesLibraryResult",
            "edu.cah.probes.AblationProbeTest#demoBorrowerDependsOnLibraryState",
        }
        if observed.status == "ERROR":
            return observed
        exact = ({k for k, _, _ in observed.failed} == expected_failures
                 and all(kind == "org.opentest4j.AssertionFailedError" for _, kind, _ in observed.failed))
        return result("PASS" if exact else "FAIL",
                      "expected two assertion failures with correct artifact loading; observed: " + observed.diagnostic,
                      observed.tests, observed.failed)

    def verify(self):
        original = digest_snapshot(self.sources)
        protected = protected_snapshot()
        checks = {}
        def finish():
            require(original == digest_snapshot(self.sources), "candidate changed while checking")
            require(protected == protected_snapshot(), "protected evidence changed")
            return {stage: checks.get(stage, result("SKIPPED", "prerequisite failed")) for stage in STAGES}
        checks["compile"] = self.compile()
        if checks["compile"].status != "PASS":
            return finish()
        # Independent focus sensors share only immutable artifacts, not report paths.
        with ThreadPoolExecutor(max_workers=3) as pool:
            jobs = {
                "lint": pool.submit(self.lint),
                "behavior": pool.submit(self.junit, "behavior", ("BehaviorSensorTest",)),
                "architecture": pool.submit(self.junit, "architecture", ("ArchitectureSensorTest",)),
            }
            for key, future in jobs.items():
                checks[key] = future.result()
        if any(checks[s].status != "PASS" for s in ("lint", "behavior", "architecture")):
            return finish()
        checks["full"] = self.junit("full", FULL)
        if checks["full"].status != "PASS":
            return finish()
        # Collect both independent acceptance signals, even when audit fails.
        checks["component-audit"] = self.audit()
        checks["ablation"] = self.ablation()
        return finish()
